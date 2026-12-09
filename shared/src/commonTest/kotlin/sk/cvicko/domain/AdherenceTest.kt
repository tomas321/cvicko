package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdherenceTest {
    @Test
    fun parseGoals() {
        assertEquals(CardioGoal.Minutes(90.0), parseCardioGoal("1,5–3 h"))
        assertEquals(CardioGoal.Minutes(30.0), parseCardioGoal("30–45 min"))
        assertEquals(CardioGoal.Km(0.8), parseCardioGoal("8–10× 100 m, pauza 30 s"))
        assertNull(parseCardioGoal("podľa lekcie"))
        assertEquals(StrengthGoal(4, 6, 10), parseStrengthGoal("4×6–10"))
        assertEquals(StrengthGoal(3, 10, 10), parseStrengthGoal("3x10"))
        assertNull(parseStrengthGoal(""))
    }

    private val strength = Activity(name = "Drep", kind = Kind.STRENGTH)
    private fun e(w: Double?, r: Double) = Entry(sessionId = "s", activityId = "a", weight = w, reps = r)

    @Test
    fun strengthStatus() {
        val full = listOf(e(80.0, 8.0), e(80.0, 7.0), e(80.0, 6.0), e(80.0, 6.0))
        assertEquals(Status.GREEN, itemStatus(strength, "4×6–10", full, 80.0).status)
        assertEquals(Status.ORANGE, itemStatus(strength, "4×6–10", full, 82.5).status) // nižšia váha
        assertEquals(Status.ORANGE, itemStatus(strength, "4×6–10", full.take(2), 80.0).status)
        assertEquals(Status.RED, itemStatus(strength, "4×6–10", full.take(1), 80.0).status)
        assertEquals(Status.RED, itemStatus(strength, "4×6–10", emptyList(), 80.0).status)
        assertEquals("4/4 sérií v cieli · 80 kg × 8, 80 kg × 7, 80 kg × 6, 80 kg × 6",
            itemStatus(strength, "4×6–10", full, 80.0).detail)
    }

    @Test
    fun cardioStatus() {
        val a = Activity(name = "Plávanie", kind = Kind.CARDIO)
        fun c(d: Double, k: Double? = null) = Entry(sessionId = "s", activityId = "a", durationMin = d, distanceKm = k)
        assertEquals(Status.GREEN, itemStatus(a, "30–45 min", listOf(c(35.0)), null).status)
        assertEquals(Status.ORANGE, itemStatus(a, "30–45 min", listOf(c(20.0)), null).status)
        assertEquals(Status.RED, itemStatus(a, "1,5–3 h", listOf(c(40.0)), null).status)
        assertEquals(Status.GREEN, itemStatus(a, "8–10× 100 m", listOf(c(40.0, 0.9)), null).status)
        assertEquals(Status.GREEN, itemStatus(a, "podľa lekcie", listOf(c(5.0)), null).status)
    }

    @Test
    fun funStatus() {
        val a = Activity(name = "Lezenie", kind = Kind.FUN)
        val entry = Entry(sessionId = "s", activityId = "a", durationMin = 90.0)
        assertEquals(ItemStatus(Status.GREEN, "90 min"), itemStatus(a, "", listOf(entry), null))
        assertEquals(Status.RED, itemStatus(a, "", emptyList(), null).status)
    }

    @Test
    fun combineThresholds() {
        assertEquals(Status.GREEN, combine(listOf(Status.GREEN, Status.GREEN, Status.GREEN, Status.ORANGE)))
        // 5/3 = 1,666… je pod hranicou 1,67
        assertEquals(Status.ORANGE, combine(listOf(Status.GREEN, Status.GREEN, Status.ORANGE)))
        assertEquals(Status.ORANGE, combine(listOf(Status.GREEN, Status.ORANGE, Status.RED)))
        assertEquals(Status.RED, combine(listOf(Status.ORANGE, Status.RED, Status.RED)))
        assertEquals(Status.RED, combine(emptyList()))
    }

    @Test
    fun calendar() {
        val j = serverFixture().journal(startDate = LocalDate(2026, 11, 1))
        val days = j.calendar(WS, WS.plusDays(6), LocalDate(2026, 12, 6)).associateBy { it.date }
        val mon = days.getValue(LocalDate(2026, 11, 30))
        assertEquals("🏋️", mon.sessions.single().icon)
        assertEquals(6, mon.sessions.single().status.items.size)
        assertTrue(days.getValue(LocalDate(2026, 12, 2)).missed) // lezenie v pláne, nezapísané
        assertFalse(days.getValue(LocalDate(2026, 12, 4)).missed) // piatok voľno
        assertFalse(days.getValue(LocalDate(2026, 12, 6)).missed) // dnes sa ešte nepočíta
        // pred dátumom prvého spustenia sa vynechané dni nepočítajú
        val early = serverFixture().journal(startDate = LocalDate(2026, 12, 3))
        assertFalse(early.calendar(WS, WS.plusDays(6), LocalDate(2026, 12, 6)).first { it.date == LocalDate(2026, 12, 2) }.missed)
    }

    @Test
    fun weightDropComparedToPreviousSession() {
        val f = Fixture()
        f.addSession("Sila A", WS.plusDays(-7), listOf(Triple("Drep / goblet drep", 85.0, 10.0)))
        val s = f.addSession("Sila A", WS, List(4) { Triple("Drep / goblet drep", 80.0, 10.0) })
        val item = f.journal().sessionStatus(s).items.first { it.item.activity.name == "Drep / goblet drep" }
        assertEquals(Status.ORANGE, item.status)
        assertTrue("váha nižšia ako minule (85 kg)" in item.detail)
    }

    @Test
    fun extraActivityIsAppended() {
        val f = Fixture()
        val s = f.addSession("Lezenie", WS, cardio = listOf(CardioRow("Lezenie", 60.0), CardioRow("Plank", null)))
        val items = f.journal().sessionItems(s).map { it.activity.name }
        assertEquals(listOf("Lezenie", "Plank"), items)
    }
}

