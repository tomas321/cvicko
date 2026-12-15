package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.DayPlan
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DayPlanTest {
    private val today = LocalDate(2026, 12, 6)
    private val wed = WS.plusDays(2) // lezenie v pláne
    private val fri = WS.plusDays(4) // voľno v pláne

    private fun day(j: Journal, d: LocalDate) = j.calendar(WS, WS.plusDays(6), today).first { it.date == d }

    @Test
    fun dayOverridesWeeklyPlan() {
        val f = Fixture()
        f.dayPlans += DayPlan(date = wed.toString(), trainingId = null) // voľno namiesto lezenia
        f.dayPlans += DayPlan(date = fri.toString(), trainingId = f.tr("Sila A").id)
        val j = f.journal(startDate = WS)

        val w = day(j, wed)
        assertNull(w.planned)
        assertFalse(w.missed)
        assertTrue(w.changed)
        assertEquals("Lezenie", j.weeklyPlanned(wed)?.training?.name)

        val fr = day(j, fri)
        assertEquals("Sila A", fr.planned?.training?.name)
        assertTrue(fr.missed)
        assertTrue(fr.changed)

        assertFalse(day(j, WS).changed)
        assertTrue(j.isOffPlan(f.tr("Lezenie"), wed))
        assertFalse(j.isOffPlan(f.tr("Sila A"), fri))
    }

    @Test
    fun deletedOverrideFollowsPlan() {
        val f = Fixture()
        f.dayPlans += DayPlan(date = wed.toString(), trainingId = null, deleted = true)
        val w = day(f.journal(startDate = WS), wed)
        assertEquals("Lezenie", w.planned?.training?.name)
        assertFalse(w.changed)
    }

    @Test
    fun overrideWithSameTrainingIsNotChanged() {
        val f = Fixture()
        f.dayPlans += DayPlan(date = wed.toString(), trainingId = f.tr("Lezenie").id)
        assertFalse(day(f.journal(startDate = WS), wed).changed)
    }

    @Test
    fun freezeKeepsPastDaysWhenPlanChanges() {
        val f = Fixture()
        val frozen = freezePastDays(f.seed.plan, emptyList(), setOf(2), WS, WS.plusDays(9), now = 1L)
        // len minulá streda; streda o týždeň (dnes) sa už riadi novým plánom
        assertEquals(listOf(wed.toString()), frozen.map { it.date })
        assertEquals(f.tr("Lezenie").id, frozen.single().trainingId)

        // v strede sa lezenie zruší, minulá streda ostane v kalendári ako vynechané lezenie
        val newPlan = f.seed.plan.map { if (it.day == 2) it.copy(trainingId = null) else it }
        val j = Journal(
            f.seed.activities, f.seed.trainings, f.seed.items, newPlan, emptyList(), emptyList(),
            startDate = WS, tz = TZ, dayPlans = frozen,
        )
        val w = j.calendar(WS, WS.plusDays(9), WS.plusDays(9)).associateBy { it.date }
        assertEquals("Lezenie", w.getValue(wed).planned?.training?.name)
        assertTrue(w.getValue(wed).missed)
        assertNull(w.getValue(WS.plusDays(9)).planned)
    }

    @Test
    fun freezeSkipsExistingAndRevivesDeleted() {
        val f = Fixture()
        val kept = DayPlan(date = wed.toString(), trainingId = f.tr("Sila B").id)
        assertTrue(freezePastDays(f.seed.plan, listOf(kept), setOf(2), WS, WS.plusDays(7), 1L).isEmpty())

        val gone = kept.copy(deleted = true)
        val revived = freezePastDays(f.seed.plan, listOf(gone), setOf(2), WS, WS.plusDays(7), 1L).single()
        assertEquals(gone.id, revived.id)
        assertFalse(revived.deleted)
        assertEquals(f.tr("Lezenie").id, revived.trainingId)
    }

    @Test
    fun freezeAddsRestDaysSoNewTrainingIsNotMissedRetroactively() {
        val f = Fixture()
        val frozen = freezePastDays(f.seed.plan, emptyList(), setOf(4), WS, WS.plusDays(7), 1L)
        assertNull(frozen.single().trainingId)
        val newPlan = f.seed.plan.map { if (it.day == 4) it.copy(trainingId = f.tr("Sila A").id) else it }
        val j = Journal(
            f.seed.activities, f.seed.trainings, f.seed.items, newPlan, emptyList(), emptyList(),
            startDate = WS, tz = TZ, dayPlans = frozen,
        )
        assertFalse(j.calendar(fri, fri, WS.plusDays(7)).single().missed)
    }

    @Test
    fun reportCountsDayOverrides() {
        val f = Fixture()
        f.dayPlans += DayPlan(date = fri.toString(), trainingId = f.tr("Sila A").id)
        assertContains(f.journal().buildReport(WS, today), "**Tréningy:** 0 z 7 plánovaných")
    }
}
