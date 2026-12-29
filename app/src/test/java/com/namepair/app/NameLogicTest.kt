package com.namepair.app

import com.namepair.app.data.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class NameLogicTest {
    private val tsv = listOf("src/main/assets/names.tsv", "app/src/main/assets/names.tsv").map(::File).first { it.exists() }.readText()
    private val names = NameLogic.parse(tsv)
    private fun state(a: Map<String, String> = emptyMap(), b: Map<String, String> = emptyMap()) =
        AppState(me = "a", a = Choices(a), b = Choices(b))

    @Test fun nameListIsComplete() {
        assertTrue(names.size >= 1000)
        assertEquals(names.size, names.map { it.id }.toSet().size)
        assertTrue(names.all { it.rates.size == 13 && it.rates.all { r -> r >= 0 } })
        assertTrue(names.flatMap { it.styles }.all { it in NameLogic.STYLES })
        assertEquals("2020", NameLogic.dataYear(tsv))
    }

    @Test fun bothPhonesSeeTheSameOrder() {
        val s = state()
        assertEquals(NameLogic.deck(names, s), NameLogic.deck(names.shuffled(), s.copy(me = "b")))
    }

    @Test fun swipedNamesLeaveOnlyMyDeck() {
        val s = state(a = mapOf("henry" to PASS))
        assertFalse(NameLogic.deck(names, s).any { it.id == "henry" })
        assertTrue(NameLogic.deck(names, s.copy(me = "b")).any { it.id == "henry" })
    }

    @Test fun addedNamesComeFirst() {
        val all = NameLogic.allNames(names, mapOf(NameLogic.idFor("Zé") to CustomName("Zé", "Grandpa", "b"), "henry" to CustomName("Henry")))
        assertEquals(names.size + 1, all.size)
        assertEquals("Zé", NameLogic.deck(all, state()).first().name)
    }

    @Test fun matchesNeedTwoLoves() {
        val s = state(mapOf("leo" to LOVE, "max" to LOVE, "sam" to MAYBE, "ian" to PASS), mapOf("leo" to LOVE, "max" to MAYBE, "sam" to MAYBE, "ian" to LOVE))
        assertEquals(setOf("leo"), NameLogic.matchIds(s))
        assertEquals(setOf("max"), NameLogic.nearIds(s))
    }

    @Test fun filtersCombine() {
        val f = Filters(first = listOf("H"), length = listOf(NameLogic.LENGTHS[1]), origin = listOf("German"))
        val hits = names.filter { NameLogic.matchesFilters(it, f) }
        assertTrue(hits.any { it.name == "Henry" })
        assertTrue(hits.all { it.name.startsWith("H") && it.name.length in 5..6 && it.origin == "German" })
        assertEquals(names.size, names.count { NameLogic.matchesFilters(it, Filters()) })
    }

    @Test fun headToHeadRanksAndEnds() {
        val love = listOf("leo", "max", "sam").associateWith { LOVE }
        var s = state(love, love)
        assertEquals(3, NameLogic.duelsLeft(s))
        var rounds = 0
        while (true) {
            val (x, y) = NameLogic.nextDuel(s) ?: break
            val winner = if ("sam" in listOf(x, y)) "sam" else "leo"
            s = s.copy(a = s.a.copy(duels = s.a.duels + (NameLogic.duelKey(x, y) to winner)))
            rounds++
        }
        assertEquals(3, rounds)
        assertEquals(0, NameLogic.duelsLeft(s))
        assertEquals(listOf("sam", "leo", "max"), NameLogic.rankedMatches(s, listOf("leo", "max", "sam").map { BabyName(it, it) }).map { it.id })
    }

    @Test fun pendingSwipesDontFlicker() {
        val (merged, left) = NameLogic.reconcile(mapOf("leo" to LOVE, "ian" to PASS), mapOf("leo" to LOVE, "max" to MAYBE, "ian" to null))
        assertEquals(mapOf("leo" to LOVE, "max" to MAYBE), merged)
        assertEquals(mapOf("max" to MAYBE, "ian" to null), left)
        assertTrue(NameLogic.reconcile(merged, left).second.isEmpty())
    }

    @Test fun codesRoundTrip() {
        val code = NameLogic.newCode(java.util.Random(1))
        assertEquals(code, NameLogic.readCode(" " + NameLogic.showCode(code).lowercase()))
        assertNull(NameLogic.readCode("ABC"))
        assertNull(NameLogic.readCode("ABCDEFGHIJK0"))
        assertTrue(Regex("^[A-HJ-NP-Z2-9]{12}$").matches(code))
    }

    @Test fun readsReleaseVersion() {
        assertEquals(42, NameLogic.releaseVersion("versionCode: 42 (built from abc)"))
        assertNull(NameLogic.releaseVersion("no version"))
    }
}
