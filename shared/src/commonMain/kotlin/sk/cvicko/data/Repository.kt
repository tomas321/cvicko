package sk.cvicko.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import sk.cvicko.domain.Journal
import sk.cvicko.domain.ReportSchedule
import sk.cvicko.domain.ScheduleDecision
import sk.cvicko.domain.WhatsNewDecision
import sk.cvicko.domain.parseChangelog
import sk.cvicko.domain.decideWhatsNew
import sk.cvicko.generated.CHANGELOG_MD
import sk.cvicko.domain.buildAppReport
import sk.cvicko.domain.freezePastDays
import sk.cvicko.domain.reportDecision
import sk.cvicko.domain.weekStart
import kotlin.time.Clock

/** Jediný vstup UI k dátam: pozorovanie snímky [Journal] a zápisové operácie. */
class Repository(private val db: AppDatabase, val tz: TimeZone = TimeZone.currentSystemDefault()) {
    private val dao = db.dao()

    fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(tz)
    fun today(): LocalDate = now().date

    val settings: Flow<Map<String, String>> = dao.settings().map { list -> list.associate { it.key to it.value } }

    val reports: Flow<List<Report>> = dao.reports()

    @Suppress("UNCHECKED_CAST")
    val journal: Flow<Journal> = combine(
        listOf(
            dao.activities(), dao.trainings(), dao.trainingItems(), dao.planDays(),
            dao.sessions(), dao.entries(), dao.body(), settings, dao.dayPlans(),
        ),
    ) { a ->
        Journal(
            activities = a[0] as List<Activity>,
            trainings = a[1] as List<Training>,
            items = a[2] as List<TrainingItem>,
            plan = a[3] as List<PlanDay>,
            sessions = a[4] as List<Session>,
            entries = a[5] as List<Entry>,
            body = a[6] as List<BodyMeasurement>,
            startDate = (a[7] as Map<String, String>)[SettingKeys.START_DATE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            tz = tz,
            dayPlans = a[8] as List<DayPlan>,
        )
    }

    /**
     * Pri prvom spustení vloží aktivity a zásady (bez tréningov a plánu), pri aktualizácii doplní nové cviky
     * z knižnice a partie svalov. Existujúce tréningy a plán sa nikdy nemažú.
     */
    suspend fun ensureSeeded() {
        if (dao.activityCount() == 0) {
            dao.seed(Seed.build().activities, Seed.principles, today().toString())
        } else if ((dao.setting(SettingKeys.LIBRARY_VERSION)?.toIntOrNull() ?: 0) < Seed.LIBRARY_VERSION) {
            dao.addLibrary()
        }
    }

    /**
     * Zistí, či ukázať „Čo je nové“ (volá sa pred [ensureSeeded], aby sa dala rozlíšiť čerstvá inštalácia).
     * Keď popup netreba, verziu rovno uloží; inak ju uloží [markWhatsNewSeen] po zavretí popupu.
     */
    suspend fun checkWhatsNew(currentVersion: String): WhatsNewDecision {
        val d = decideWhatsNew(
            changelog = parseChangelog(CHANGELOG_MD),
            current = currentVersion,
            lastSeen = dao.setting(SettingKeys.WHATS_NEW_SEEN),
            existingInstall = dao.activityCount() > 0,
        )
        if (d.releases.isEmpty()) d.remember?.let { setSetting(SettingKeys.WHATS_NEW_SEEN, it) }
        return d
    }

    suspend fun markWhatsNewSeen(version: String) = setSetting(SettingKeys.WHATS_NEW_SEEN, version)

    // ---------- tréning ----------

    suspend fun startSession(training: Training?, startedAt: Long = nowMs()): Session {
        dao.activeSession()?.let { return it }
        val s = Session(trainingId = training?.id, trainingName = training?.name ?: "Voľný tréning", startedAt = startedAt)
        dao.upsertSession(s)
        return s
    }

    suspend fun addEntry(entry: Entry) = dao.upsertEntry(entry.copy(updatedAt = nowMs()))

    suspend fun deleteEntry(id: String) = dao.deleteEntry(id, nowMs())

    suspend fun updateSession(session: Session) = dao.upsertSession(session.copy(updatedAt = nowMs()))

    suspend fun finishSession(session: Session, note: String) =
        dao.upsertSession(session.copy(finishedAt = nowMs(), note = note, updatedAt = nowMs()))

    suspend fun cancelSession(id: String) = dao.cancelSession(id, nowMs())

    /** Uloží úpravu odcvičeného (alebo dodatočne zapísaného) tréningu z kalendára. */
    suspend fun saveSessionEdit(session: Session, entries: List<Entry>, deletedIds: List<String>) {
        val now = nowMs()
        dao.saveSessionEdit(
            session.copy(updatedAt = now),
            entries.map { it.copy(sessionId = session.id, updatedAt = now) },
            deletedIds,
            now,
        )
    }

    // ---------- plán a zásady ----------

    /** Zmena týždenného plánu platí od dneška; minulé dni v kalendári ostanú, aké boli. */
    suspend fun savePlanDay(day: PlanDay) {
        val now = nowMs()
        val current = dao.allPlanDays()
        val old = current.firstOrNull { it.day == day.day }
        val changed = old?.trainingId != day.trainingId
        dao.savePlanDays(listOf(day.copy(updatedAt = now)), if (changed) frozenPast(current, setOf(day.day), now) else emptyList())
    }

    /** Tréning na konkrétny deň kalendára (null = voľno), bez ohľadu na týždenný plán. */
    suspend fun setDayTraining(date: LocalDate, trainingId: String?) {
        val now = nowMs()
        val old = dao.dayPlanFor(date.toString())
        dao.upsertDayPlan(
            old?.copy(trainingId = trainingId, note = "", deleted = false, updatedAt = now)
                ?: DayPlan(date = date.toString(), trainingId = trainingId, updatedAt = now),
        )
    }

    /** Deň sa znova riadi týždenným plánom. */
    suspend fun resetDayTraining(date: LocalDate) {
        val old = dao.dayPlanFor(date.toString()) ?: return
        dao.upsertDayPlan(old.copy(deleted = true, updatedAt = nowMs()))
    }

    private suspend fun frozenPast(plan: List<PlanDay>, weekdays: Set<Int>, now: Long): List<DayPlan> {
        val start = dao.setting(SettingKeys.START_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return emptyList()
        return freezePastDays(plan, dao.allDayPlans(), weekdays, start, today(), now)
    }

    suspend fun setSetting(key: String, value: String) = dao.upsertSetting(Setting(key, value))

    // ---------- tréningy a aktivity ----------

    suspend fun saveTraining(training: Training, items: List<TrainingItem>) {
        val now = nowMs()
        dao.saveTraining(
            training.copy(updatedAt = now),
            items.mapIndexed { i, it -> it.copy(id = newId(), trainingId = training.id, position = i, updatedAt = now) },
            now,
        )
    }

    /** Použitý tréning sa len archivuje, nepoužitý dostane tombstone. Vráti true, ak sa archivoval. */
    suspend fun deleteTraining(training: Training): Boolean {
        val now = nowMs()
        val used = dao.sessionCountForTraining(training.id) > 0
        val plan = dao.allPlanDays()
        val weekdays = plan.filter { it.trainingId == training.id }.map { it.day }.toSet()
        dao.savePlanDays(emptyList(), frozenPast(plan, weekdays, now))
        dao.clearPlanFor(training.id, now)
        dao.upsertTraining(if (used) training.copy(archived = true, updatedAt = now) else training.copy(deleted = true, updatedAt = now))
        if (!used) dao.deleteItemsOf(training.id, now)
        return used
    }

    suspend fun saveActivity(activity: Activity) = dao.upsertActivity(activity.copy(updatedAt = nowMs()))

    suspend fun deleteActivity(activity: Activity): Boolean {
        val used = dao.entryCountForActivity(activity.id) > 0 || dao.itemCountForActivity(activity.id) > 0
        val now = nowMs()
        dao.upsertActivity(if (used) activity.copy(archived = true, updatedAt = now) else activity.copy(deleted = true, updatedAt = now))
        return used
    }

    // ---------- telo ----------

    suspend fun saveBody(b: BodyMeasurement) = dao.upsertBody(b.copy(updatedAt = nowMs()))

    suspend fun deleteBody(id: String) = dao.deleteBody(id, nowMs())

    // ---------- reporty ----------

    suspend fun generateReport(journal: Journal, anyDayOfWeek: LocalDate, auto: Boolean = false): Report {
        val ws = anyDayOfWeek.weekStart()
        val md = journal.buildAppReport(ws, today())
        val existing = dao.reportFor(ws.toString())
        val r = existing?.copy(markdown = md, createdAt = nowMs(), deleted = false, updatedAt = nowMs())
            ?: Report(weekStart = ws.toString(), markdown = md, auto = auto)
        dao.upsertReport(r)
        return r
    }

    suspend fun deleteReport(id: String) = dao.deleteReport(id, nowMs())

    suspend fun reportSchedule(): ReportSchedule = ReportSchedule(
        enabled = dao.setting(SettingKeys.REPORT_AUTO)?.let { it == "1" } ?: true,
        weekday = dao.setting(SettingKeys.REPORT_WEEKDAY)?.toIntOrNull() ?: 0,
        hour = dao.setting(SettingKeys.REPORT_HOUR)?.toIntOrNull() ?: 7,
    )

    /**
     * Automatický týždenný report. Volá ho plánovač (WorkManager / iOS pri spustení).
     * Vráti nový report, ak sa vytvoril – vtedy treba poslať notifikáciu „Report je pripravený“.
     */
    suspend fun runScheduledReport(journal: Journal): Report? {
        val last = dao.setting(SettingKeys.LAST_AUTO_REPORT)
        return when (val d = reportDecision(now(), reportSchedule(), last)) {
            ScheduleDecision.Nothing -> null
            is ScheduleDecision.MarkOnly -> {
                setSetting(SettingKeys.LAST_AUTO_REPORT, d.weekStart.toString())
                null
            }
            is ScheduleDecision.Generate -> {
                val r = generateReport(journal, d.weekStart, auto = true)
                setSetting(SettingKeys.LAST_AUTO_REPORT, d.weekStart.toString())
                r
            }
        }
    }
}
