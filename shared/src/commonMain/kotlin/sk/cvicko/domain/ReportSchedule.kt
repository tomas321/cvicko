package sk.cvicko.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/** Nastavenie automatického reportu: predvolene pondelok 7:00. */
data class ReportSchedule(val enabled: Boolean = true, val weekday: Int = 0, val hour: Int = 7)

sealed interface ScheduleDecision {
    data object Nothing : ScheduleDecision
    /** Prvé spustenie: len zapamätať týždeň, report sa nevytvára. */
    data class MarkOnly(val weekStart: LocalDate) : ScheduleDecision
    data class Generate(val weekStart: LocalDate) : ScheduleDecision
}

private fun scheduledAt(now: LocalDateTime, cfg: ReportSchedule): LocalDateTime =
    now.date.weekStart().plusDays(cfg.weekday).atTime(LocalTime(cfg.hour.coerceIn(0, 23), 0))

/**
 * Čo má plánovač spraviť teraz. Report pokrýva týždeň, ktorý sa v čase spustenia končí
 * (pondelok ráno → minulý týždeň, nedeľa večer → aktuálny).
 */
fun reportDecision(now: LocalDateTime, cfg: ReportSchedule, lastAutoWeek: String?): ScheduleDecision {
    if (!cfg.enabled) return ScheduleDecision.Nothing
    val scheduled = scheduledAt(now, cfg)
    if (now < scheduled) return ScheduleDecision.Nothing
    val tz = TimeZone.UTC // len aritmetika nad lokálnym časom
    val target = scheduled.toInstant(tz).minus(12, DateTimeUnit.HOUR).toLocalDateTime(tz).date.weekStart()
    return when (lastAutoWeek) {
        target.toString() -> ScheduleDecision.Nothing
        null, "" -> ScheduleDecision.MarkOnly(target)
        else -> ScheduleDecision.Generate(target)
    }
}

/** Najbližší čas automatického reportu po `now` (na naplánovanie notifikácie). */
fun nextReportAt(now: LocalDateTime, cfg: ReportSchedule): LocalDateTime {
    val thisWeek = scheduledAt(now, cfg)
    return if (now < thisWeek) thisWeek else thisWeek.date.plusDays(7).atTime(thisWeek.time)
}
