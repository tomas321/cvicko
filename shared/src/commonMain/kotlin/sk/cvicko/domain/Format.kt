package sk.cvicko.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round
import kotlin.time.Instant

/** Číslo so slovenskou desatinnou čiarkou, bez koncových núl: 82.50 -> "82,5", null -> "–". */
fun fmtNum(x: Double?, digits: Int = 1): String {
    if (x == null) return "–"
    val factor = 10.0.pow(digits)
    val scaled = round(x * factor).toLong()
    val sign = if (scaled < 0) "-" else ""
    val absScaled = abs(scaled)
    val factorL = factor.toLong()
    val whole = absScaled / factorL
    if (digits == 0) return sign + whole
    val frac = (absScaled % factorL).toString().padStart(digits, '0').trimEnd('0')
    return sign + whole + (if (frac.isNotEmpty()) ",$frac" else "")
}

fun fmtNum(x: Int?, digits: Int = 1): String = fmtNum(x?.toDouble(), digits)

/** Slovenský dátum „6. 12. 2026“. */
fun fmtDate(d: LocalDate): String = "${d.day}. ${d.month.number}. ${d.year}"

/** Krátky dátum „6. 12.“. */
fun fmtDateShort(d: LocalDate): String = "${d.day}. ${d.month.number}."

/** Parsovanie čísla z poľa (akceptuje čiarku). Prázdne -> null, nečíslo -> NaN. */
fun parseNum(text: String): Double? {
    val v = text.trim().replace(',', '.')
    if (v.isEmpty()) return null
    return v.toDoubleOrNull() ?: Double.NaN
}

val DAY_SHORT = listOf("Po", "Ut", "St", "Št", "Pi", "So", "Ne")
val DAY_NAMES = listOf("Pondelok", "Utorok", "Streda", "Štvrtok", "Piatok", "Sobota", "Nedeľa")
val MONTH_NAMES = listOf(
    "Január", "Február", "Marec", "Apríl", "Máj", "Jún",
    "Júl", "August", "September", "Október", "November", "December",
)

/** 0 = pondelok … 6 = nedeľa. */
val LocalDate.weekdayIndex: Int get() = dayOfWeek.ordinal

fun LocalDate.weekStart(): LocalDate = minus(weekdayIndex, DateTimeUnit.DAY)

fun LocalDate.plusDays(n: Int): LocalDate = plus(n, DateTimeUnit.DAY)

/** ISO týždeň: (rok, číslo týždňa). */
fun LocalDate.isoWeek(): Pair<Int, Int> {
    val thursday = weekStart().plusDays(3)
    return thursday.year to ((thursday.dayOfYear - 1) / 7 + 1)
}

fun Long.toLocalDateTime(tz: TimeZone): LocalDateTime = Instant.fromEpochMilliseconds(this).toLocalDateTime(tz)

fun Long.toLocalDate(tz: TimeZone): LocalDate = toLocalDateTime(tz).date

/** Čas z poľa „18:30“ alebo „18.30“ (aj „7:05“); neplatný -> null. */
fun parseHhmm(text: String): LocalTime? {
    val m = Regex("""^(\d{1,2})[:.](\d{2})$""").find(text.trim()) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    return if (h in 0..23 && min in 0..59) LocalTime(h, min) else null
}

fun LocalDateTime.hhmm(): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
