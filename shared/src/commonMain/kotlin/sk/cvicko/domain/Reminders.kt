package sk.cvicko.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime

/** Hodiny pripomienok dnešného tréningu. */
val REMINDER_HOURS = listOf(15, 18)

/** Po tejto hodine sa oneskorená pripomienka už neposiela. */
const val REMINDER_LATEST_HOUR = 21

/** Najbližšia pripomienka o [hour]:00 po [now]: dnes, ak ešte nebola, inak zajtra. */
fun nextReminderAt(now: LocalDateTime, hour: Int): LocalDateTime {
    val today = now.date.atTime(LocalTime(hour, 0))
    return if (today > now) today else now.date.plusDays(1).atTime(LocalTime(hour, 0))
}

/**
 * Text pripomienky o [hour]:00, alebo null, ak netreba: deň bez plánu alebo sa dnes už cvičilo
 * (aj tréning mimo plánu – vtedy obrazovka Dnes radí plánovaný presunúť).
 */
fun Journal.trainingReminder(today: LocalDate, hour: Int): String? {
    val p = planned(today) ?: return null
    if (sessions.any { sessionDate(it) == today }) return null
    val t = "${p.training.icon} ${p.training.name}"
    return if (hour < 18) {
        "Dnes ťa čaká $t. Ešte je dosť času! 💪"
    } else {
        "$t dnes ešte nie je odcvičený. Stihneš ho, alebo ho presunieš na iný deň?"
    }
}
