package sk.cvicko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import sk.cvicko.domain.weekStart
import sk.cvicko.domain.weekdayIndex

@Composable
fun CalendarScreen(state: AppState, onEditSession: (id: String?, date: LocalDate) -> Unit) {
    val j = state.journal
    val today = state.repo.today()
    // uložené ako text, aby mesiac a vybraný deň prežili návrat z editora tréningu
    var monthKey by rememberSaveable { mutableStateOf(LocalDate(today.year, today.month, 1).toString()) }
    var selectedKey by rememberSaveable { mutableStateOf(today.toString()) }
    val month = LocalDate.parse(monthKey)
    val selected: LocalDate? = LocalDate.parse(selectedKey)

    val first = month
    val last = month.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    val gridStart = first.weekStart()
    val gridEnd = last.weekStart().plusDays(6)
    val days = j.calendar(gridStart, gridEnd, today)
    val inMonth = days.filter { it.date.month == month.month }
    val sessions = inMonth.flatMap { it.sessions }.filter { it.finished }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { monthKey = month.minus(1, DateTimeUnit.MONTH).toString() }) { Text("‹") }
            Text(
                "${MONTH_NAMES[month.month.number - 1]} ${month.year}",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { monthKey = month.plus(1, DateTimeUnit.MONTH).toString() }) { Text("›") }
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
                        onClick = { selectedKey = day.date.toString() },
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
        selected?.let { d -> days.firstOrNull { it.date == d }?.let { DayDetail(it, today, onEditSession) } }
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
        Text(
            "${day.date.day}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (inMonth) 1f else 0.35f),
        )
        val s = day.sessions.firstOrNull()
        when {
            s != null -> RingedIcon(s.icon, if (s.finished) s.status.status.color() else MaterialTheme.colorScheme.primary)
            day.missed -> RingedIcon(day.planned!!.training.icon, StatusRed, dashed = true)
            day.planned != null && day.date >= today -> RingedIcon(day.planned.training.icon, null, faded = true)
        }
    }
}

@Composable
private fun DayDetail(day: CalendarDay, today: LocalDate, onEdit: (String?, LocalDate) -> Unit) {
    SectionTitle("${DAY_NAMES[day.date.weekdayIndex]} ${fmtDateShort(day.date)}")
    if (day.sessions.isEmpty()) {
        SectionCard {
            val p = day.planned
            if (p == null) Muted("Voľno")
            else {
                Text("${p.training.icon} ${p.training.name}")
                Muted(if (day.missed) "Vynechané" else "Plánované" + if (p.note.isNotEmpty()) " · ${p.note}" else "")
            }
        }
    }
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
            // prebiehajúci tréning sa upravuje na obrazovke Dnes
            if (s.finished) TextButton(onClick = { onEdit(s.session.id, day.date) }) { Text("✎ Upraviť") }
        }
    }
    // dodatočný zápis, napr. keď sa tréning zabudol zapísať v ten deň
    if (day.date <= today) {
        TextButton(onClick = { onEdit(null, day.date) }) { Text("+ Zapísať tréning na tento deň") }
    }
}
