package sk.cvicko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import sk.cvicko.data.BodyMeasurement
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import sk.cvicko.domain.fmtDate
import sk.cvicko.domain.fmtNum
import sk.cvicko.domain.fmtSet
import sk.cvicko.domain.parseNum

@Composable
fun ProgressScreen(state: AppState) {
    val j = state.journal
    val body = j.body.filterNot { it.deleted }.sortedByDescending { it.date }
    val withHistory = j.activities.values
        .filter { a -> j.entries.any { it.activityId == a.id } }
        .sortedWith(compareBy({ it.kind }, { it.name }))
    var activityId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = activityId?.let { j.activities[it] } ?: withHistory.firstOrNull()
    var pickOpen by remember { mutableStateOf(false) }
    var cardioMetric by rememberSaveable { mutableStateOf(0) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionTitle("Telo") }
        item { BodyForm(state) }
        item {
            SectionCard {
                Muted("Váha (kg)")
                LineChart(body.mapNotNull { b -> b.weight?.let { ChartPoint(LocalDate.parse(b.date), it) } }, "kg")
                Spacer(Modifier.height(8.dp))
                Muted("Obvod pása (cm)")
                LineChart(body.mapNotNull { b -> b.waist?.let { ChartPoint(LocalDate.parse(b.date), it) } }, "cm", StatusOrange)
            }
        }
        items(body.take(12), key = { it.id }) { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmtDate(LocalDate.parse(b.date)), Modifier.weight(1f))
                Text(listOfNotNull(b.weight?.let { "${fmtNum(it)} kg" }, b.waist?.let { "pás ${fmtNum(it)} cm" }).joinToString(" · "))
                TextButton(onClick = { state.launch { deleteBody(b.id) } }) { Text("✕") }
            }
        }

        item { SectionTitle("Aktivita") }
        item {
            SectionCard {
                if (selected == null) {
                    Muted("Zatiaľ žiadne záznamy.")
                    return@SectionCard
                }
                Box {
                    OutlinedButton(onClick = { pickOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("${selected.icon} ${selected.name}") }
                    DropdownMenu(expanded = pickOpen, onDismissRequest = { pickOpen = false }) {
                        withHistory.forEach { a ->
                            DropdownMenuItem(text = { Text("${a.icon} ${a.name}") }, onClick = {
                                activityId = a.id
                                pickOpen = false
                            })
                        }
                    }
                }
                val hist = j.history(selected.id)
                if (selected.kind == Kind.STRENGTH) {
                    val weighted = selected.repUnit == RepUnit.REPS && hist.any { (it.best?.weight ?: 0.0) > 0 }
                    Muted(if (weighted) "Odhad 1RM z najlepšej série (Epley)" else if (selected.repUnit == RepUnit.SECONDS) "Najdlhšia séria" else "Najviac opakovaní")
                    LineChart(hist.map { ChartPoint(it.date, it.score) }, if (weighted) "kg" else if (selected.repUnit == RepUnit.SECONDS) "s" else "opak.")
                    hist.takeLast(5).reversed().forEach { p ->
                        Muted("${fmtDate(p.date)}: ${p.best?.let { fmtSet(it.weight, it.reps, selected.repUnit) }}")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = cardioMetric == 0, onClick = { cardioMetric = 0 }, label = { Text("Čas") })
                        FilterChip(selected = cardioMetric == 1, onClick = { cardioMetric = 1 }, label = { Text("Vzdialenosť") })
                    }
                    if (cardioMetric == 0) LineChart(hist.map { ChartPoint(it.date, it.durationMin) }, "min")
                    else LineChart(hist.filter { it.distanceKm > 0 }.map { ChartPoint(it.date, it.distanceKm) }, "km")
                }
            }
        }

        item { SectionTitle("História tréningov") }
        val sessions = j.sessions.filter { it.finishedAt != null }.reversed().take(40)
        items(sessions, key = { it.id }) { s ->
            val st = j.sessionStatus(s)
            val icon = s.trainingId?.let { j.trainings[it]?.icon }.orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(st.status)
                Text("$icon ${s.trainingName}", Modifier.weight(1f))
                Muted(fmtDate(j.sessionDate(s)))
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun BodyForm(state: AppState) {
    var date by remember { mutableStateOf(state.repo.today().toString()) }
    var weight by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    SectionCard {
        OutlinedTextField(date, { date = it }, label = { Text("Dátum (RRRR-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(weight, { weight = it }, "Váha", "kg", Modifier.weight(1f))
            NumberField(waist, { waist = it }, "Pás", "cm", Modifier.weight(1f))
        }
        Button(onClick = {
            val d = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
            val w = parseNum(weight)
            val p = parseNum(waist)
            when {
                d == null -> state.toast("Neplatný dátum")
                (w == null && p == null) || w?.isNaN() == true || p?.isNaN() == true -> state.toast("Zadaj váhu alebo obvod pása")
                else -> {
                    state.launch { saveBody(BodyMeasurement(date = d.toString(), weight = w, waist = p)) }
                    weight = ""
                    waist = ""
                }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Uložiť meranie") }
    }
}
