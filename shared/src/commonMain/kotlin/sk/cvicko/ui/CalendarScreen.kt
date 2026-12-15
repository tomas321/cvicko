package sk.cvicko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import sk.cvicko.domain.CalendarDay
import sk.cvicko.domain.DAY_NAMES
import sk.cvicko.domain.DAY_SHORT
import sk.cvicko.domain.MONTH_NAMES
import sk.cvicko.domain.Status
import sk.cvicko.domain.fmtDateShort
import sk.cvicko.domain.plusDays
import sk.cvicko.domain.sessionCoverage
import sk.cvicko.domain.weekStart
import sk.cvicko.domain.weekdayIndex

@Composable
fun CalendarScreen(state: AppState, onEditSession: (id: String?, date: LocalDate) -> Unit) {
    val j = state.journal
    val today = state.repo.today()
    // uložené ako text, aby mesiac a vybraný deň prežili návrat z editora tréningu;
    // spolu s dňom, kedy sa vybrali: na druhý deň (appka ostala v pamäti, návrat cez lištu)
    // sa výber vráti na dnešok, aby detail pod kalendárom nezostal na včerajšku
    var view by rememberSaveable { mutableStateOf(CalendarView(today).encode()) }
    val v = CalendarView.decode(view, today)
    val month = v.month
    val selected = v.selected
    fun update(month: LocalDate = v.month, selected: LocalDate = v.selected) {
        view = CalendarView(today, month, selected).encode()
    }

    val first = month
    val last = month.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    val gridStart = first.weekStart()
    val gridEnd = last.weekStart().plusDays(6)
    val days = j.calendar(gridStart, gridEnd, today)
    val inMonth = days.filter { it.date.month == month.month }
    val sessions = inMonth.flatMap { it.sessions }.filter { it.finished }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { update(month = month.minus(1, DateTimeUnit.MONTH)) }) { Text("‹") }
            Text(
                "${MONTH_NAMES[month.month.number - 1]} ${month.year}",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { update(month = month.plus(1, DateTimeUnit.MONTH)) }) { Text("›") }
        }
        Row(Modifier.fillMaxWidth()) {
            DAY_SHORT.forEach { Muted(it, Modifier.weight(1f).padding(vertical = 4.dp)) }
        }
        days.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                week.forEach { day ->
                    DayCell(
                        day = day,
                        today = today,
                        inMonth = day.date.month == month.month,
                        selected = day.date == selected,
                        modifier = Modifier.weight(1f),
                        onClick = { update(selected = day.date) },
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        Spacer(Modifier.height(8.dp))
        val counts = Status.entries.associateWith { s -> sessions.count { it.status.status == s } }
        val missed = inMonth.count { it.missed }
        Muted(
            "Tréningy: ${sessions.size} · 🟢 ${counts[Status.GREEN]} · 🟠 ${counts[Status.ORANGE]} · 🔴 ${counts[Status.RED]}" +
                if (missed > 0) " · vynechané: $missed" else "",
        )
        // detail vybraného dňa, aj keď je mimo zobrazeného mesiaca
        val detail = days.firstOrNull { it.date == selected } ?: j.calendar(selected, selected, today).first()
        DayDetail(state, detail, today, onEditSession)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DayCell(day: CalendarDay, today: LocalDate, inMonth: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val active = day.sessions.any { !it.finished }
    val bg = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        selected -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Color.Transparent
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .aspectRatio(0.8f)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .then(if (day.date == today) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(2.dp),
    ) {
        // deň so zmeneným tréningom oproti týždennému plánu má zvýraznené číslo
        Text(
            "${day.date.day}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (day.changed) FontWeight.Bold else null,
            color = (if (day.changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                .copy(alpha = if (inMonth) 1f else 0.35f),
        )
        val s = day.sessions.firstOrNull()
        when {
            s != null -> RingedIcon(s.icon, if (s.finished) s.status.status.color() else MaterialTheme.colorScheme.primary)
            day.missed -> RingedIcon(day.planned!!.training.icon, StatusRed, dashed = true)
            day.planned != null && day.date >= today -> RingedIcon(day.planned.training.icon, null, faded = true)
        }
    }
}

/** Zmena tréningu dňa, ktorá čaká na potvrdenie: popis voľby a samotný zápis. */
private class PendingChange(val label: String, val apply: suspend sk.cvicko.data.Repository.() -> Unit)

/**
 * Tréning dňa: čo je na deň naplánované a možnosť ho zmeniť (dnes a dopredu).
 * Minulé dni sú len na čítanie; zmena minulého dňa sa musí potvrdiť.
 * Zmena platí len pre tento deň a ostane uložená aj pri neskoršej zmene týždenného plánu.
 */
@Composable
private fun DayTraining(state: AppState, day: CalendarDay, today: LocalDate) {
    val j = state.journal
    val past = day.date < today
    var pending by remember(day.date) { mutableStateOf<PendingChange?>(null) }
    fun choose(label: String, apply: suspend sk.cvicko.data.Repository.() -> Unit) {
        if (past) pending = PendingChange(label, apply) else state.launch(apply)
    }
    val p = day.planned
    val weekly = j.weeklyPlanned(day.date)?.training
    val trainings = j.trainings.values.filter { !it.archived }.sortedBy { it.name }
    var open by remember(day.date) { mutableStateOf(false) }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(if (p == null) "Voľno" else "${p.training.icon} ${p.training.name}")
                val status = when {
                    day.missed -> "Vynechané"
                    p != null -> "Plánované"
                    else -> null
                }
                val note = j.planNote(day.date).takeIf { p != null && it.isNotEmpty() }
                listOfNotNull(status, note).takeIf { it.isNotEmpty() }?.let { Muted(it.joinToString(" · ")) }
                if (day.changed) {
                    Muted("Zmenené pre tento deň (týždenný plán: " + (weekly?.let { "${it.icon} ${it.name}" } ?: "voľno") + ")")
                }
            }
            Box {
                // minulý deň: nenápadné tlačidlo so zámkou, zmena až po potvrdení
                if (past) TextButton(onClick = { open = true }) { Text("🔒 Zmeniť") }
                else OutlinedButton(onClick = { open = true }) { Text("Zmeniť") }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    if (j.dayPlans.containsKey(day.date)) {
                        DropdownMenuItem(
                            text = { Text("↺ Podľa plánu (" + (weekly?.let { "${it.icon} ${it.name}" } ?: "voľno") + ")") },
                            onClick = {
                                open = false
                                choose("tréning podľa týždenného plánu") { resetDayTraining(day.date) }
                            },
                        )
                    }
                    DropdownMenuItem(text = { Text("Voľno") }, onClick = {
                        open = false
                        choose("voľno") { setDayTraining(day.date, null) }
                    })
                    trainings.forEach { t ->
                        DropdownMenuItem(text = { Text("${t.icon} ${t.name}") }, onClick = {
                            open = false
                            choose("${t.icon} ${t.name}") { setDayTraining(day.date, t.id) }
                        })
                    }
                }
            }
        }
    }
    pending?.let { c ->
        ConfirmDialog(
            title = "Zmeniť minulý deň?",
            text = "${DAY_NAMES[day.date.weekdayIndex]} ${fmtDateShort(day.date)} už prebehol. Zmena na ${c.label} " +
                "prepíše, čo bolo na tento deň naplánované, a zmení vynechané dni aj report toho týždňa. " +
                "Zapísané tréningy ostanú bez zmeny.",
            confirm = "Zmeniť",
            onConfirm = { state.launch(c.apply) },
            onDismiss = { pending = null },
        )
    }
}

