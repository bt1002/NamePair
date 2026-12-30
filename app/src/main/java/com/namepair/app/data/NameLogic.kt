package com.namepair.app.data

/** All the rules, with no Android imports so they can be unit tested. */
object NameLogic {
    const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 12
    const val ADDED = "Added by us"
    const val NOT_SWIPED = "new"
    val LENGTHS = listOf("2-4 letters", "5-6 letters", "7+ letters")
    val STYLES = listOf("Classic", "Vintage", "Modern", "Top 100", "Uncommon", "Biblical", "Nature")

    fun parse(tsv: String): List<BabyName> = tsv.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        val f = line.split('\t')
        BabyName(
            id = idFor(f[0]), name = f[0], origin = f[1], meaning = f[2],
            styles = f[3].split(',').filter { it.isNotEmpty() },
            rank = f[4].toInt(), rates = f[5].split(',').map { it.toInt() },
        )
    }.toList()

    fun dataYear(tsv: String): String = tsv.lineSequence().first().removePrefix("#").trim()

    /** A database-safe id: plain letters and digits stay, anything else becomes its code. */
    fun idFor(name: String): String = buildString {
        name.trim().lowercase().forEach { c -> if (c in 'a'..'z' || c in '0'..'9') append(c) else append('-').append(c.code.toString(16)) }
    }

    fun allNames(base: List<BabyName>, custom: Map<String, CustomName>): List<BabyName> {
        if (custom.isEmpty()) return base
        val ids = base.mapTo(HashSet()) { it.id }
        return custom.filterKeys { it !in ids }.map { (id, c) -> BabyName(id, c.name, "", c.note, addedBy = c.by) } + base
    }

    /**
     * Both phones use the same order, so matches turn up early. Common names lean towards the front
     * without the deck being a plain popularity list. Names either person added come first.
     */
    fun deck(all: List<BabyName>, state: AppState): List<BabyName> =
        all.filter { it.id !in state.mine.votes && matchesFilters(it, state.filters) }
            .sortedWith(compareBy({ it.addedBy == null }, { deckScore(it) }, { it.id }))

    private fun deckScore(n: BabyName): Int = (if (n.rank == 0) 1000 else n.rank.coerceAtMost(1000)) + spread(n.id) % 700

    private fun spread(id: String): Int {
        var h = -2128831035
        id.forEach { h = (h xor it.code) * 16777619 }
        h = h xor (h ushr 15)
        h *= -2048144789
        return (h xor (h ushr 13)) and Int.MAX_VALUE
    }

    fun lengthOf(n: BabyName): String = when (n.name.count { it.isLetter() }) {
        in 0..4 -> LENGTHS[0]
        in 5..6 -> LENGTHS[1]
        else -> LENGTHS[2]
    }

    fun originOf(n: BabyName): String = when {
        n.addedBy != null -> ADDED
        n.origin.isEmpty() -> "Not listed"
        else -> n.origin
    }

    fun matchesFilters(n: BabyName, f: Filters): Boolean =
        (f.first.isEmpty() || n.name.take(1).uppercase() in f.first) &&
            (f.last.isEmpty() || n.name.takeLast(1).uppercase() in f.last) &&
            (f.length.isEmpty() || lengthOf(n) in f.length) &&
            (f.origin.isEmpty() || originOf(n) in f.origin) &&
            (f.style.isEmpty() || n.styles.any { it in f.style })

    fun isMatch(s: AppState, id: String) = s.a.votes[id] == LOVE && s.b.votes[id] == LOVE
    fun matchIds(s: AppState): Set<String> = s.a.votes.keys.filterTo(LinkedHashSet()) { isMatch(s, it) }

    /** One love and one maybe. */
    fun nearIds(s: AppState): Set<String> = (s.a.votes.keys + s.b.votes.keys).filterTo(LinkedHashSet()) {
        setOf(s.a.votes[it], s.b.votes[it]) == setOf(LOVE, MAYBE)
    }

    fun duelKey(x: String, y: String) = if (x < y) "$x|$y" else "$y|$x"

    /** Head-to-heads won and played, counting both people and only names that are still matches. */
    fun record(s: AppState, id: String): Pair<Int, Int> {
        var won = 0
        var played = 0
        val matches = matchIds(s)
        listOf(s.a, s.b).forEach { c ->
            c.duels.forEach { (key, winner) ->
                val pair = key.split('|')
                if (id in pair && pair.all { it in matches }) { played++; if (winner == id) won++ }
            }
        }
        return won to played
    }

    /** Share of head-to-heads won by either person, nudged by stars. 0.5 means no rounds yet. */
    fun score(s: AppState, id: String): Double {
        val (won, played) = record(s, id)
        val stars = listOf(s.a, s.b).count { it.stars[id] == true }
        return (won + 1.0) / (played + 2.0) + stars * 0.1
    }

    fun rankedMatches(s: AppState, all: List<BabyName>): List<BabyName> {
        val ids = matchIds(s)
        return all.filter { it.id in ids }.map { it to score(s, it.id) }
            .sortedWith(compareBy({ -it.second }, { it.first.name })).map { it.first }
    }

    /** The next pair I haven't judged, choosing the names I've judged least and that rank closest. */
    fun nextDuel(s: AppState): Pair<String, String>? {
        val ids = matchIds(s).toList().sorted()
        val done = s.mine.duels
        val scores = ids.associateWith { score(s, it) }
        val counts = ids.associateWith { id -> done.keys.count { id in it.split('|') } }
        var best: Pair<String, String>? = null
        var bestCost = Double.MAX_VALUE
        for (i in ids.indices) for (j in i + 1 until ids.size) {
            if (duelKey(ids[i], ids[j]) in done) continue
            val cost = counts.getValue(ids[i]) + counts.getValue(ids[j]) + kotlin.math.abs(scores.getValue(ids[i]) - scores.getValue(ids[j]))
            if (cost < bestCost) { bestCost = cost; best = ids[i] to ids[j] }
        }
        return best
    }

    fun duelsLeft(s: AppState): Int {
        val ids = matchIds(s)
        val done = s.mine.duels.keys.count { k -> k.split('|').all { it in ids } }
        return ids.size * (ids.size - 1) / 2 - done
    }

    /**
     * Lays changes the server hasn't echoed yet over what it sent, so a swipe never flickers back.
     * A null in [pending] is a deletion. Returns the merged map and what is still pending.
     */
    fun <T : Any> reconcile(server: Map<String, T>, pending: Map<String, T?>): Pair<Map<String, T>, Map<String, T?>> {
        val left = pending.filter { (k, v) -> server[k] != v }
        val merged = server.toMutableMap()
        left.forEach { (k, v) -> if (v == null) merged.remove(k) else merged[k] = v }
        return merged to left
    }

    fun voteLabel(vote: String?) = when (vote) { LOVE -> "Love"; MAYBE -> "Maybe"; PASS -> "Pass"; else -> "" }

    /** Null when neither person has swiped the name. */
    fun pairing(s: AppState, id: String): Pairing? {
        val votes = listOfNotNull(s.a.votes[id], s.b.votes[id])
        return when {
            votes.isEmpty() -> null
            votes.size == 1 -> Pairing.WAITING
            votes.all { it == LOVE } -> Pairing.BOTH_LOVE
            votes.all { it == PASS } -> Pairing.BOTH_PASS
            votes.toSet() == setOf(LOVE, MAYBE) -> Pairing.NEAR
            votes.toSet() == setOf(LOVE, PASS) -> Pairing.SPLIT
            else -> Pairing.OTHER
        }
    }

    /** Every name either person has swiped that fits the filters. */
    fun compare(s: AppState, all: List<BabyName>, f: CompareFilters, sort: CompareSort): List<BabyName> {
        val query = f.query.trim()
        fun fits(vote: String?, wanted: List<String>) = wanted.isEmpty() || (vote ?: NOT_SWIPED) in wanted
        val order = listOf(LOVE, MAYBE, PASS)
        fun place(vote: String?) = order.indexOf(vote).let { if (it < 0) order.size else it }
        return all.filter { n ->
            pairing(s, n.id) != null && fits(s.a.votes[n.id], f.a) && fits(s.b.votes[n.id], f.b) &&
                (f.origin.isEmpty() || originOf(n) in f.origin) && (f.style.isEmpty() || n.styles.any { it in f.style }) &&
                (n.name.contains(query, ignoreCase = true) || n.meaning.contains(query, ignoreCase = true))
        }.sortedWith(
            compareBy({
                when (sort) {
                    CompareSort.NAME -> 0
                    CompareSort.FIRST -> place(s.a.votes[it.id])
                    CompareSort.SECOND -> place(s.b.votes[it.id])
                    CompareSort.RANK -> if (it.rank == 0) Int.MAX_VALUE else it.rank
                }
            }, { it.name.lowercase() }),
        )
    }

    fun csv(s: AppState, shown: List<BabyName>, year: String): String {
        fun cell(text: String): String {
            // A leading quote mark stops spreadsheets running an added name as a formula.
            val safe = if (text.isNotEmpty() && text[0] in "=+-@") "'$text" else text
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        val header = listOf("Name", s.personName("a"), s.personName("b"), "Match", "Starred by", "Won", "Played", "Origin", "Meaning", "US rank $year")
        val rows = shown.map { n ->
            val (won, played) = record(s, n.id)
            listOf(
                n.name, voteLabel(s.a.votes[n.id]), voteLabel(s.b.votes[n.id]), if (isMatch(s, n.id)) "Yes" else "",
                listOf("a", "b").filter { s.choices(it).stars[n.id] == true }.joinToString(" and ") { s.personName(it) },
                if (played > 0) "$won" else "", if (played > 0) "$played" else "", n.origin, n.meaning, if (n.rank > 0) "${n.rank}" else "",
            )
        }
        return (listOf(header) + rows).joinToString("\r\n") { row -> row.joinToString(",") { cell(it) } } + "\r\n"
    }

    fun newCode(random: java.util.Random): String = buildString {
        repeat(CODE_LENGTH) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) }
    }

    fun showCode(code: String) = code.chunked(4).joinToString("-")

    /** Accepts dashes, spaces and lower case. Null if it isn't a whole code. */
    fun readCode(typed: String): String? =
        typed.uppercase().filter { it.isLetterOrDigit() }.takeIf { c -> c.length == CODE_LENGTH && c.all { it in CODE_ALPHABET } }

    /** The version in "versionCode: N", written by the build workflow. */
    fun releaseVersion(notes: String?): Int? =
        notes?.let { Regex("""versionCode:\s*(\d+)""").find(it)?.groupValues?.get(1)?.toIntOrNull() }
}
