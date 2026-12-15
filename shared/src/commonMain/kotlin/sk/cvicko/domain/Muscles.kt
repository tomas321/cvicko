package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.Activity
import sk.cvicko.data.Kind
import sk.cvicko.data.Muscle
import sk.cvicko.data.Session

/** Partie, ktoré majú na postave vlastnú plochu (všetky okrem „Celé telo“). */
val BODY_MUSCLES: List<Muscle> = Muscle.entries.filter { it != Muscle.FULL_BODY }

/**
 * Pokrytie partií svalov silovými aktivitami.
 *
 * [sets] = počet sérií na partiu (pri šablóne tréningu počet aktivít). Aktivita s „Celé telo“
 * cielene nepočíta žiadnu partiu, len zapne [fullBody]: postava sa vtedy jemne zafarbí celá.
 */
data class MuscleCoverage(
    val sets: Map<Muscle, Int>,
    /** Aktivity označené „Celé telo“ (napr. angličáky), v poradí prvého výskytu. */
    val fullBody: List<String> = emptyList(),
) {
    val trained: Set<Muscle> get() = sets.keys
    val isEmpty: Boolean get() = sets.isEmpty() && fullBody.isEmpty()

    /** Partie bez cieleného tréningu v poradí enumu. */
    val untrained: List<Muscle> get() = BODY_MUSCLES.filter { it !in sets }

    /** Krátky text k postave, napr. pod obrázkom alebo v reporte; [counts] = s počtom sérií. */
    fun summary(counts: Boolean = true): List<String> {
        if (isEmpty) return listOf("Zatiaľ bez zapísanej silovej série.")
        val out = mutableListOf<String>()
        if (sets.isNotEmpty()) {
            out += "Precvičené: " + BODY_MUSCLES.filter { it in sets }
                .joinToString(", ") { if (counts) "${it.label} (${setsWord(sets.getValue(it))})" else it.label }
        }
        if (fullBody.isNotEmpty()) out += "Celé telo: " + fullBody.joinToString(", ")
        if (untrained.isNotEmpty()) {
            out += "Bez cieleného tréningu: " + untrained.joinToString(", ") { it.label }
        }
        return out
    }

    companion object {
        val EMPTY = MuscleCoverage(emptyMap())
    }
}

/** 1 séria, 2 série, 5 sérií. */
fun setsWord(n: Int): String = "$n " + when {
    n == 1 -> "séria"
    n in 2..4 -> "série"
    else -> "sérií"
}

private class CoverageBuilder {
    val sets = mutableMapOf<Muscle, Int>()
    val fullBody = mutableListOf<String>()

    fun add(a: Activity, count: Int) {
        if (a.kind != Kind.STRENGTH || count <= 0) return
        if (Muscle.FULL_BODY in a.muscles && a.name !in fullBody) fullBody += a.name
        for (m in a.muscles) if (m != Muscle.FULL_BODY) sets[m] = (sets[m] ?: 0) + count
    }

    fun build() = MuscleCoverage(sets.toMap(), fullBody.toList())
}

/** Silové aktivity šablóny tréningu (čo tréning plánuje precvičiť); počíta sa 1 za aktivitu. */
fun Journal.trainingCoverage(trainingId: String?): MuscleCoverage = activityCoverage(
    trainingItems(trainingId).mapNotNull { activities[it.activityId] }.distinctBy { it.id },
)

/** To isté pre ľubovoľný zoznam aktivít, napr. neuložený editor tréningu. */
fun activityCoverage(list: List<Activity>): MuscleCoverage {
    val b = CoverageBuilder()
    list.distinctBy { it.id }.forEach { b.add(it, 1) }
    return b.build()
}

/** Čo sa v tréningoch naozaj precvičilo: zapísané silové série (s opakovaniami alebo sekundami). */
fun Journal.sessionsCoverage(list: List<Session>): MuscleCoverage {
    val b = CoverageBuilder()
    for (s in list) {
        sessionEntries(s.id).filter { it.reps != null }.groupBy { it.activityId }.forEach { (aid, sets) ->
            activities[aid]?.let { b.add(it, sets.size) }
        }
    }
    return b.build()
}

fun Journal.sessionCoverage(session: Session): MuscleCoverage = sessionsCoverage(listOf(session))

/** Pokrytie za týždeň od pondelka [ws] (všetky tréningy týždňa). */
fun Journal.weekCoverage(ws: LocalDate): MuscleCoverage {
    val we = ws.plusDays(7)
    return sessionsCoverage(sessions.filter { sessionDate(it) >= ws && sessionDate(it) < we })
}

/**
 * Sekcia reportu o partiách svalov. Pridáva sa až za report zhodný so serverom
 * ([buildReport]), lebo server partie svalov nepozná.
 */
fun Journal.muscleReportSection(ws: LocalDate): List<String> {
    val c = weekCoverage(ws)
    if (c.isEmpty) return emptyList()
    return listOf("## Partie svalov") + c.summary().map { "- $it" }
}

/** Report v appke: [buildReport] (zhodný so serverom) a za ním [muscleReportSection]. */
fun Journal.buildAppReport(ws: LocalDate, today: LocalDate): String {
    val base = buildReport(ws, today)
    val muscles = muscleReportSection(ws)
    if (muscles.isEmpty()) return base
    return base.trimEnd() + "\n\n" + muscles.joinToString("\n") + "\n"
}
