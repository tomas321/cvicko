package sk.cvicko.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import sk.cvicko.data.Activity
import sk.cvicko.data.Kind
import sk.cvicko.data.Muscle
import sk.cvicko.data.RepUnit
import sk.cvicko.data.Training
import sk.cvicko.data.TrainingItem
import sk.cvicko.data.newId
import sk.cvicko.domain.activityCoverage
import sk.cvicko.domain.fmtNum
import sk.cvicko.domain.parseNum

private val KIND_LABEL = mapOf(Kind.STRENGTH to "Sila", Kind.CARDIO to "Kardio", Kind.FUN to "Zábava")

@Composable
fun TrainingsScreen(state: AppState, onEditTraining: (String?) -> Unit, onEditActivity: (String?) -> Unit) {
    var showActivities by rememberSaveable { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    // vybrané partie svalov (kľúče); prázdne = bez filtra, inak aktivita musí mať aspoň jednu z nich
    var muscleFilter by rememberSaveable { mutableStateOf(listOf<String>()) }
    val j = state.journal

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 12.dp)) {
                FilterChip(selected = !showActivities, onClick = { showActivities = false }, label = { Text("Tréningy") })
                FilterChip(selected = showActivities, onClick = { showActivities = true }, label = { Text("Aktivity") })
                Spacer(Modifier.weight(1f))
                Muted("Archív")
                Switch(checked = showArchived, onCheckedChange = { showArchived = it })
            }
        }
        if (!showActivities) {
            val list = j.trainings.values.filter { showArchived || !it.archived }.sortedBy { it.name }
            if (list.isEmpty()) item {
                SectionCard {
                    Text("Zatiaľ nemáš žiadny tréning", style = MaterialTheme.typography.titleMedium)
                    Muted(
                        "Tréning je skupina cvikov, ktoré robíš spolu, napríklad „Sila – celé telo“ alebo „Plávanie“. " +
                            "Cviky si vyberieš z pripravenej knižnice v záložke Aktivity alebo si pridáš vlastné.",
                    )
                }
            }
            items(list, key = { it.id }) { t ->
                SectionCard(Modifier.clickable { onEditTraining(t.id) }) {
                    Text("${t.icon} ${t.name}" + if (t.archived) " (archív)" else "", style = MaterialTheme.typography.titleMedium)
                    val acts = j.trainingItems(t.id).mapNotNull { j.activities[it.activityId]?.name }
                    Muted(listOf(t.venue).filter { it.isNotEmpty() }.plus(acts.joinToString(", ")).joinToString(" · "))
                }
            }
            item { Button(onClick = { onEditTraining(null) }, modifier = Modifier.fillMaxWidth()) { Text("+ Nový tréning") } }
        } else {
            val selected = muscleFilter.mapNotNull { Muscle.of(it) }.toSet()
            item {
                MuscleChips(selected) { m ->
                    muscleFilter = if (m.key in muscleFilter) muscleFilter - m.key else muscleFilter + m.key
                }
            }
            // „Celý chrbát“ nájde aj cviky na časti chrbta a naopak
            val wanted = Muscle.expand(selected)
            val list = j.activities.values
                .filter { showArchived || !it.archived }
                .filter { selected.isEmpty() || Muscle.expand(it.muscles).any { m -> m in wanted } }
                .sortedWith(compareBy({ it.kind }, { it.name }))
            if (list.isEmpty()) item { Muted("Žiadna aktivita pre vybrané partie.") }
            items(list, key = { it.id }) { a ->
                SectionCard(Modifier.clickable { onEditActivity(a.id) }) {
                    Text("${a.icon} ${a.name}" + if (a.archived) " (archív)" else "", style = MaterialTheme.typography.titleMedium)
                    Muted(listOf(KIND_LABEL.getValue(a.kind), a.defaultTarget).filter { it.isNotEmpty() }.joinToString(" · "))
                    if (a.muscles.isNotEmpty()) Muted("💪 " + musclesLabel(a.muscles))
                }
            }
            item { Button(onClick = { onEditActivity(null) }, modifier = Modifier.fillMaxWidth()) { Text("+ Nová aktivita") } }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Partie v poradí enumu, napr. "Hrudník, Triceps". */
fun musclesLabel(muscles: Set<Muscle>): String = Muscle.entries.filter { it in muscles }.joinToString(", ") { it.label }

/** Čipy všetkých partií svalov; [selected] sú zvýraznené. Slúži na filter aj v editore aktivity. */
@Composable
fun MuscleChips(selected: Set<Muscle>, onToggle: (Muscle) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Muscle.entries.forEach { m ->
            FilterChip(selected = m in selected, onClick = { onToggle(m) }, label = { Text(m.label) })
        }
    }
}

