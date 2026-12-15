package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import sk.cvicko.data.BodyMeasurement
import sk.cvicko.data.DayPlan
import sk.cvicko.data.Entry

import sk.cvicko.data.Session

val TZ = TimeZone.of("Europe/Bratislava")

/** Pondelok testovaného týždňa (rovnaký ako v testoch servera). */
val WS = LocalDate(2026, 11, 30)

fun LocalDate.at(hour: Int, minute: Int = 0): Long = atTime(LocalTime(hour, minute)).toInstant(TZ).toEpochMilliseconds()

/** Testovacie dáta zo seedu servera, do ktorých sa pridávajú tréningy ako v `server/tests/test_app.py`. */
class Fixture {
    val seed = ServerSeed.build()
    val sessions = mutableListOf<Session>()
    val entries = mutableListOf<Entry>()
    val body = mutableListOf<BodyMeasurement>()

    fun act(name: String) = seed.activities.first { it.name == name }
    fun tr(name: String) = seed.trainings.first { it.name == name }

    fun addSession(
        training: String,
        day: LocalDate,
        sets: List<Triple<String, Double?, Double>> = emptyList(),
        cardio: List<CardioRow> = emptyList(),
        finished: Boolean = true,
    ): Session {
        val t = tr(training)
        val s = Session(
            trainingId = t.id, trainingName = t.name, startedAt = day.at(18),
            finishedAt = if (finished) day.at(19) else null,
        )
        sessions += s
        var minute = 10
        for ((a, w, r) in sets) {
            entries += Entry(sessionId = s.id, activityId = act(a).id, createdAt = day.at(18, minute++), weight = w, reps = r)
        }
        for (c in cardio) {
            entries += Entry(
                sessionId = s.id, activityId = act(c.activity).id, createdAt = day.at(18, minute++),
                durationMin = c.duration, distanceKm = c.distance, rpe = c.rpe,
            )
        }
        return s
    }

    val dayPlans = mutableListOf<DayPlan>()

    fun journal(startDate: LocalDate? = null) = Journal(
        seed.activities, seed.trainings, seed.items, seed.plan, sessions, entries, body, startDate, TZ, dayPlans,
    )
}

data class CardioRow(val activity: String, val duration: Double?, val distance: Double? = null, val rpe: Double? = null)

/** Dáta z testov servera: 4 týždne Sila A + plávanie, Sila B v testovanom týždni a dve merania. */
fun serverFixture(): Fixture = Fixture().apply {
    val weeks = listOf(3, 2, 1, 0).map { WS.plusDays(-7 * it) }
    val drep = listOf(80.0 to 8.0, 80.0 to 10.0, 82.5 to 8.0, 82.5 to 9.0) // progres
    val bench = listOf(70.0 to 8.0, 70.0 to 8.0, 70.0 to 8.0, 70.0 to 8.0) // stagnácia
    val row = listOf(60.0 to 10.0, 60.0 to 10.0, 60.0 to 10.0, 60.0 to 9.0) // stagnácia (bez PR 3 týždne)
    val plank = listOf(45.0, 50.0, 55.0, 55.0) // bez zmeny
    weeks.forEachIndexed { i, ws ->
        addSession(
            "Sila A", ws,
            listOf(
                Triple("Drep / goblet drep", drep[i].first, drep[i].second),
                Triple("Tlaky na lavici", bench[i].first, bench[i].second),
                Triple("Príťahy činky v predklone", row[i].first, row[i].second),
                Triple("Plank", null, plank[i]),
            ),
        )
        addSession(
            "Plávanie – intervaly", ws.plusDays(1),
            cardio = listOf(CardioRow("Plávanie – intervaly", 40.0 + i * 5, 1.8 + i * 0.2, 7.0)),
        )
    }
    addSession("Sila B", WS.plusDays(3), listOf(Triple("Hip thrust", 60.0, 12.0)))
    body += BodyMeasurement(date = WS.plusDays(-6).toString(), weight = 92.0, waist = 98.0)
    body += BodyMeasurement(date = WS.plusDays(6).toString(), weight = 91.4, waist = 97.0)
}
