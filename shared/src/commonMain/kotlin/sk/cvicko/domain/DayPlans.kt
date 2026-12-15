package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import sk.cvicko.data.DayPlan
import sk.cvicko.data.PlanDay

/**
 * Pred zmenou týždenného plánu pre dni [weekdays] (0 = pondelok … 6 = nedeľa) zafixuje minulé dni
 * od [start] do včera, ktoré ešte nemajú vlastný tréning v kalendári: dostanú tréning (alebo voľno)
 * podľa doterajšieho plánu. Kalendár tak ostane taký, aký bol, a zmena platí až od dneška.
 * Zmazané (tombstone) záznamy sa znovu použijú, aby ostalo jedno `id` na dátum.
 */
fun freezePastDays(
    plan: List<PlanDay>,
    existing: List<DayPlan>,
    weekdays: Set<Int>,
    start: LocalDate,
    today: LocalDate,
    now: Long,
): List<DayPlan> {
    if (weekdays.isEmpty()) return emptyList()
    val byDay = plan.filterNot { it.deleted }.associateBy { it.day }
    val byDate = existing.associateBy { it.date }
    val out = mutableListOf<DayPlan>()
    var d = start
    while (d < today) {
        if (d.weekdayIndex in weekdays) {
            val key = d.toString()
            val old = byDate[key]
            if (old == null || old.deleted) {
                val p = byDay[d.weekdayIndex]
                val trainingId = p?.trainingId
                val note = p?.note.orEmpty()
                out += old?.copy(trainingId = trainingId, note = note, deleted = false, updatedAt = now)
                    ?: DayPlan(date = key, trainingId = trainingId, note = note, updatedAt = now)
            }
        }
        d = d.plusDays(1)
    }
    return out
}