private data class EditItem(val key: String = newId(), val activityId: String, val target: String, val note: String)

@Composable
fun TrainingEditor(state: AppState, id: String?, onDone: () -> Unit) {
    val j = state.journal
    val original = remember(id) { id?.let { j.trainings[it] } }
    var name by remember(id) { mutableStateOf(original?.name.orEmpty()) }
    var icon by remember(id) { mutableStateOf(original?.icon ?: "🏋️") }
    var venue by remember(id) { mutableStateOf(original?.venue.orEmpty()) }
    var description by remember(id) { mutableStateOf(original?.description.orEmpty()) }
    val items = remember(id) {
        mutableStateListOf<EditItem>().apply {
            addAll(j.trainingItems(id).map { EditItem(activityId = it.activityId, target = it.target, note = it.note) })
        }
    }
    var addOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        if (name.isBlank()) {
            state.toast("Zadaj názov tréningu")
            return
        }
        val t = (original ?: Training(name = name)).copy(
            name = name.trim(), icon = icon, venue = venue.trim(), description = description.trim(),
        )
        val its = items.map {
            TrainingItem(trainingId = t.id, activityId = it.activityId, position = 0, target = it.target.trim(), note = it.note.trim())
        }
        state.launch { saveTraining(t, its) }
        onDone()
    }

    EditorScaffold(
        title = if (original == null) "Nový tréning" else "Upraviť tréning: ${original.name}",
        onCancel = onDone,
        onSave = { save() },
    ) {
        OutlinedTextField(name, { name = it }, label = { Text("Názov") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Labeled("Ikona") { IconPickerButton(icon) { icon = it } }
        OutlinedTextField(venue, { venue = it }, label = { Text("Miesto") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text("Popis") }, modifier = Modifier.fillMaxWidth())

        SectionTitle("Aktivity")
        items.forEachIndexed { i, it ->
            val a = j.activities[it.activityId] ?: return@forEachIndexed
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${a.icon} ${a.name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(enabled = i > 0, onClick = { items.add(i - 1, items.removeAt(i)) }) { Text("↑") }
                    TextButton(enabled = i < items.lastIndex, onClick = { items.add(i + 1, items.removeAt(i)) }) { Text("↓") }
                    TextButton(onClick = { items.removeAt(i) }) { Text("✕") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(it.target, { v -> items[i] = it.copy(target = v) }, label = { Text("Cieľ") },
                        placeholder = { Text(a.defaultTarget) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(it.note, { v -> items[i] = it.copy(note = v) }, label = { Text("Poznámka") },
                        singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        }
        Box {
            OutlinedButton(onClick = { addOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Pridať aktivitu") }
            DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                j.activities.values.filter { !it.archived }.sortedBy { it.name }.forEach { a ->
                    DropdownMenuItem(text = { Text("${a.icon} ${a.name}") }, onClick = {
                        addOpen = false
                        items.add(EditItem(activityId = a.id, target = a.defaultTarget, note = ""))
                    })
                }
            }
        }
        // čo tréning plánuje precvičiť (len silové aktivity s partiami)
        MuscleCoverageToggle(state, activityCoverage(items.mapNotNull { j.activities[it.activityId] }), counts = false)
        if (original != null) {
            if (original.archived) {
                TextButton(onClick = { state.launch { saveTraining(original.copy(archived = false), items.map {
                    TrainingItem(trainingId = original.id, activityId = it.activityId, position = 0, target = it.target, note = it.note)
                }) }; onDone() }) { Text("Obnoviť z archívu") }
            } else {
                TextButton(onClick = { confirmDelete = true }) { Text("Zmazať tréning", color = StatusRed) }
            }
        }
    }
    if (confirmDelete && original != null) {
        ConfirmDialog(
            title = "Zmazať tréning?",
            text = "Ak už bol odcvičený, iba sa archivuje a história ostane. Z plánu sa odstráni.",
            confirm = "Zmazať",
            onConfirm = {
                state.launch {
                    val archived = deleteTraining(original)
                    state.toast(if (archived) "Tréning bol archivovaný" else "Tréning bol zmazaný")
                }
                onDone()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
fun ActivityEditor(state: AppState, id: String?, onDone: () -> Unit) {
    val original = remember(id) { id?.let { state.journal.activities[it] } }
    var name by remember(id) { mutableStateOf(original?.name.orEmpty()) }
    var icon by remember(id) { mutableStateOf(original?.icon ?: "🏋️") }
    var kind by remember(id) { mutableStateOf(original?.kind ?: Kind.STRENGTH) }
    var unit by remember(id) { mutableStateOf(original?.repUnit ?: RepUnit.REPS) }
    var increment by remember(id) { mutableStateOf(fmtNum(original?.increment ?: 2.5, 2)) }
    var target by remember(id) { mutableStateOf(original?.defaultTarget.orEmpty()) }
    var description by remember(id) { mutableStateOf(original?.description.orEmpty()) }
    var muscles by remember(id) { mutableStateOf(original?.muscles.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    // prírastok používa len návrh progresie pri sériách s opakovaniami
    val weighted = kind == Kind.STRENGTH && unit == RepUnit.REPS

    fun save() {
        val inc = if (weighted) parseNum(increment) ?: 0.0 else 0.0
        if (name.isBlank() || inc.isNaN()) {
            state.toast(if (name.isBlank()) "Zadaj názov aktivity" else "Neplatný prírastok")
            return
        }
        val a = (original ?: Activity(name = name)).copy(
            name = name.trim(), icon = icon, kind = kind,
            repUnit = if (kind == Kind.STRENGTH) unit else RepUnit.REPS,
            increment = inc,
            defaultTarget = target.trim(), description = description.trim(), muscles = muscles,
        )
        state.launch { saveActivity(a) }
        onDone()
    }

    EditorScaffold(
        title = if (original == null) "Nová aktivita" else "Upraviť aktivitu: ${original.name}",
        onCancel = onDone,
        onSave = { save() },
    ) {
        OutlinedTextField(name, { name = it }, label = { Text("Názov") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Labeled("Ikona") { IconPickerButton(icon) { icon = it } }
        Labeled("Druh") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kind.entries.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(KIND_LABEL.getValue(k)) }) }
            }
        }
        if (kind == Kind.STRENGTH) {
            Labeled("Jednotka") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = unit == RepUnit.REPS, onClick = { unit = RepUnit.REPS }, label = { Text("Opakovania") })
                    FilterChip(selected = unit == RepUnit.SECONDS, onClick = { unit = RepUnit.SECONDS }, label = { Text("Sekundy") })
                }
            }
        }
        Labeled("Partie svalov") {
            MuscleChips(muscles) { m -> muscles = if (m in muscles) muscles - m else muscles + m }
        }
        if (weighted) {
            NumberField(
                increment, { increment = it }, "Prírastok váhy", "kg", Modifier.fillMaxWidth(),
                hint = "O koľko kg pridať, keď zvládneš horný počet opakovaní vo všetkých sériách",
            )
        }
        OutlinedTextField(target, { target = it }, label = { Text("Predvolený cieľ") },
            placeholder = { Text(if (kind == Kind.STRENGTH) "3×8–12" else "30–45 min") },
            supportingText = {
                Text(if (kind == Kind.STRENGTH) "Série × opakovania, napr. 3×8–12" else "Napr. 30–45 min")
            },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text("Popis") },
            placeholder = { Text("Technika, na čo si dať pozor…") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        if (original != null) {
            if (original.archived) {
                TextButton(onClick = { state.launch { saveActivity(original.copy(archived = false)) }; onDone() }) { Text("Obnoviť z archívu") }
            } else {
                TextButton(onClick = { confirmDelete = true }) { Text("Zmazať aktivitu", color = StatusRed) }
            }
        }
    }
    if (confirmDelete && original != null) {
        ConfirmDialog(
            title = "Zmazať aktivitu?",
            text = "Ak je použitá v tréningu alebo v zápisoch, iba sa archivuje.",
            confirm = "Zmazať",
            onConfirm = {
                state.launch {
                    val archived = deleteActivity(original)
                    state.toast(if (archived) "Aktivita bola archivovaná" else "Aktivita bola zmazaná")
                }
                onDone()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