/** Zobrazený mesiac a vybraný deň kalendára, s dňom, kedy sa vybrali ([madeOn]). */
private data class CalendarView(
    val madeOn: LocalDate,
    val month: LocalDate = LocalDate(madeOn.year, madeOn.month, 1),
    val selected: LocalDate = madeOn,
) {
    fun encode(): String = "$madeOn|$month|$selected"

    companion object {
        /** Výber z iného dňa ako [today] sa zahodí a kalendár sa otvorí na dnešku. */
        fun decode(s: String, today: LocalDate): CalendarView {
            val parts = s.split('|').map { runCatching { LocalDate.parse(it) }.getOrNull() }
            val v = if (parts.size == 3 && parts.all { it != null }) CalendarView(parts[0]!!, parts[1]!!, parts[2]!!) else null
            return if (v == null || v.madeOn != today) CalendarView(today) else v
        }
    }
}

@Composable
private fun DayDetail(state: AppState, day: CalendarDay, today: LocalDate, onEdit: (String?, LocalDate) -> Unit) {
    SectionTitle("${DAY_NAMES[day.date.weekdayIndex]} ${fmtDateShort(day.date)}")
    DayTraining(state, day, today)
    Spacer(Modifier.height(8.dp))
    day.sessions.forEach { s ->
        SectionCard(Modifier.padding(bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(s.status.status, 12.dp)
                Text("${s.icon} ${s.session.trainingName}", style = MaterialTheme.typography.titleMedium)
                if (!s.finished) Muted("prebieha")
            }
            s.status.items.forEach { it ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.padding(top = 5.dp)) { StatusDot(it.status) }
                    Column {
                        Text("${it.item.activity.icon} ${it.item.activity.name}" + if (it.item.target.isNotEmpty()) "  ·  ${it.item.target}" else "")
                        Muted(it.detail)
                    }
                }
            }
            if (s.session.note.isNotEmpty()) Muted("Poznámka: ${s.session.note}")
            MuscleCoverageToggle(state, state.journal.sessionCoverage(s.session))
            // prebiehajúci tréning sa upravuje na obrazovke Dnes
            if (s.finished) TextButton(onClick = { onEdit(s.session.id, day.date) }) { Text("✎ Upraviť") }
        }
    }
    // dodatočný zápis, napr. keď sa tréning zabudol zapísať v ten deň
    if (day.date <= today) {
        TextButton(onClick = { onEdit(null, day.date) }) { Text("+ Zapísať tréning na tento deň") }
    }
}
