package com.namepair.app.data

const val LOVE = "y"
const val MAYBE = "m"
const val PASS = "n"

/** One boy name. [rates] is boys per 100,000 for each decade from 1900. [rank] 0 means not ranked. */
data class BabyName(
    val id: String,
    val name: String,
    val origin: String = "",
    val meaning: String = "",
    val styles: List<String> = emptyList(),
    val rank: Int = 0,
    val rates: List<Int> = emptyList(),
    val addedBy: String? = null,
)

/** One person's choices. Every field needs a default, or older saves stop loading. */
data class Choices(
    val votes: Map<String, String> = emptyMap(),
    val stars: Map<String, Boolean> = emptyMap(),
    /** "id|id" (sorted) to the id that won. */
    val duels: Map<String, String> = emptyMap(),
)

data class CustomName(val name: String = "", val note: String = "", val by: String = "a")

/** How two people's swipes on one name compare. */
enum class Pairing(val label: String) {
    BOTH_LOVE("Both love"), NEAR("Love and maybe"), SPLIT("Love and pass"), BOTH_PASS("Both pass"), OTHER("Other mixes"), WAITING("One has swiped"),
}

enum class CompareSort(val label: String) { NAME("Name"), FIRST("First person"), SECOND("Second person"), RANK("US rank") }

/** Empty means no limit. Votes are "y", "m", "n" or [NameLogic.NOT_SWIPED]. */
data class CompareFilters(
    val query: String = "",
    val a: List<String> = emptyList(),
    val b: List<String> = emptyList(),
    val origin: List<String> = emptyList(),
    val style: List<String> = emptyList(),
)

/** Empty means no limit. */
data class Filters(
    val first: List<String> = emptyList(),
    val last: List<String> = emptyList(),
    val length: List<String> = emptyList(),
    val origin: List<String> = emptyList(),
    val style: List<String> = emptyList(),
) {
    val count get() = listOf(first, last, length, origin, style).count { it.isNotEmpty() }
}

data class AppState(
    /** "a" or "b": who uses this phone. Null until setup is done. */
    val me: String? = null,
    /** The shared list this phone is connected to, or null when it's only on this phone. */
    val code: String? = null,
    val nameA: String = "",
    val nameB: String = "",
    val middle: String = "",
    val last: String = "",
    val a: Choices = Choices(),
    val b: Choices = Choices(),
    val custom: Map<String, CustomName> = emptyMap(),
    val seenMatches: List<String> = emptyList(),
    val filters: Filters = Filters(),
) {
    fun choices(slot: String) = if (slot == "a") a else b
    fun personName(slot: String) = (if (slot == "a") nameA else nameB).ifBlank { if (slot == "a") "First person" else "Your partner" }
    fun withChoices(slot: String, c: Choices) = if (slot == "a") copy(a = c) else copy(b = c)
    val mine get() = choices(me ?: "a")
    val other get() = if (me == "b") "a" else "b"
}