class PreviousSameTrainingTest {
    @Test
    fun prefersLastSessionOfSameTraining() {
        val f = Fixture()
        f.addSession("Sila A", WS, listOf(Triple("Hip thrust", 50.0, 10.0)))
        f.addSession("Sila B", WS.plusDays(2), listOf(Triple("Hip thrust", 60.0, 12.0), Triple("Plank", null, 40.0)))
        val now = f.addSession("Sila A", WS.plusDays(7), finished = false)
        val j = f.journal()
        val (s, entries) = j.previousSameTraining(f.act("Hip thrust").id, now)!!
        assertEquals("Sila A", s.trainingName)
        assertEquals(50.0, entries.single().weight)
        // aktivita, ktorá v tejto šablóne ešte nebola: posledný tréning s ňou
        assertEquals(40.0, j.previousSameTraining(f.act("Plank").id, now)!!.second.single().reps)
    }
}

class OffPlanTest {
    @Test
    fun otherTrainingInsteadOfPlanned() {
        val f = Fixture()
        f.addSession("Sila B", WS) // pondelok má v pláne Silu A
        val off = f.journal().offPlan(WS)!!
        assertEquals("Sila A", off.missing.name)
        assertEquals(listOf("Sila B"), off.done.map { it.trainingName })
        assertEquals(listOf(WS.plusDays(4)), off.freeDays) // piatok je voľno
    }

    @Test
    fun noBannerWhilePlannedDoneRunningOrFreeDay() {
        val f = Fixture()
        f.addSession("Sila B", WS, finished = false)
        assertNull(f.journal().offPlan(WS)) // ešte beží
        f.addSession("Sila A", WS)
        assertNull(f.journal().offPlan(WS)) // plánovaný je odcvičený
        f.addSession("Sila B", WS.plusDays(4))
        assertNull(f.journal().offPlan(WS.plusDays(4))) // voľný deň
    }

    @Test
    fun isOffPlan() {
        val f = Fixture()
        val j = f.journal()
        assertFalse(j.isOffPlan(f.tr("Sila A"), WS))
        assertTrue(j.isOffPlan(f.tr("Sila B"), WS))
        assertTrue(j.isOffPlan(null, WS))
        assertFalse(j.isOffPlan(null, WS.plusDays(4)))
    }
}

class MissedDayTest {
    @Test
    fun otherTrainingOnPlannedDayIsNotMissed() {
        val f = Fixture()
        // streda má v pláne lezenie, odcvičené bolo plávanie
        f.addSession("Plávanie – intervaly", WS.plusDays(2), cardio = listOf(CardioRow("Plávanie – intervaly", 45.0)))
        val wed = f.journal(startDate = WS).calendar(WS, WS.plusDays(6), WS.plusDays(7)).first { it.date == WS.plusDays(2) }
        assertFalse(wed.missed)
        // zapísané až na druhý deň: streda je vynechaná, kým sa tréning v kalendári nepresunie
        val g = Fixture()
        g.addSession("Plávanie – intervaly", WS.plusDays(3))
        assertTrue(g.journal(startDate = WS).calendar(WS, WS.plusDays(6), WS.plusDays(7)).first { it.date == WS.plusDays(2) }.missed)
    }
}
