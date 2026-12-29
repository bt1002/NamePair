package com.namepair.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.namepair.app.BuildConfig
import java.io.IOException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class Room(val nameA: String, val nameB: String, val middle: String, val last: String)

/**
 * The shared list in Firestore: rooms/CODE holds the names, rooms/CODE/votes/a and b each person's
 * choices, rooms/CODE/custom the names you added. Firestore keeps its own offline copy and sends
 * queued changes when the phone is back online.
 */
class Cloud(context: Context) {
    val configured = BuildConfig.FIREBASE_PROJECT.isNotEmpty()

    init {
        if (configured && FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId(BuildConfig.FIREBASE_PROJECT)
                    .setApplicationId(BuildConfig.FIREBASE_APP)
                    .setApiKey(BuildConfig.FIREBASE_KEY)
                    .build(),
            )
        }
    }

    private val db by lazy { FirebaseFirestore.getInstance() }
    private var listeners = emptyList<ListenerRegistration>()

    private fun room(code: String) = db.collection("rooms").document(code)
    private fun votes(code: String, slot: String) = room(code).collection("votes").document(slot)

    suspend fun signIn() {
        if (!configured) throw IOException("This build has no database yet. Add google-services.json to the repo.")
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) online { auth.signInAnonymously().await() }
    }

    private suspend fun <T : Any> online(block: suspend () -> T): T =
        withTimeoutOrNull(20_000) { block() } ?: throw IOException("No answer. Check your internet connection.")

    suspend fun create(code: String, r: Room) {
        signIn()
        online { room(code).set(fields(r)).await(); true }
    }

    suspend fun find(code: String): Room? {
        signIn()
        val snap = online { room(code).get(Source.SERVER).await() }
        if (!snap.exists()) return null
        return Room(
            snap.getString("nameA").orEmpty(), snap.getString("nameB").orEmpty(),
            snap.getString("middle").orEmpty(), snap.getString("last").orEmpty(),
        )
    }

    private fun fields(r: Room) = mapOf("nameA" to r.nameA, "nameB" to r.nameB, "middle" to r.middle, "last" to r.last)

    fun saveRoom(code: String, r: Room, onError: (Exception) -> Unit) = write(room(code), fields(r), onError)

    /** [field] is votes, stars or duels. A null value removes that entry. Never sends an empty map, which would clear it. */
    fun saveChoices(code: String, slot: String, field: String, changes: Map<String, Any?>, onError: (Exception) -> Unit) {
        if (changes.isEmpty()) return
        write(votes(code, slot), mapOf(field to changes.mapValues { it.value ?: FieldValue.delete() }), onError)
    }

    fun saveCustom(code: String, id: String, c: CustomName, onError: (Exception) -> Unit) =
        write(room(code).collection("custom").document(id), mapOf("name" to c.name, "note" to c.note, "by" to c.by), onError)

    fun removeCustom(code: String, id: String, onError: (Exception) -> Unit) {
        room(code).collection("custom").document(id).delete().addOnFailureListener { onError(it) }
    }

    private fun write(ref: DocumentReference, data: Map<String, Any>, onError: (Exception) -> Unit) {
        ref.set(data, SetOptions.merge()).addOnFailureListener { onError(it) }
    }

    /** Live updates. An offline phone with no saved copy says "missing", which is not the same as empty, so that is skipped. */
    fun listen(
        code: String,
        onRoom: (Room) -> Unit,
        onChoices: (String, Choices) -> Unit,
        onCustom: (Map<String, CustomName>) -> Unit,
        onError: (Exception) -> Unit,
    ) {
        stop()
        val roomListener = room(code).addSnapshotListener { snap, e ->
            if (e != null) onError(e)
            else if (snap != null && snap.exists()) onRoom(
                Room(
                    snap.getString("nameA").orEmpty(), snap.getString("nameB").orEmpty(),
                    snap.getString("middle").orEmpty(), snap.getString("last").orEmpty(),
                )
            )
        }
        val voteListeners = listOf("a", "b").map { slot ->
            votes(code, slot).addSnapshotListener { snap, e ->
                if (e != null) onError(e)
                else if (snap != null && (snap.exists() || !snap.metadata.isFromCache)) onChoices(
                    slot,
                    Choices(
                        votes = strings(snap.get("votes")),
                        stars = strings(snap.get("stars")).filterValues { it == "true" }.mapValues { true },
                        duels = strings(snap.get("duels")),
                    ),
                )
            }
        }
        val customListener = room(code).collection("custom").addSnapshotListener { snap, e ->
            if (e != null) onError(e)
            else if (snap != null && !(snap.isEmpty && snap.metadata.isFromCache)) onCustom(
                snap.documents.associate { d ->
                    d.id to CustomName(d.getString("name").orEmpty(), d.getString("note").orEmpty(), d.getString("by") ?: "a")
                }.filterValues { it.name.isNotBlank() }
            )
        }
        listeners = voteListeners + roomListener + customListener
    }

    private fun strings(value: Any?): Map<String, String> =
        (value as? Map<*, *>).orEmpty().entries.filter { it.value != null }.associate { it.key.toString() to it.value.toString() }

    fun stop() {
        listeners.forEach { it.remove() }
        listeners = emptyList()
    }
}
