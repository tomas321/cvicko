package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.Activity
import sk.cvicko.data.Muscle
import sk.cvicko.ui.BODY_BACK
import sk.cvicko.ui.BODY_FRONT
import sk.cvicko.ui.BODY_H
import sk.cvicko.ui.BODY_OUTLINE
import sk.cvicko.ui.BODY_W
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MusclesTest {
    private val muscles = mapOf(
        "Drep / goblet drep" to setOf(Muscle.QUADS, Muscle.GLUTES),
        "Tlaky na lavici" to setOf(Muscle.CHEST, Muscle.TRICEPS, Muscle.SHOULDERS),
        "Príťahy činky v predklone" to setOf(Muscle.LATS, Muscle.TRAPS, Muscle.BICEPS),
        "Plank" to setOf(Muscle.CORE),
        "Hip thrust" to setOf(Muscle.GLUTES, Muscle.HAMSTRINGS),
        "Burpees" to setOf(Muscle.FULL_BODY),
        // kardio sa nepočíta, ani keby malo partie
        "Plávanie – intervaly" to setOf(Muscle.LATS, Muscle.SHOULDERS),
    )

    private fun Fixture.withMuscles(): Journal = Journal(
        seed.activities.map { a -> muscles[a.name]?.let { a.copy(muscles = it) } ?: a },
        seed.trainings, seed.items, seed.plan, sessions, entries, body, null, TZ, dayPlans,
    )

    @Test
    fun sessionCountsLoggedSets() {
        val f = Fixture()
        val s = f.addSession(
            "Sila A", WS,
            listOf(
                Triple("Drep / goblet drep", 80.0, 8.0),
                Triple("Drep / goblet drep", 80.0, 8.0),
                Triple("Tlaky na lavici", 70.0, 8.0),
            ),
        )
        val c = f.withMuscles().sessionCoverage(s)
        assertEquals(mapOf(Muscle.QUADS to 2, Muscle.GLUTES to 2, Muscle.CHEST to 1, Muscle.TRICEPS to 1, Muscle.SHOULDERS to 1), c.sets)
        assertTrue(c.fullBody.isEmpty())
        assertEquals(
            listOf(
                Muscle.TRAPS, Muscle.LATS, Muscle.LOWER_BACK, Muscle.REAR_DELTS, Muscle.BICEPS,
                Muscle.FOREARMS, Muscle.CORE, Muscle.HAMSTRINGS, Muscle.CALVES,
            ),
            c.untrained,
        )
    }

    @Test
    fun weekSkipsCardioAndOtherWeeks() {
        val f = serverFixture()
        val c = f.withMuscles().weekCoverage(WS)
        // Sila A (4 cviky × 1 séria) + Sila B (hip thrust), plávanie nie
        assertEquals(2, c.sets[Muscle.GLUTES])
        assertEquals(1, c.sets[Muscle.LATS])
        assertEquals(1, c.sets[Muscle.CORE])
        assertFalse(Muscle.CALVES in c.trained)
    }

    @Test
    fun emptyWhenNothingTagged() {
        val f = serverFixture()
        val j = Journal(
            f.seed.activities.map { it.copy(muscles = emptySet()) },
            f.seed.trainings, f.seed.items, f.seed.plan, f.sessions, f.entries, f.body, null, TZ, f.dayPlans,
        )
        assertTrue(j.weekCoverage(WS).isEmpty)
        assertEquals(emptyList(), j.muscleReportSection(WS))
        assertEquals(j.buildReport(WS, LocalDate(2026, 12, 6)), j.buildAppReport(WS, LocalDate(2026, 12, 6)))
    }

    @Test
    fun fullBodyIsListedSeparately() {
        val c = activityCoverage(
            listOf(
                Activity(name = "Burpees", muscles = setOf(Muscle.FULL_BODY)),
                Activity(name = "Výpady", muscles = setOf(Muscle.QUADS, Muscle.FULL_BODY)),
            ),
        )
        assertEquals(listOf("Burpees", "Výpady"), c.fullBody)
        assertEquals(setOf(Muscle.QUADS), c.trained)
        assertContains(c.summary(), "Celé telo: Burpees, Výpady")
    }

    @Test
    fun reportSectionAfterServerReport() {
        val j = serverFixture().withMuscles()
        val today = LocalDate(2026, 12, 6)
        val server = j.buildReport(WS, today)
        val app = j.buildAppReport(WS, today)
        assertTrue(app.startsWith(server.trimEnd()))
        assertEquals(
            "## Partie svalov\n" +
                "- Precvičené: Hrudník 1× (1 séria), Horný chrbát (trapézy) 1× (1 séria), " +
                "Široký chrbtový 1× (1 séria), Ramená 1× (1 séria), " +
                "Biceps 1× (1 séria), Triceps 1× (1 séria), Core a brucho 1× (1 séria), " +
                "Zadok 2× (2 série), Predné stehná 1× (1 séria), Zadné stehná 1× (1 séria)\n" +
                "- Bez cieleného tréningu: Spodný chrbát, Zadné ramená, Predlaktia, Lýtka\n" +
                "- Farba = počet aktivít na partiu za týždeň (série sa nerátajú): zelená 1–2 ideál · zelená s červenými bodkami 3 trochu veľa · červená 4 a viac priveľa\n",
            app.substring(server.trimEnd().length + 2),
        )
    }

    @Test
    fun greenLevelCountsActivitiesNotSets() {
        val f = Fixture()
        val bench = Triple<String, Double?, Double>("Tlaky na lavici", 70.0, 8.0)
        val row = Triple<String, Double?, Double>("Príťahy činky v predklone", 60.0, 10.0)
        f.addSession("Sila A", WS, listOf(bench, bench, bench, row)) // 3 série = 1 zásah hrudníka
        f.addSession("Sila B", WS.plusDays(3), listOf(bench, Triple("Hip thrust", 60.0, 10.0)))
        f.addSession("Sila B", WS.plusDays(7), listOf(bench)) // ďalší týždeň
        val j = f.withMuscles()
        val c = j.weekCoverage(WS)
        assertEquals(4, c.sets[Muscle.CHEST])
        assertEquals(2, c.hits[Muscle.CHEST])
        assertEquals(1, c.level(Muscle.CHEST))
        assertEquals(1, c.level(Muscle.LATS))
        assertEquals(0, c.level(Muscle.CALVES))
        // aktivity na hrudník v jednom tréningu: 1–2 = ideál, 3 = trochu veľa, 4 a viac = priveľa
        val chest = setOf(Muscle.CHEST)
        val one = activityCoverage(listOf(Activity(name = "Tlak s osou", muscles = chest), Activity(name = "Tlak s jednoručkami", muscles = chest)))
        assertEquals(1, one.level(Muscle.CHEST))
        val n = { k: Int -> activityCoverage((1..k).map { Activity(name = "A$it", muscles = chest) }).level(Muscle.CHEST) }
        assertEquals(listOf(1, 1, 2, 3, 3), (1..5).map(n))
    }

    @Test
    fun wholeBackCoversEveryBackPart() {
        val c = activityCoverage(
            listOf(
                Activity(name = "Veslovanie", muscles = setOf(Muscle.BACK, Muscle.LATS)),
                Activity(name = "Zhyby", muscles = setOf(Muscle.LATS)),
            ),
        )
        assertEquals(Muscle.BACK_PARTS, c.trained)
        assertEquals(2, c.hits[Muscle.LATS]) // „Celý chrbát“ + široký chrbtový v jednej aktivite = 1 zásah
        assertEquals(1, c.hits[Muscle.LOWER_BACK])
        assertFalse(Muscle.BACK in c.trained)
        assertFalse(Muscle.BACK in BODY_MUSCLES)
    }

    @Test
    fun everyMuscleHasAPlaceOnTheFigure() {
        val drawn = (BODY_FRONT + BODY_BACK).mapNotNull { it.muscle }.toSet()
        assertEquals(BODY_MUSCLES.toSet(), drawn)
        for (s in BODY_OUTLINE + BODY_FRONT + BODY_BACK) {
            assertTrue(s.left < s.right && s.top < s.bottom, "$s")
            assertTrue(s.left >= 0f && s.right <= BODY_W && s.top >= 0f && s.bottom <= BODY_H, "$s")
        }
    }
}
