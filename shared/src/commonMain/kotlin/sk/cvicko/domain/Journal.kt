package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import sk.cvicko.data.Activity
import sk.cvicko.data.BodyMeasurement
import sk.cvicko.data.DayPlan
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.PlanDay
import sk.cvicko.data.Session
import sk.cvicko.data.Training
import sk.cvicko.data.TrainingItem

/** Položka tréningu tak, ako sa zobrazuje a hodnotí (aj aktivity pridané mimo šablóny). */
data class SessionItem(val activity: Activity, val target: String, val note: String)

data class SessionItemStatus(val item: SessionItem, val status: Status, val detail: String)

data class SessionStatus(val status: Status, val items: List<SessionItemStatus>)

data class PlannedTraining(val training: Training, val note: String)

/** Dnes odcvičený tréning mimo plánu namiesto plánovaného. */
data class OffPlanDay(
    /** Dokončené dnešné tréningy (žiadny z nich nie je plánovaný). */
    val done: List<Session>,
    /** Plánovaný tréning, ktorý teraz chýba. */
    val missing: Training,
    /** Voľné dni plánu v nasledujúcom týždni, kam sa dá chýbajúci tréning presunúť. */
    val freeDays: List<LocalDate>,
)

data class CalendarSession(
    val session: Session,
    val icon: String,
    val finished: Boolean,
    val status: SessionStatus,
)

data class CalendarDay(
    val date: LocalDate,
    val planned: PlannedTraining?,
    /** Deň má vlastný tréning (alebo voľno) odlišný od aktuálneho týždenného plánu. */
    val changed: Boolean,
    val sessions: List<CalendarSession>,
    /** Plánovaný deň v minulosti bez tréningu, najskôr od dátumu prvého spustenia. */
    val missed: Boolean,
)

/** Bod grafu progresu jednej aktivity (jeden tréning). */
data class HistoryPoint(
    val session: Session,
    val date: LocalDate,
    /** Sila: najlepšia séria podľa skóre. */
    val best: Entry? = null,
    /** Sila: odhad 1RM (Epley), bez váhy opakovania alebo sekundy. */
    val score: Double = 0.0,
    val durationMin: Double = 0.0,
    val distanceKm: Double = 0.0,
)

/**
 * Snímka všetkých dát (bez tombstones) s výpočtami semaforu, kalendára a histórie.
 * Dát je v osobnom denníku málo, takže všetko sa počíta v pamäti.
 */
