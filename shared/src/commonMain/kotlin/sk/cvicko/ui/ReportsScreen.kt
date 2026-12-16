package sk.cvicko.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import sk.cvicko.data.SettingKeys
import sk.cvicko.domain.DAY_NAMES
import sk.cvicko.domain.ReportSchedule
import sk.cvicko.domain.fmtDate
import sk.cvicko.domain.isoWeek
import sk.cvicko.domain.plusDays
import sk.cvicko.domain.weekCoverage

@Composable
fun ReportsScreen(state: AppState, onOpen: (String) -> Unit) {
    val today = state.repo.today()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionTitle("Vygenerovať report") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    state.launch { onOpen(generateReport(state.journal, today.plusDays(-7)).id) }
                }, modifier = Modifier.weight(1f)) { Text("Minulý týždeň") }
                OutlinedButton(onClick = {
                    state.launch { onOpen(generateReport(state.journal, today).id) }
                }, modifier = Modifier.weight(1f)) { Text("Tento týždeň") }
            }
        }
        item { AutoReportSettings(state) }
        item { SectionTitle("Reporty") }
        if (state.reports.isEmpty()) item { Muted("Zatiaľ žiadne reporty.") }
        items(state.reports, key = { it.id }) { r ->
            val ws = LocalDate.parse(r.weekStart)
            val (y, w) = ws.isoWeek()
            SectionCard(Modifier.clickable { onOpen(r.id) }) {
                Text("Týždeň ${fmtDate(ws)} – ${fmtDate(ws.plusDays(6))}", style = MaterialTheme.typography.titleSmall)
                Muted("$y-W${w.toString().padStart(2, '0')}" + if (r.auto) " · automatický" else "")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun AutoReportSettings(state: AppState) {
    val s = state.settings
    val cfg = ReportSchedule(
        enabled = s[SettingKeys.REPORT_AUTO]?.let { it == "1" } ?: true,
        weekday = s[SettingKeys.REPORT_WEEKDAY]?.toIntOrNull() ?: 0,
        hour = s[SettingKeys.REPORT_HOUR]?.toIntOrNull() ?: 7,
    )
    fun save(new: ReportSchedule) {
        state.launch {
            setSetting(SettingKeys.REPORT_AUTO, if (new.enabled) "1" else "0")
            setSetting(SettingKeys.REPORT_WEEKDAY, new.weekday.toString())
            setSetting(SettingKeys.REPORT_HOUR, new.hour.toString())
            state.platform.scheduleWeeklyReport(new)
        }
    }
    var dayOpen by remember { mutableStateOf(false) }
    var hourOpen by remember { mutableStateOf(false) }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Automatický report")
                Muted("Za týždeň, ktorý sa vtedy končí, s notifikáciou")
            }
            Switch(checked = cfg.enabled, onCheckedChange = { save(cfg.copy(enabled = it)) })
        }
        if (cfg.enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { dayOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(DAY_NAMES[cfg.weekday]) }
                    DropdownMenu(expanded = dayOpen, onDismissRequest = { dayOpen = false }) {
                        DAY_NAMES.forEachIndexed { i, d ->
                            DropdownMenuItem(text = { Text(d) }, onClick = { dayOpen = false; save(cfg.copy(weekday = i)) })
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { hourOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("${cfg.hour}:00") }
                    DropdownMenu(expanded = hourOpen, onDismissRequest = { hourOpen = false }) {
                        (0..23).forEach { h ->
                            DropdownMenuItem(text = { Text("$h:00") }, onClick = { hourOpen = false; save(cfg.copy(hour = h)) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportDetail(state: AppState, id: String, onBack: () -> Unit) {
    val r = state.reports.firstOrNull { it.id == id }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            TextButton(onClick = onBack) { Text("‹ Späť") }
        }
        if (r == null) {
            Muted("Report sa pripravuje…")
            return@Column
        }
        val (y, w) = LocalDate.parse(r.weekStart).isoWeek()
        val fileName = "cvicko-report-$y-W${w.toString().padStart(2, '0')}.md"
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { state.platform.shareMarkdown(fileName, r.markdown) }, modifier = Modifier.weight(1f)) { Text("Zdieľať .md") }
            OutlinedButton(onClick = {
                state.platform.copyToClipboard(r.markdown)
                state.toast("Skopírované")
            }) { Text("Kopírovať") }
        }
        SectionCard { MarkdownText(r.markdown) }
        val coverage = state.journal.weekCoverage(LocalDate.parse(r.weekStart))
        if (!coverage.isEmpty) {
            // celý týždeň na jednej postave; text je v sekcii „Partie svalov“ reportu
            SectionCard {
                Text("Partie svalov za týždeň", style = MaterialTheme.typography.titleSmall)
                BodyFigure(coverage, Modifier.fillMaxWidth(), semaphore = true)
            }
        }
        TextButton(onClick = { confirmDelete = true }) { Text("Zmazať report", color = StatusRed) }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmDelete && r != null) {
        ConfirmDialog("Zmazať report?", "Report sa dá kedykoľvek vygenerovať znova.", "Zmazať",
            onConfirm = { state.launch { deleteReport(r.id) }; onBack() }, onDismiss = { confirmDelete = false })
    }
}
