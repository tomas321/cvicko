package sk.cvicko.domain

import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.RepUnit
import kotlin.math.min
import kotlin.math.round

/** Návrh ďalšieho kroku: text a predvyplnené hodnoty polí. */
data class Suggestion(val text: String, val weight: Double?, val reps: Double?)

/**
 * Dvojitá progresia podľa minulého tréningu s danou aktivitou.
 *
 * - Všetky série s najvyššou váhou na hornom počte opakovaní a dosť sérií → váha + prírastok, spodný počet opakovaní.
 * - Inak tá istá váha a +1 opakovanie (najviac horná hranica).
 * - Bez váhy +1 opakovanie, pri sekundách +5 s.
 */
fun suggest(activity: Activity, previousEntries: List<Entry>, target: String?): Suggestion? {
    val goal = parseStrengthGoal(target)
    val sets = previousEntries.filter { it.reps != null }
    if (sets.isEmpty()) return goal?.let { Suggestion("", null, it.min.toDouble()) }
    val topW = sets.maxOf { it.weight ?: 0.0 }
    val top = sets.filter { (it.weight ?: 0.0) == topW }
    val bestReps = top.maxOf { it.reps!! }
    if (activity.repUnit == RepUnit.REPS && topW > 0) {
        if (goal != null && activity.increment > 0 && top.size >= goal.sets && top.all { it.reps!! >= goal.max }) {
            val w = round((topW + activity.increment) * 100) / 100
            val range = if (goal.min == goal.max) "${goal.min}" else "${goal.min}–${goal.max}"
            return Suggestion("Návrh: pridaj váhu → ${fmtNum(w)} kg × $range", w, goal.min.toDouble())
        }
        val r = if (goal != null) min(bestReps + 1, goal.max.toDouble()) else bestReps + 1
        return Suggestion("Návrh: ${fmtNum(topW)} kg, skús ${fmtNum(r, 0)} opak. v každej sérii", topW, r)
    }
    val seconds = activity.repUnit == RepUnit.SECONDS
    val r = bestReps + if (seconds) 5 else 1
    val withWeight = if (topW > 0) " s ${fmtNum(topW)} kg" else ""
    return Suggestion(
        "Návrh: ${fmtNum(r, 0)} ${if (seconds) "s" else "opak."}$withWeight",
        topW.takeIf { it > 0 },
        r,
    )
}

/**
 * Najlepšia séria minulého tréningu na predvyplnenie polí: najvyššia váha,
 * pri rovnakej váhe najviac opakovaní (sekúnd). Napr. 10 kg × 8, 7 kg × 12, 12 kg × 8 → 12 kg × 8.
 */
fun bestSet(entries: List<Entry>): Entry? =
    entries.filter { it.reps != null }.maxWithOrNull(compareBy({ it.weight ?: 0.0 }, { it.reps!! }))

/** Text série pre zoznam zapísaných sérií a „minule“. */
fun setText(e: Entry, activity: Activity): String =
    if (activity.repUnit == RepUnit.SECONDS) {
        (if (e.weight != null && e.weight > 0) "${fmtNum(e.weight)} kg · " else "") + "${fmtNum(e.reps, 0)} s"
    } else if (e.weight != null && e.weight > 0) {
        "${fmtNum(e.weight)} kg × ${fmtNum(e.reps, 0)}"
    } else {
        "${fmtNum(e.reps, 0)} opak."
    }

/** Text kardio / zábava záznamu. */
fun cardioText(e: Entry): String {
    val p = mutableListOf("${fmtNum(e.durationMin, 0)} min")
    if (e.distanceKm != null && e.distanceKm > 0) p += "${fmtNum(e.distanceKm, 2)} km"
    if (e.rpe != null && e.rpe > 0) p += "náročnosť ${fmtNum(e.rpe, 0)}"
    return p.joinToString(" · ")
}