class Journal(
    activities: List<Activity>,
    trainings: List<Training>,
    items: List<TrainingItem>,
    plan: List<PlanDay>,
    sessions: List<Session>,
    entries: List<Entry>,
    val body: List<BodyMeasurement> = emptyList(),
    /** Dátum prvého spustenia; null = dnes. */
    val startDate: LocalDate? = null,
    val tz: TimeZone = TimeZone.currentSystemDefault(),
    /** Tréningy nastavené na konkrétne dni kalendára; prebíjajú týždenný plán. */
    dayPlans: List<DayPlan> = emptyList(),
) {
    val activities: Map<String, Activity> = activities.filterNot { it.deleted }.associateBy { it.id }
    val trainings: Map<String, Training> = trainings.filterNot { it.deleted }.associateBy { it.id }
    val plan: Map<Int, PlanDay> = plan.filterNot { it.deleted }.associateBy { it.day }
    val dayPlans: Map<LocalDate, DayPlan> = dayPlans.filterNot { it.deleted }
        .mapNotNull { d -> runCatching { LocalDate.parse(d.date) }.getOrNull()?.let { it to d } }
        .toMap()
    val sessions: List<Session> = sessions.filterNot { it.deleted }.sortedBy { it.startedAt }
    private val itemsByTraining: Map<String, List<TrainingItem>> =
        items.filterNot { it.deleted }.groupBy { it.trainingId }.mapValues { (_, v) -> v.sortedBy { it.position } }
    val entries: List<Entry> = entries.filterNot { it.deleted }.sortedWith(compareBy({ it.createdAt }, { it.id }))
    private val entriesBySession: Map<String, List<Entry>> = this.entries.groupBy { it.sessionId }
    private val sessionById = this.sessions.associateBy { it.id }

    fun trainingItems(trainingId: String?): List<TrainingItem> = trainingId?.let { itemsByTraining[it] }.orEmpty()

    fun sessionEntries(sessionId: String): List<Entry> = entriesBySession[sessionId].orEmpty()

    fun activeSession(): Session? = sessions.lastOrNull { it.finishedAt == null }

    fun sessionDate(s: Session): LocalDate = s.startedAt.toLocalDate(tz)

    /** Aktivity tréningu v poradí šablóny, za nimi aktivity pridané mimo nej. */
    fun sessionItems(session: Session): List<SessionItem> {
        val out = mutableListOf<SessionItem>()
        val known = mutableSetOf<String>()
        for (it in trainingItems(session.trainingId)) {
            val a = activities[it.activityId] ?: continue
            if (known.add(a.id)) out += SessionItem(a, it.target.ifEmpty { a.defaultTarget }, it.note)
        }
        for (e in sessionEntries(session.id)) {
            val a = activities[e.activityId] ?: continue
            if (known.add(a.id)) out += SessionItem(a, a.defaultTarget, "")
        }
        return out
    }

    /** Posledný iný tréning pred týmto, v ktorom bola aktivita zapísaná, a jeho záznamy. */
    fun previous(activityId: String, before: Session): Pair<Session, List<Entry>>? {
        val s = sessions.lastOrNull { s ->
            s.id != before.id && s.startedAt <= before.startedAt &&
                sessionEntries(s.id).any { it.activityId == activityId }
        } ?: return null
        return s to sessionEntries(s.id).filter { it.activityId == activityId }
    }

    /**
     * Posledný iný tréning tej istej šablóny (napr. minulá Sila A), v ktorom bola aktivita zapísaná.
     * Voľný tréning alebo aktivita, ktorá v tej šablóne ešte nebola, použije [previous].
     */
    fun previousSameTraining(activityId: String, before: Session): Pair<Session, List<Entry>>? {
        val tid = before.trainingId ?: return previous(activityId, before)
        val s = sessions.lastOrNull { s ->
            s.id != before.id && s.trainingId == tid && s.startedAt <= before.startedAt &&
                sessionEntries(s.id).any { it.activityId == activityId }
        } ?: return previous(activityId, before)
        return s to sessionEntries(s.id).filter { it.activityId == activityId }
    }

    fun sessionStatus(session: Session): SessionStatus {
        val entries = sessionEntries(session.id)
        val out = sessionItems(session).map { item ->
            val a = item.activity
            val own = entries.filter { it.activityId == a.id }
            val prevW = if (a.kind == Kind.STRENGTH) {
                previous(a.id, session)?.second?.mapNotNull { it.weight }?.maxOrNull()
            } else {
                null
            }
            val st = itemStatus(a, item.target, own, prevW)
            SessionItemStatus(item, st.status, st.detail)
        }
        return SessionStatus(combine(out.map { it.status }), out)
    }

    /** Tréning na deň: vlastný tréning dňa z kalendára, inak týždenný plán. */
    fun planned(date: LocalDate): PlannedTraining? {
        dayPlans[date]?.let { d ->
            val t = d.trainingId?.let { trainings[it] } ?: return null
            return PlannedTraining(t, d.note)
        }
        return weeklyPlanned(date)
    }

    /** Tréning na deň len podľa týždenného plánu (bez zmien v kalendári). */
    fun weeklyPlanned(date: LocalDate): PlannedTraining? {
        val p = plan[date.weekdayIndex] ?: return null
        val t = p.trainingId?.let { trainings[it] } ?: return null
        return PlannedTraining(t, p.note)
    }

    /** Poznámka k dňu: z kalendára, ak má deň vlastný tréning, inak z týždenného plánu. */
    fun planNote(date: LocalDate): String = dayPlans[date]?.note ?: plan[date.weekdayIndex]?.note.orEmpty()

    /** Líši sa deň v kalendári od aktuálneho týždenného plánu? */
    fun isChanged(date: LocalDate): Boolean =
        dayPlans.containsKey(date) && planned(date)?.training?.id != weeklyPlanned(date)?.training?.id

    /** Je tréning (null = voľný tréning) iný, než aký je v pláne na daný deň? */
    fun isOffPlan(training: Training?, date: LocalDate): Boolean = planned(date)?.training?.id != training?.id

    /**
     * Dnes sa dokončil tréning mimo plánu a plánovaný sa nerobil: obrazovka Dnes namiesto plánu
     * ukáže, čo chýba. Kým tréning mimo plánu beží, alebo sa plánovaný odcvičil, vráti null.
     */
    fun offPlan(today: LocalDate): OffPlanDay? {
        val p = planned(today) ?: return null
        val todays = sessions.filter { sessionDate(it) == today }
        if (todays.any { it.trainingId == p.training.id }) return null
        val done = todays.filter { it.finishedAt != null }
        if (done.isEmpty()) return null
        val free = (1..7).map { today.plusDays(it) }.filter { planned(it) == null }
        return OffPlanDay(done, p.training, free)
    }

    fun calendar(start: LocalDate, end: LocalDate, today: LocalDate): List<CalendarDay> {
        val first = startDate ?: today
        val byDay = sessions.groupBy { sessionDate(it) }
        val days = mutableListOf<CalendarDay>()
        var d = start
        while (d <= end) {
            val planned = planned(d)
            val done = byDay[d].orEmpty().map { s ->
                CalendarSession(
                    session = s,
                    icon = s.trainingId?.let { trainings[it]?.icon }?.ifEmpty { null } ?: "🏋️",
                    finished = s.finishedAt != null,
                    status = sessionStatus(s),
                )
            }
            days += CalendarDay(d, planned, isChanged(d), done, planned != null && done.isEmpty() && d < today && d >= first)
            d = d.plusDays(1)
        }
        return days
    }

    /** Body grafu aktivity: sila = najlepšia séria (Epley), kardio = čas a vzdialenosť. */
    fun history(activityId: String): List<HistoryPoint> {
        val a = activities[activityId] ?: return emptyList()
        return sessions.mapNotNull { s ->
            val own = sessionEntries(s.id).filter { it.activityId == activityId }
            if (own.isEmpty()) return@mapNotNull null
            if (a.kind == Kind.STRENGTH) {
                val sets = own.filter { it.reps != null }
                if (sets.isEmpty()) return@mapNotNull null
                val best = sets.maxBy { setScore(it.weight, it.reps, a.repUnit) }
                HistoryPoint(s, sessionDate(s), best = best, score = setScore(best.weight, best.reps, a.repUnit))
            } else {
                HistoryPoint(
                    s, sessionDate(s),
                    durationMin = own.sumOf { it.durationMin ?: 0.0 },
                    distanceKm = own.sumOf { it.distanceKm ?: 0.0 },
                )
            }
        }
    }
}
