package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

const val LOOKBACK_WEEKS = 8
const val STAGNATION_WEEKS = 3
private const val EPS = 1e-9

/** Porovnávacie skóre série: odhad 1RM (Epley) pri váhe, inak opakovania/sekundy. */
fun setScore(weight: Double?, reps: Double?, unit: RepUnit): Double {
    val r = reps ?: 0.0
    return if (unit == RepUnit.REPS && weight != null && weight > 0) weight * (1 + r / 30) else r
}

fun fmtSet(weight: Double?, reps: Double?, unit: RepUnit): String {
    if (unit == RepUnit.SECONDS) {
        val base = "${fmtNum(reps, 0)} s"
        return if (weight != null && weight != 0.0) "${fmtNum(weight)} kg · $base" else base
    }
    if (weight != null && weight > 0) return "${fmtNum(weight)} kg × ${fmtNum(reps, 0)}"
    return "${fmtNum(reps, 0)} opak."
}

private fun roundTo(x: Double, digits: Int): Double {
    val f = 10.0.pow(digits)
    return round(x * f) / f
}

private fun delta(cur: Double?, prev: Double?, unit: String, digits: Int = 1): String {
    if (cur == null || prev == null) return ""
    val d = roundTo(cur - prev, digits)
    if (d == 0.0) return " (=)"
    val sign = if (d > 0) "+" else "−"
    return " ($sign${fmtNum(abs(d), digits)}$unit)"
}

private fun weeksWord(n: Int) = if (n == 1) "týždeň" else if (n < 5) "týždne" else "týždňov"

/** Týždenný report v Markdowne, logika 1:1 so `server/app/report.py`. */
fun Journal.buildReport(ws: LocalDate, today: LocalDate): String {
    val we = ws.plusDays(7)
    val lookback = ws.plusDays(-7 * LOOKBACK_WEEKS)

    val sessionsInRange = sessions.filter { sessionDate(it) >= lookback && sessionDate(it) < we }
    val sessionWeek = sessionsInRange.associate { it.id to sessionDate(it).weekStart() }
    // záznamy v poradí tréningov a zápisu
    val rangeEntries = sessionsInRange.flatMap { sessionEntries(it.id) }
        .filter { activities.containsKey(it.activityId) }
    val weekSessions = sessions.filter { sessionDate(it) >= ws && sessionDate(it) < we }
    val cal = calendar(ws, we.plusDays(-1), today)
    // plán týždňa vrátane zmien jednotlivých dní v kalendári
    val plannedDays = cal.count { it.planned != null }

    val (isoYear, isoWeek) = ws.isoWeek()
    val out = mutableListOf(
        "# Týždeň ${fmtDate(ws)} – ${fmtDate(we.plusDays(-1))} ($isoYear-W${isoWeek.toString().padStart(2, '0')})",
        "",
    )

    val counts = mutableMapOf(Status.GREEN to 0, Status.ORANGE to 0, Status.RED to 0)
    val done = mutableListOf<String>()
    for (day in cal) {
        for (s in day.sessions) {
            if (!s.finished) continue
            counts[s.status.status] = counts.getValue(s.status.status) + 1
            done += "${DAY_SHORT[day.date.weekdayIndex]} ${s.icon} ${s.session.trainingName} ${s.status.status.dot}"
        }
    }
    out += "**Tréningy:** ${weekSessions.size} z $plannedDays plánovaných" +
        if (done.isNotEmpty()) " — ${done.joinToString(" · ")}" else ""
    out += ""
    val missed = cal.count { it.missed }
    out += "**Dodržanie:** 🟢 ${counts[Status.GREEN]} · 🟠 ${counts[Status.ORANGE]} · 🔴 ${counts[Status.RED]}" +
        if (missed > 0) " · vynechané dni: $missed" else ""
    out += ""
    bodyLine(ws, we)?.let { out += listOf(it, "") }

    val strength = strengthSection(rangeEntries, sessionWeek, ws)
    val cardio = cardioSection(rangeEntries, sessionWeek, ws)

    val sections = listOf(
        "Progres" to strength.progress,
        "Stagnácia ($STAGNATION_WEEKS+ týždne bez zlepšenia)" to strength.stagnation,
        "Bez zmeny" to strength.same,
        "Pokles" to strength.drop,
        "Prvý záznam" to strength.new,
        "Kardio a ostatné" to cardio.lines,
    )
    for ((title, lines) in sections) {
        if (lines.isNotEmpty()) out += listOf("## $title") + lines.sorted() + ""
    }

    val doneActs = strength.done + cardio.done
    val plannedActs = cal.mapNotNull { it.planned?.training?.id }
        .distinct()
        .flatMap { trainingItems(it) }
        .mapNotNull { activities[it.activityId] }
        .filter { it.kind != Kind.FUN && !it.archived }
        .distinctBy { it.id }
    val missing = plannedActs.filter { it.id !in doneActs }.map { it.name }
    if (missing.isNotEmpty()) out += listOf("## Nevykonané z plánu") + missing.sorted().map { "- $it" } + ""

    if (rangeEntries.isEmpty() || weekSessions.isEmpty()) out += listOf("_Tento týždeň bez záznamov._", "")
    return out.joinToString("\n").trimEnd() + "\n"
}

