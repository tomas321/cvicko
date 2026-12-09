package sk.cvicko.domain

import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SuggestionTest {
    private val drep = Activity(name = "Drep", kind = Kind.STRENGTH, increment = 2.5)
    private val plank = Activity(name = "Plank", kind = Kind.STRENGTH, repUnit = RepUnit.SECONDS, increment = 0.0)
    private val deadbug = Activity(name = "Dead bug", kind = Kind.STRENGTH, increment = 0.0)
    private fun e(w: Double?, r: Double) = Entry(sessionId = "s", activityId = "a", weight = w, reps = r)

    @Test
    fun addWeightWhenAllSetsAtTop() {
        val s = suggest(drep, List(4) { e(80.0, 10.0) }, "4×6–10")!!
        assertEquals(Suggestion("Návrh: pridaj váhu → 82,5 kg × 6–10", 82.5, 6.0), s)
    }

    @Test
    fun notEnoughSetsMeansOneMoreRep() {
        val s = suggest(drep, List(3) { e(80.0, 10.0) }, "4×6–10")!!
        assertEquals(80.0, s.weight)
        assertEquals(10.0, s.reps) // max horná hranica
    }

    @Test
    fun oneMoreRep() {
        val s = suggest(drep, listOf(e(80.0, 8.0), e(80.0, 7.0), e(75.0, 10.0)), "4×6–10")!!
        assertEquals(Suggestion("Návrh: 80 kg, skús 9 opak. v každej sérii", 80.0, 9.0), s)
    }

    @Test
    fun bodyweightAndSeconds() {
        assertEquals(Suggestion("Návrh: 11 opak.", null, 11.0), suggest(deadbug, listOf(e(null, 10.0)), "3×10"))
        assertEquals(Suggestion("Návrh: 50 s", null, 50.0), suggest(plank, listOf(e(null, 45.0)), "3×30–60"))
    }

    @Test
    fun noHistory() {
        assertEquals(Suggestion("", null, 6.0), suggest(drep, emptyList(), "4×6–10"))
        assertNull(suggest(drep, emptyList(), ""))
    }
}

class BestSetTest {
    private fun e(w: Double?, r: Double) = Entry(sessionId = "s", activityId = "a", weight = w, reps = r)

    @Test
    fun highestWeightThenMostReps() {
        val best = bestSet(listOf(e(10.0, 8.0), e(7.0, 12.0), e(12.0, 8.0), e(12.0, 6.0)))!!
        assertEquals(12.0, best.weight)
        assertEquals(8.0, best.reps)
    }

    @Test
    fun bodyweightUsesMostReps() {
        assertEquals(15.0, bestSet(listOf(e(null, 12.0), e(null, 15.0), e(null, 10.0)))!!.reps)
        assertNull(bestSet(emptyList()))
    }
}
