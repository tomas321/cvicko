package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.Activity
import sk.cvicko.data.Kind
import sk.cvicko.data.Muscle
import sk.cvicko.data.Session

/** Partie, ktoré majú na postave vlastnú plochu (okrem „Celé telo“ a „Celý chrbát“, ten sa rozpadne na časti). */
val BODY_MUSCLES: List<Muscle> = Muscle.entries.filter { it != Muscle.FULL_BODY && it != Muscle.BACK }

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
    /**
     * Koľkokrát partiu zasiahla nejaká aktivita: každá aktivita v každom tréningu raz,
     * bez ohľadu na počet sérií (tlak s osou + tlak s jednoručkami = 2).
     */
    val hits: Map<Muscle, Int> = sets.mapValues { 1 },
) {
    val trained: Set<Muscle> get() = sets.keys
    val isEmpty: Boolean get() = sets.isEmpty() && fullBody.isEmpty()

    /** Partie bez cieleného tréningu v poradí enumu. */
    val untrained: List<Muscle> get() = BODY_MUSCLES.filter { it !in sets }

    /**
     * Vyváženosť partie v týždennom reporte podľa [hits]: 1–2 aktivity = ideál (1),
     * 3 = trochu veľa (2), 4 a viac = priveľa, chýba rozmanitosť (3). 0 = partia sa neprecvičila.
     */
    fun level(m: Muscle): Int = when (hits[m] ?: 0) {
        0 -> 0
        1, 2 -> 1
        3 -> 2
        else -> 3
    }

    /**
     * Krátky text k postave, napr. pod obrázkom alebo v reporte; [counts] = s počtom sérií,
     * [weekly] = aj s počtom aktivít, ktorý určuje farbu partie na postave v reporte.
     */
    fun summary(counts: Boolean = true, weekly: Boolean = false): List<String> {
        if (isEmpty) return listOf("Zatiaľ bez zapísanej silovej série.")
        val out = mutableListOf<String>()
        if (sets.isNotEmpty()) {
            out += "Precvičené: " + BODY_MUSCLES.filter { it in sets }.joinToString(", ") { m ->
                val n = sets.getValue(m)
                when {
                    weekly -> "${m.label} ${hits[m] ?: 0}× (${setsWord(n)})"
                    counts -> "${m.label} (${setsWord(n)})"
                    else -> m.label
                }
            }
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
    /** Zásahy partií: aktivita v tréningu sa počíta raz, nech má koľkokoľvek sérií. */
    val hits = mutableMapOf<Muscle, Int>()
    private val seen = mutableSetOf<String>()

    fun add(a: Activity, count: Int, workout: String) {
        if (a.kind != Kind.STRENGTH || count <= 0) return
        if (Muscle.FULL_BODY in a.muscles && a.name !in fullBody) fullBody += a.name
        val first = seen.add("$workout/${a.id}")
        for (m in Muscle.expand(a.muscles)) {
            if (m == Muscle.FULL_BODY) continue
            sets[m] = (sets[m] ?: 0) + count
            if (first) hits[m] = (hits[m] ?: 0) + 1
        }
    }

    fun build() = MuscleCoverage(
        sets.toMap(),
        fullBody.toList(),
        hits.toMap(),
    )
}

/** Silové aktivity šablóny tréningu (čo tréning plánuje precvičiť); počíta sa 1 za aktivitu. */
fun Journal.trainingCoverage(trainingId: String?): MuscleCoverage = activityCoverage(
    trainingItems(trainingId).mapNotNull { activities[it.activityId] }.distinctBy { it.id },
)

/** To isté pre ľubovoľný zoznam aktivít, napr. neuložený editor tréningu. */
fun activityCoverage(list: List<Activity>): MuscleCoverage {
    val b = CoverageBuilder()
    list.distinctBy { it.id }.forEach { b.add(it, 1, "") }
    return b.build()
}

/** Čo sa v tréningoch naozaj precvičilo: zapísané silové série (s opakovaniami alebo sekundami). */
fun Journal.sessionsCoverage(list: List<Session>): MuscleCoverage {
    val b = CoverageBuilder()
    for (s in list) {
        sessionEntries(s.id).filter { it.reps != null }.groupBy { it.activityId }.forEach { (aid, sets) ->
            activities[aid]?.let { b.add(it, sets.size, s.id) }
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
    return listOf("## Partie svalov") + c.summary(weekly = true).map { "- $it" } +
        "- Farba = počet aktivít na partiu za týždeň (série sa nerátajú): zelená 1–2 ideál · zelená s červenými bodkami 3 trochu veľa · červená 4 a viac priveľa"
}

/** Report v appke: [buildReport] (zhodný so serverom) a za ním [muscleReportSection]. */
fun Journal.buildAppReport(ws: LocalDate, today: LocalDate): String {
    val base = buildReport(ws, today)
    val muscles = muscleReportSection(ws)
    if (muscles.isEmpty()) return base
    return base.trimEnd() + "\n\n" + muscles.joinToString("\n") + "\n"
}
