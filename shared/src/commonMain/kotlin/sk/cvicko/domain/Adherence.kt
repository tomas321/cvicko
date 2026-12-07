package sk.cvicko.domain

import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import kotlin.math.ceil

/** Semafor dodržania: zelená = splnené, oranžová = čiastočne, červená = nesplnené. */
enum class Status(val score: Int, val dot: String) {
    GREEN(2, "🟢"), ORANGE(1, "🟠"), RED(0, "🔴")
}

data class ItemStatus(val status: Status, val detail: String)

private const val EPS = 1e-9

private fun ratioStatus(value: Double, goal: Double): Status = when {
    value >= goal - EPS -> Status.GREEN
    value >= 0.6 * goal -> Status.ORANGE
    else -> Status.RED
}

private fun statusSetText(e: Entry, unit: RepUnit): String = when {
    unit == RepUnit.SECONDS -> "${fmtNum(e.reps, 0)} s"
    e.weight != null && e.weight != 0.0 -> "${fmtNum(e.weight)} kg × ${fmtNum(e.reps, 0)}"
    else -> fmtNum(e.reps, 0)
}

/**
 * Stav jednej aktivity v tréningu.
 *
 * Sila (cieľ S×A–B): zelená pri ≥ S sériách s ≥ A opakovaniami a váhe nie nižšej ako minule,
 * oranžová pri ≥ polovici sérií alebo nižšej váhe, inak červená.
 * Kardio: zelená pri spodnej hranici cieľa, oranžová od 60 %. Zábava: zelená, keď je zapísaná.
 */
fun itemStatus(activity: Activity, target: String, entries: List<Entry>, prevTopWeight: Double?): ItemStatus {
    if (entries.isEmpty()) return ItemStatus(Status.RED, "nevykonané")

    when (activity.kind) {
        Kind.FUN -> return ItemStatus(Status.GREEN, "${fmtNum(entries.sumOf { it.durationMin ?: 0.0 }, 0)} min")
        Kind.CARDIO -> {
            val dur = entries.sumOf { it.durationMin ?: 0.0 }
            val dist = entries.sumOf { it.distanceKm ?: 0.0 }
            val detail = "${fmtNum(dur, 0)} min" + if (dist != 0.0) " · ${fmtNum(dist, 2)} km" else ""
            val goal = parseCardioGoal(target)
            val status = when {
                goal is CardioGoal.Km && dist != 0.0 -> ratioStatus(dist, goal.km)
                goal is CardioGoal.Minutes -> ratioStatus(dur, goal.minutes)
                else -> Status.GREEN
            }
            val suffix = if (target.isNotEmpty() && status != Status.GREEN) " (cieľ $target)" else ""
            return ItemStatus(status, detail + suffix)
        }
        Kind.STRENGTH -> Unit
    }

    val sets = entries.filter { it.reps != null }
    val detail = sets.joinToString(", ") { statusSetText(it, activity.repUnit) }
    val goal = parseStrengthGoal(target)
    val topW = if (sets.isEmpty()) 0.0 else sets.maxOf { it.weight ?: 0.0 }
    val weightDrop = prevTopWeight != null && prevTopWeight != 0.0 && topW != 0.0 && topW < prevTopWeight - EPS
    val notes = mutableListOf<String>()
    var status = if (goal != null) {
        val ok = sets.count { it.reps!! >= goal.min }
        notes += "$ok/${goal.sets} sérií v cieli"
        when {
            ok >= goal.sets -> Status.GREEN
            sets.size >= ceil(goal.sets / 2.0).toInt() -> Status.ORANGE
            else -> Status.RED
        }
    } else {
        Status.GREEN
    }
    if (weightDrop) {
        notes += "váha nižšia ako minule (${fmtNum(prevTopWeight)} kg)"
        if (status == Status.GREEN) status = Status.ORANGE
    }
    return ItemStatus(status, (notes + detail).joinToString(" · "))
}

/** Tréning ako celok: priemer aktivít (🟢 = 2, 🟠 = 1, 🔴 = 0). */
fun combine(statuses: List<Status>): Status {
    if (statuses.isEmpty()) return Status.RED
    val avg = statuses.sumOf { it.score }.toDouble() / statuses.size
    return when {
        avg >= 1.67 -> Status.GREEN
        avg >= 0.84 -> Status.ORANGE
        else -> Status.RED
    }
}