private fun Journal.bodyLine(ws: LocalDate, we: LocalDate): String? {
    val sorted = body.filterNot { it.deleted }.sortedWith(compareBy({ it.date }, { it.updatedAt }))
    val wsS = ws.toString()
    val weS = we.toString()
    val cur = sorted.lastOrNull { it.date >= wsS && it.date < weS }
    val prev = sorted.lastOrNull { it.date < wsS }
    if (cur == null && prev == null) return null
    if (cur == null) return "**Telo:** tento týždeň bez merania"
    val parts = mutableListOf<String>()
    cur.weight?.let { parts += "váha ${fmtNum(it)} kg" + delta(it, prev?.weight, " kg") }
    cur.waist?.let { parts += "pás ${fmtNum(it)} cm" + delta(it, prev?.waist, " cm") }
    return if (parts.isNotEmpty()) "**Telo:** " + parts.joinToString(" · ") else null
}

private class StrengthGroups {
    val progress = mutableListOf<String>()
    val stagnation = mutableListOf<String>()
    val same = mutableListOf<String>()
    val drop = mutableListOf<String>()
    val new = mutableListOf<String>()
    val done = mutableSetOf<String>()
}

private fun Journal.strengthSection(entries: List<Entry>, weekOf: Map<String, LocalDate>, ws: LocalDate): StrengthGroups {
    val g = StrengthGroups()
    val byAct = LinkedHashMap<String, MutableMap<LocalDate, MutableList<Entry>>>()
    for (e in entries) {
        val a = activities.getValue(e.activityId)
        if (a.kind != Kind.STRENGTH || e.reps == null) continue
        val wk = weekOf.getValue(e.sessionId)
        byAct.getOrPut(e.activityId) { mutableMapOf() }.getOrPut(wk) { mutableListOf() } += e
    }
    for ((aid, weeks) in byAct) {
        if (ws !in weeks) continue
        g.done += aid
        val a = activities.getValue(aid)
        val unit = a.repUnit
        val name = a.name
        // (týždeň, skóre, najlepšia séria)
        val series = weeks.keys.sorted().map { wk ->
            val best = weeks.getValue(wk).maxBy { setScore(it.weight, it.reps, unit) }
            Triple(wk, setScore(best.weight, best.reps, unit), best)
        }
        val (_, curScore, curBest) = series.last()
        val curTxt = fmtSet(curBest.weight, curBest.reps, unit)
        if (series.size == 1) {
            g.new += "- $name: $curTxt"
            continue
        }
        val prevBest = series[series.size - 2].third
        val prevTxt = fmtSet(prevBest.weight, prevBest.reps, unit)
        // týždeň posledného osobného maxima
        var lastPrIdx = 0
        var running = series[0].second
        for (i in 1 until series.size) {
            if (series[i].second > running + EPS) {
                running = series[i].second
                lastPrIdx = i
            }
        }
        val weeksWithoutPr = series.size - 1 - lastPrIdx
        val prevScore = series[series.size - 2].second
        when {
            weeksWithoutPr == 0 -> g.progress += "- $name: $curTxt (predtým $prevTxt) — osobné maximum"
            weeksWithoutPr >= STAGNATION_WEEKS - 1 && series.size >= STAGNATION_WEEKS -> {
                val pr = series[lastPrIdx].third
                g.stagnation += "- $name: $curTxt, maximum ${fmtSet(pr.weight, pr.reps, unit)}, " +
                    "$weeksWithoutPr ${weeksWord(weeksWithoutPr)} bez zlepšenia"
            }
            curScore > prevScore + EPS -> g.progress += "- $name: $curTxt (predtým $prevTxt)"
            abs(curScore - prevScore) < EPS -> g.same += "- $name: $curTxt"
            else -> g.drop += "- $name: $curTxt (predtým $prevTxt)"
        }
    }
    return g
}

private class CardioGroups {
    val lines = mutableListOf<String>()
    val done = mutableSetOf<String>()
}

private class CardioAgg {
    val sessions = mutableSetOf<String>()
    var dur = 0.0
    var dist = 0.0
    val rpe = mutableListOf<Double>()
}

private fun Journal.cardioSection(entries: List<Entry>, weekOf: Map<String, LocalDate>, ws: LocalDate): CardioGroups {
    val prevWs = ws.plusDays(-7)
    val agg = LinkedHashMap<String, MutableMap<LocalDate, CardioAgg>>()
    for (e in entries) {
        val a = activities.getValue(e.activityId)
        if (a.kind == Kind.STRENGTH) continue
        val wk = weekOf.getValue(e.sessionId)
        if (wk != ws && wk != prevWs) continue
        val slot = agg.getOrPut(e.activityId) { mutableMapOf() }.getOrPut(wk) { CardioAgg() }
        slot.sessions += e.sessionId
        slot.dur += e.durationMin ?: 0.0
        slot.dist += e.distanceKm ?: 0.0
        e.rpe?.let { slot.rpe += it }
    }
    val g = CardioGroups()
    for ((aid, weeks) in agg) {
        val cur = weeks[ws] ?: continue
        val prev = weeks[prevWs]
        g.done += aid
        val a = activities.getValue(aid)
        val parts = mutableListOf("${cur.sessions.size}×", "${fmtNum(cur.dur, 0)} min")
        if (prev != null) parts[parts.lastIndex] += delta(cur.dur, prev.dur, " min", 0)
        if (a.kind == Kind.CARDIO && cur.dist != 0.0) {
            var dist = "${fmtNum(cur.dist)} km"
            if (prev != null && prev.dist != 0.0) dist += delta(cur.dist, prev.dist, " km")
            parts += dist
        }
        if (a.kind == Kind.CARDIO && cur.rpe.isNotEmpty()) {
            parts += "náročnosť Ø ${fmtNum(cur.rpe.sum() / cur.rpe.size)}"
        }
        g.lines += "- ${a.name}: " + parts.joinToString(" · ")
    }
    return g
}
