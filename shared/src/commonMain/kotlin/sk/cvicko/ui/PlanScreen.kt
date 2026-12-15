package sk.cvicko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import sk.cvicko.data.PlanDay
import sk.cvicko.data.SettingKeys
import sk.cvicko.domain.DAY_NAMES

@Composable
fun PlanScreen(state: AppState, onEditPrinciples: () -> Unit, onNewTraining: () -> Unit) {
    val j = state.journal
    val trainings = j.trainings.values.filter { !it.archived }.sortedBy { it.name }
    val principles = state.settings[SettingKeys.PRINCIPLES].orEmpty()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionTitle("Týždenný plán") }
        if (trainings.isEmpty()) {
            item {
                SectionCard {
                    Text("Zatiaľ nemáš žiadny tréning", style = MaterialTheme.typography.titleMedium)
                    Muted("Najprv si vytvor tréning, potom ho tu priraď ku dňom v týždni.")
                    Button(onClick = onNewTraining, modifier = Modifier.fillMaxWidth()) { Text("Vytvoriť tréning") }
                }
            }
        }
        items(7) { day ->
            val p = j.plan[day] ?: PlanDay(day = day)
            var note by remember(p.id, p.note) { mutableStateOf(p.note) }
            var open by remember { mutableStateOf(false) }
            val t = p.trainingId?.let { j.trainings[it] }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(DAY_NAMES[day], style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(84.dp))
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (t != null) "${t.icon} ${t.name}" else "Voľno", maxLines = 1)
                        }
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            DropdownMenuItem(text = { Text("Voľno") }, onClick = {
                                open = false
                                state.launch { savePlanDay(p.copy(trainingId = null)) }
                            })
                            trainings.forEach { tr ->
                                DropdownMenuItem(text = { Text("${tr.icon} ${tr.name}") }, onClick = {
                                    open = false
                                    state.launch { savePlanDay(p.copy(trainingId = tr.id)) }
                                })
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("Poznámka") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (note != p.note) {
                        TextButton(onClick = { state.launch { savePlanDay(p.copy(note = note)) } }) { Text("Uložiť") }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Zásady", Modifier.weight(1f))
                TextButton(onClick = onEditPrinciples) { Text("Upraviť") }
            }
        }
        item {
            SectionCard { MarkdownText(principles.ifBlank { "_Zatiaľ bez zásad._" }) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun PrinciplesEditor(state: AppState, onDone: () -> Unit) {
    var text by remember { mutableStateOf(state.settings[SettingKeys.PRINCIPLES].orEmpty()) }
    EditorScaffold(
        title = "Upraviť zásady",
        onCancel = onDone,
        onSave = {
            state.launch { setSetting(SettingKeys.PRINCIPLES, text) }
            onDone()
        },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
            label = { Text("Markdown") },
        )
    }
}
