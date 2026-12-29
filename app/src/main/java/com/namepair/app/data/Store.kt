package com.namepair.app.data

import android.content.Context
import com.google.gson.Gson
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the screens read and change. Everything is saved on the phone at once and, when connected,
 * sent to the shared list too. Used from the main thread, which is also where Firestore calls back.
 */
class Store private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("namepair", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val cloud = Cloud(context)
    private val tsv = context.assets.open("names.tsv").bufferedReader().use { it.readText() }
    private val _state = MutableStateFlow(load())
    private val _problem = MutableStateFlow<String?>(null)
    private var pendingVotes: Map<String, String?> = emptyMap()
    private var pendingStars: Map<String, Boolean?> = emptyMap()
    private var pendingDuels: Map<String, String?> = emptyMap()

    val base: List<BabyName> = NameLogic.parse(tsv)
    val dataYear: String = NameLogic.dataYear(tsv)
    val state: StateFlow<AppState> = _state.asStateFlow()
    /** Set when the shared list refuses a change or stops updating. */
    val problem: StateFlow<String?> = _problem.asStateFlow()
    val canConnect get() = cloud.configured

    private fun load(): AppState = try {
        prefs.getString("state", null)?.let { gson.fromJson(it, AppState::class.java) } ?: AppState()
    } catch (e: RuntimeException) {
        // Keep the unreadable copy rather than losing it.
        prefs.edit().putString("state_unreadable", prefs.getString("state", null)).apply()
        AppState()
    }

    private fun update(change: (AppState) -> AppState) {
        val next = change(_state.value)
        if (next == _state.value) return
        _state.value = next
        prefs.edit().putString("state", gson.toJson(next)).apply()
    }

    private val onError: (Exception) -> Unit = { _problem.value = "The shared list isn't syncing: ${it.message}" }

    private fun changeMine(field: String, changes: Map<String, Any?>, change: (Choices) -> Choices) {
        val s = _state.value
        val me = s.me ?: return
        update { it.withChoices(me, change(it.choices(me))) }
        s.code?.let { cloud.saveChoices(it, me, field, changes, onError) }
    }

    fun vote(id: String, vote: String?) {
        if (_state.value.code != null) pendingVotes = pendingVotes + (id to vote)
        changeMine("votes", mapOf(id to vote)) { it.copy(votes = if (vote == null) it.votes - id else it.votes + (id to vote)) }
        if (!NameLogic.isMatch(_state.value, id)) update { it.copy(seenMatches = it.seenMatches - id) }
    }

    fun star(id: String, on: Boolean) {
        val value = if (on) true else null
        if (_state.value.code != null) pendingStars = pendingStars + (id to value)
        changeMine("stars", mapOf(id to value)) { it.copy(stars = if (on) it.stars + (id to true) else it.stars - id) }
    }

    /** A null [winner] takes the answer back. */
    fun duel(x: String, y: String, winner: String?) {
        val key = NameLogic.duelKey(x, y)
        if (_state.value.code != null) pendingDuels = pendingDuels + (key to winner)
        changeMine("duels", mapOf(key to winner)) { it.copy(duels = if (winner == null) it.duels - key else it.duels + (key to winner)) }
    }

    /** Adds the name if it's new, and counts as a love from me either way. */
    fun addName(name: String, note: String) {
        val id = NameLogic.idFor(name)
        val me = _state.value.me ?: return
        if (base.none { it.id == id } && id !in _state.value.custom) {
            val c = CustomName(name.trim(), note.trim(), me)
            update { it.copy(custom = it.custom + (id to c)) }
            _state.value.code?.let { cloud.saveCustom(it, id, c, onError) }
        }
        vote(id, LOVE)
    }

    fun removeName(id: String) {
        update { it.copy(custom = it.custom - id) }
        _state.value.code?.let { cloud.removeCustom(it, id, onError) }
    }

    fun setFilters(f: Filters) = update { it.copy(filters = f) }
    fun markSeen(ids: Set<String>) = update { it.copy(seenMatches = ids.toList()) }

    fun saveNames(r: Room) {
        update { it.copy(nameA = r.nameA, nameB = r.nameB, middle = r.middle, last = r.last) }
        _state.value.code?.let { cloud.saveRoom(it, r, onError) }
    }

    /** First-time setup without a partner's code: this phone is person A. */
    fun start(r: Room) {
        update { it.copy(me = "a") }
        saveNames(r)
    }

    /** Makes a shared list from what's on this phone and returns its code. */
    suspend fun createShared() {
        val s = _state.value
        val code = NameLogic.newCode(SecureRandom())
        cloud.create(code, Room(s.nameA, s.nameB, s.middle, s.last))
        connect(code, s.me ?: "a")
    }

    /** Null if no list has that code. */
    suspend fun find(code: String): Room? = cloud.find(code)

    fun join(code: String, slot: String, r: Room) {
        update { s ->
            // Swipes made before joining belong to whoever holds this phone.
            val mine = s.me?.let { s.choices(it) } ?: Choices()
            s.copy(me = slot, nameA = r.nameA, nameB = r.nameB, middle = r.middle, last = r.last, a = Choices(), b = Choices())
                .withChoices(slot, mine)
        }
        connect(code, slot)
    }

    private fun connect(code: String, slot: String) {
        update { it.copy(code = code, me = slot) }
        val s = _state.value
        val mine = s.choices(slot)
        pendingVotes = mine.votes
        pendingStars = mine.stars
        pendingDuels = mine.duels
        cloud.saveChoices(code, slot, "votes", mine.votes, onError)
        cloud.saveChoices(code, slot, "stars", mine.stars, onError)
        cloud.saveChoices(code, slot, "duels", mine.duels, onError)
        s.custom.forEach { (id, c) -> cloud.saveCustom(code, id, c.copy(by = slot), onError) }
        listen()
    }

    private fun listen() {
        val code = _state.value.code ?: return
        _problem.value = null
        cloud.listen(
            code,
            onRoom = { r -> update { it.copy(nameA = r.nameA, nameB = r.nameB, middle = r.middle, last = r.last) } },
            onChoices = { slot, c ->
                if (slot != _state.value.me) update { it.withChoices(slot, c) }
                else {
                    val (votes, v) = NameLogic.reconcile(c.votes, pendingVotes)
                    val (stars, st) = NameLogic.reconcile(c.stars, pendingStars)
                    val (duels, d) = NameLogic.reconcile(c.duels, pendingDuels)
                    pendingVotes = v
                    pendingStars = st
                    pendingDuels = d
                    update { it.withChoices(slot, Choices(votes, stars, duels)) }
                }
            },
            onCustom = { c -> update { it.copy(custom = c) } },
            onError = onError,
        )
    }

    /** Stops sharing from this phone. My own swipes stay on it. */
    fun disconnect() {
        cloud.stop()
        _problem.value = null
        pendingVotes = emptyMap()
        pendingStars = emptyMap()
        pendingDuels = emptyMap()
        update { it.copy(code = null, seenMatches = emptyList()).withChoices(it.other, Choices()) }
    }

    // Last on purpose: listening uses the properties above.
    init {
        if (_state.value.code != null && cloud.configured) {
            // Normally already signed in. A phone restored from a backup isn't, and must be before it can read.
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    cloud.signIn()
                    listen()
                } catch (e: Exception) {
                    onError(e)
                }
            }
        }
    }

    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
