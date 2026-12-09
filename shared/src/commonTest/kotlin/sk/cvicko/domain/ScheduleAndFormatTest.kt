package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class ScheduleAndFormatTest {
    private val cfg = ReportSchedule()

    @Test
    fun scheduler() {
        // prvé spustenie len nastaví značku
        assertEquals(
            ScheduleDecision.MarkOnly(LocalDate(2026, 11, 30)),
            reportDecision(LocalDateTime(2026, 12, 7, 8, 0), cfg, null),
        )
        val last = "2026-11-30"
        assertEquals(ScheduleDecision.Nothing, reportDecision(LocalDateTime(2026, 12, 7, 8, 0), cfg, last))
        // ďalší pondelok po 7:00 vygeneruje report za predchádzajúci týždeň
        assertEquals(ScheduleDecision.Nothing, reportDecision(LocalDateTime(2026, 12, 14, 6, 0), cfg, last))
        assertEquals(
            ScheduleDecision.Generate(LocalDate(2026, 12, 7)),
            reportDecision(LocalDateTime(2026, 12, 14, 7, 5), cfg, last),
        )
        assertEquals(ScheduleDecision.Nothing, reportDecision(LocalDateTime(2026, 12, 14, 9, 0), cfg, "2026-12-07"))
        // nedeľa večer -> aktuálny týždeň
        assertEquals(
            ScheduleDecision.Generate(LocalDate(2026, 12, 7)),
            reportDecision(LocalDateTime(2026, 12, 13, 20, 30), ReportSchedule(weekday = 6, hour = 20), last),
        )
        assertEquals(ScheduleDecision.Nothing, reportDecision(LocalDateTime(2026, 12, 14, 9, 0), cfg.copy(enabled = false), last))
    }

    @Test
    fun nextRun() {
        assertEquals(LocalDateTime(2026, 12, 7, 7, 0), nextReportAt(LocalDateTime(2026, 12, 6, 15, 0), cfg))
        assertEquals(LocalDateTime(2026, 12, 14, 7, 0), nextReportAt(LocalDateTime(2026, 12, 7, 7, 0), cfg))
    }

    @Test
    fun format() {
        assertEquals("82,5", fmtNum(82.5))
        assertEquals("80", fmtNum(80.0))
        assertEquals("1,75", fmtNum(1.75, 2))
        assertEquals("2,25", fmtNum(2.25, 2))
        assertEquals("–", fmtNum(null as Double?))
        assertEquals("55", fmtNum(55.0, 0))
        assertEquals("-0,6", fmtNum(-0.6))
        assertEquals("6. 12. 2026", fmtDate(LocalDate(2026, 12, 6)))
        assertEquals(2026 to 49, LocalDate(2026, 11, 30).isoWeek())
        assertEquals(2026 to 53, LocalDate(2026, 12, 31).isoWeek())
        assertEquals(2027 to 1, LocalDate(2027, 1, 4).isoWeek())
        assertEquals(LocalDate(2026, 11, 30), LocalDate(2026, 12, 6).weekStart())
        assertEquals(10.5, parseNum("10,5"))
    }
}

class ParseHhmmTest {
    @kotlin.test.Test
    fun parses() {
        kotlin.test.assertEquals(kotlinx.datetime.LocalTime(18, 30), parseHhmm("18:30"))
        kotlin.test.assertEquals(kotlinx.datetime.LocalTime(7, 5), parseHhmm(" 7.05 "))
        kotlin.test.assertNull(parseHhmm("24:00"))
        kotlin.test.assertNull(parseHhmm("18"))
    }
}
