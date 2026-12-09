package sk.cvicko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import sk.cvicko.data.Session
import sk.cvicko.data.nowMs
import sk.cvicko.domain.cardioText
import sk.cvicko.domain.fmtNum
import sk.cvicko.domain.hhmm
import sk.cvicko.domain.parseHhmm
import sk.cvicko.domain.parseNum
import sk.cvicko.domain.setText
import sk.cvicko.domain.toLocalDateTime

/**
 * Úprava odcvičeného tréningu z kalendára (alebo dodatočný zápis tréningu na deň, keď [id] je null):
 * tréning, dátum, čas, trvanie, poznámka a zapísané série. Všetko sa uloží naraz tlačidlom ✓,
 * ✕ alebo systémové späť zahodí zmeny.
 */
@Composable
fun SessionEditor(state: AppState, id: String?, date: String?, onDone: () -> Unit) {
    val j = state.journal
    val tz = j.tz
    val original = remember(id) { id?.let { sid -> j.sessions.firstOrNull { it.id == sid } } }
    val origStart = original?.startedAt?.toLocalDateTime(tz)
    var trainingId by remember(id) { mutableStateOf(original?.trainingId) }
    var dateText by remember(id) { mutableStateOf(origStart?.date?.toString() ?: date ?: state.repo.today().toString()) }
    var timeText by remember(id) { mutableStateOf(origStart?.hhmm() ?: "18:00") }
    var durationText by remember(id) {
        val f = original?.finishedAt
        mutableStateOf(if (original != null && f != null) fmtNum((f - original.startedAt) / 60000.0, 0) else "60")
    }
    var note by remember(id) { mutableStateOf(original?.note.orEmpty()) }
    val entries = remember(id) { mutableStateListOf<Entry>().apply { original?.let { addAll(j.sessionEntries(it.id)) } } }
    val deleted = remember(id) { mutableStateListOf<String>() }
    val stored = remember(id) { original?.let { o -> j.sessionEntries(o.id).map { it.id }.toSet() }.orEmpty() }
    val extra = remember(id) { mutableStateListOf<String>() }
    var pickTraining by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val training = trainingId?.let { j.trainings[it] }
    // aktivity: šablóna tréningu, potom aktivity zo záznamov a pridané ručne
    val activityIds = LinkedHashSet<String>().apply {
        j.trainingItems(trainingId).forEach { add(it.activityId) }
        entries.forEach { add(it.activityId) }
        addAll(extra)
    }
    val activities = activityIds.mapNotNull { j.activities[it] }

    fun save() {
        val d = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
        val t = parseHhmm(timeText)
        val dur = parseNum(durationText)
        if (d == null) return state.toast("Neplatný dátum (RRRR-MM-DD)")
        if (t == null) return state.toast("Neplatný čas (HH:MM)")
        if (dur == null || dur.isNaN() || dur <= 0) return state.toast("Zadaj trvanie v minútach")
        val start = d.atTime(t).toInstant(tz).toEpochMilliseconds()
        if (start > nowMs()) return state.toast("Tréning nemôže byť v budúcnosti")
        val name = training?.name ?: if (trainingId == null) "Voľný tréning" else original?.trainingName ?: "Tréning"
        val session = (original ?: Session(trainingName = name, startedAt = start)).copy(
            trainingId = trainingId,
            trainingName = name,
            startedAt = start,
            finishedAt = start + (dur * 60_000).toLong(),
            note = note.trim(),
        )
        // uložené záznamy sa posunú s tréningom, nové idú za ne; poradie ostane
        val shift = start - (original?.startedAt ?: start)
        var at = start
        val saved = entries.map { e ->
            at = if (e.id in stored) e.createdAt + shift else maxOf(at, start) + 1000
            e.copy(createdAt = at)
        }
        state.launch { saveSessionEdit(session, saved, deleted.toList()) }
        onDone()
    }

    EditorScaffold(
        title = if (original == null) "Zapísať tréning" else "Upraviť tréning: ${original.trainingName}",
        onCancel = onDone,
        onSave = { save() },
    ) {
        Labeled("Tréning") {
            Box {
                OutlinedButton(onClick = { pickTraining = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(training?.let { "${it.icon} ${it.name}" } ?: if (trainingId == null) "Voľný tréning" else original?.trainingName.orEmpty())
                }
                DropdownMenu(expanded = pickTraining, onDismissRequest = { pickTraining = false }) {
                    j.trainings.values.filter { !it.archived || it.id == trainingId }.sortedBy { it.name }.forEach { tr ->
                        DropdownMenuItem(text = { Text("${tr.icon} ${tr.name}") }, onClick = {
                            pickTraining = false
                            trainingId = tr.id
                        })
                    }
                    DropdownMenuItem(text = { Text("➕ Voľný tréning") }, onClick = {
                        pickTraining = false
                        trainingId = null
                    })
                }
            }
        }
        OutlinedTextField(dateText, { dateText = it }, label = { Text("Dátum (RRRR-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(timeText, { timeText = it }, label = { Text("Začiatok (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
            NumberField(durationText, { durationText = it }, "Trvanie", "min", Modifier.weight(1f), decimal = false)
        }

        SectionTitle("Aktivity")
        if (activities.isEmpty()) Muted("Zatiaľ bez aktivít.")
        activities.forEach { a ->
            SectionCard {
                Text("${a.icon} ${a.name}", style = MaterialTheme.typography.titleSmall)
                val own = entries.filter { it.activityId == a.id }
                if (own.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        own.forEachIndexed { i, e ->
                            val text = if (a.kind == Kind.STRENGTH) "${i + 1}. ${setText(e, a)}" else cardioText(e)
                            Chip(text) {
                                entries.remove(e)
                                if (e.id in stored) deleted.add(e.id)
                            }
                        }
                    }
                }
                EntryAdder(state, a, own.lastOrNull()) { entries.add(it.copy(sessionId = original?.id ?: "")) }
            }
        }
        Box {
            OutlinedButton(onClick = { addOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Pridať aktivitu") }
            DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                j.activities.values.filter { !it.archived && it.id !in activityIds }.sortedBy { it.name }.forEach { a ->
                    DropdownMenuItem(text = { Text("${a.icon} ${a.name}") }, onClick = {
                        addOpen = false
                        extra.add(a.id)
                    })
                }
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text("Poznámka") }, modifier = Modifier.fillMaxWidth())
        if (original != null) {
            TextButton(onClick = { confirmDelete = true }) { Text("Zmazať tréning", color = StatusRed) }
        }
    }
    if (confirmDelete && original != null) {
        ConfirmDialog(
            title = "Zmazať tréning?",
            text = "Tréning aj všetky jeho zapísané série sa zmažú.",
            confirm = "Zmazať",
            onConfirm = {
                state.launch { cancelSession(original.id) }
                onDone()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Riadok na pridanie série (sila) alebo záznamu (kardio, zábava) v editore tréningu. */
@Composable
private fun EntryAdder(state: AppState, a: Activity, last: Entry?, onAdd: (Entry) -> Unit) {
    if (a.kind == Kind.STRENGTH) {
        val seconds = a.repUnit == RepUnit.SECONDS
        var weight by remember(a.id) { mutableStateOf(last?.weight?.let { fmtNum(it, 2) }.orEmpty()) }
        var reps by remember(a.id) { mutableStateOf(last?.reps?.let { fmtNum(it, 0) }.orEmpty()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberField(weight, { weight = it }, "Váha", "kg", Modifier.weight(1f))
            NumberField(reps, { reps = it }, if (seconds) "Čas" else "Opakovania", if (seconds) "s" else "opak.", Modifier.weight(1f), decimal = false)
            Button(onClick = {
                val w = parseNum(weight)
                val r = parseNum(reps)
                if (r == null || r.isNaN() || r <= 0 || (w != null && (w.isNaN() || w < 0))) {
                    state.toast(if (seconds) "Zadaj sekundy" else "Zadaj počet opakovaní")
                } else {
                    onAdd(Entry(sessionId = "", activityId = a.id, weight = w?.takeIf { it > 0 }, reps = r))
                }
            }) { Text("+ Séria") }
        }
    } else {
        val cardio = a.kind == Kind.CARDIO
        var dur by remember(a.id) { mutableStateOf("") }
        var dist by remember(a.id) { mutableStateOf("") }
        var rpe by remember(a.id) { mutableStateOf("") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(dur, { dur = it }, "Čas", "min", Modifier.weight(1f), decimal = false)
            if (cardio) {
                NumberField(dist, { dist = it }, "Vzdialenosť", "km", Modifier.weight(1f))
                NumberField(rpe, { rpe = it }, "Náročnosť", "/10", Modifier.weight(1f), decimal = false)
            }
        }
        Button(onClick = {
            val d = parseNum(dur)
            val k = parseNum(dist)
            val r = parseNum(rpe)
            when {
                d == null || d.isNaN() || d <= 0 -> state.toast("Zadaj čas v minútach")
                k != null && (k.isNaN() || k < 0) -> state.toast("Neplatná vzdialenosť")
                r != null && (r.isNaN() || r < 1 || r > 10) -> state.toast("Náročnosť je 1–10")
                else -> {
                    onAdd(Entry(sessionId = "", activityId = a.id, durationMin = d, distanceKm = k?.takeIf { it > 0 }, rpe = r))
                    dur = ""; dist = ""; rpe = ""
                }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("+ Zapísať") }
    }
}
