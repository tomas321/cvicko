package sk.cvicko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sk.cvicko.data.Activity
import sk.cvicko.data.Entry
import sk.cvicko.data.Kind
import sk.cvicko.data.RepUnit
import sk.cvicko.data.Session
import sk.cvicko.data.Training
import sk.cvicko.domain.DAY_NAMES
import sk.cvicko.domain.DAY_SHORT
import sk.cvicko.domain.OffPlanDay
import sk.cvicko.domain.SessionItem
import sk.cvicko.domain.activityCoverage
import sk.cvicko.domain.bestSet
import sk.cvicko.domain.cardioText
import sk.cvicko.domain.fmtDateShort
import sk.cvicko.domain.fmtNum
import sk.cvicko.domain.hhmm
import sk.cvicko.domain.parseNum
import sk.cvicko.domain.plusDays
import sk.cvicko.domain.sessionCoverage
import sk.cvicko.domain.setText
import sk.cvicko.domain.suggest
import sk.cvicko.domain.toLocalDateTime
import sk.cvicko.domain.weekdayIndex

@Composable
fun TodayScreen(state: AppState, onNewTraining: () -> Unit, onOpenPlan: () -> Unit) {
    val active = state.journal.activeSession()
    if (active != null) ActiveSession(state, active) else NoSession(state, onNewTraining, onOpenPlan)
}

@Composable
private fun NoSession(state: AppState, onNewTraining: () -> Unit, onOpenPlan: () -> Unit) {
    val j = state.journal
    val today = state.repo.today()
    val planned = j.planned(today)
    val tomorrow = j.planned(today.plusDays(1))
    val trainings = j.trainings.values.filter { !it.archived }.sortedBy { it.name }
    // nová inštalácia nemá tréningy ani plán: namiesto plánu povzbudíme k zostaveniu prvého tréningu
    val hasPlan = j.plan.values.any { p -> p.trainingId?.let { j.trainings[it] } != null } || planned != null
    // výber tréningu mimo dnešného plánu čaká na potvrdenie (Pick(null) = voľný tréning)
    var offPlanPick by remember { mutableStateOf<Pick?>(null) }
    fun pick(t: Training?) {
        if (hasPlan && j.isOffPlan(t, today)) offPlanPick = Pick(t) else state.launch { startSession(t) }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionTitle("${DAY_NAMES[today.weekdayIndex]} ${fmtDateShort(today)}") }
        if (trainings.isEmpty()) {
            item { Welcome(onNewTraining, onFree = { pick(null) }) }
            item { Spacer(Modifier.height(24.dp)) }
            return@LazyColumn
        }
        val off = j.offPlan(today)
        item {
            if (!hasPlan) {
                NoPlan(onOpenPlan)
            } else if (off != null) {
                OffPlanBanner(off)
            } else SectionCard {
                if (planned != null) {
                    val t = planned.training
                    Text("${t.icon} ${t.name}", style = MaterialTheme.typography.headlineSmall)
                    if (t.venue.isNotEmpty()) Muted(t.venue)
                    if (planned.note.isNotEmpty()) Muted(planned.note)
                    if (t.description.isNotEmpty()) Text(t.description, style = MaterialTheme.typography.bodyMedium)
                    j.trainingItems(t.id).forEach { item ->
                        val a = j.activities[item.activityId] ?: return@forEach
                        Text("${a.icon} ${a.name}  ·  ${item.target.ifEmpty { a.defaultTarget }}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { state.launch { startSession(t) } }, modifier = Modifier.fillMaxWidth()) {
                        Text("Začať")
                    }
                } else {
                    Text("Voľno", style = MaterialTheme.typography.headlineSmall)
                    val note = j.planNote(today)
                    Muted(if (note.isNotEmpty() && note != "Voľno") note else "Dnes nemáš nič naplánované. Regenerácia je tiež tréning.")
                }
            }
        }
        item { SectionTitle(if (hasPlan) "Iný tréning" else "Začať tréning") }
        item {
            SectionCard {
                var open by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("Vybrať tréning…") }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        trainings.forEach { t ->
                            DropdownMenuItem(
                                text = { Text("${t.icon} ${t.name}") },
                                onClick = {
                                    open = false
                                    pick(t)
                                },
                            )
                        }
                        DropdownMenuItem(text = { Text("➕ Voľný tréning") }, onClick = {
                            open = false
                            pick(null)
                        })
                    }
                }
            }
        }
        item {
            val tt = tomorrow?.training
            if (hasPlan) {
                Muted("Zajtra: " + if (tt != null) "${tt.icon} ${tt.name}" + (if (tt.venue.isNotEmpty()) " · ${tt.venue}" else "") else "voľno")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    offPlanPick?.let { p ->
        val chosen = p.training?.let { "${it.icon} ${it.name}" } ?: "voľný tréning"
        val plannedName = planned?.training?.let { "${it.icon} ${it.name}" }
        ConfirmDialog(
            title = "Toto nie je dnešný plán",
            text = if (plannedName != null) {
                "Na dnes máš v pláne $plannedName. Pokojne si daj aj $chosen, len potom " +
                    "nezabudni plánovaný tréning presunúť na iný deň. 🙂"
            } else {
                "Dnes máš podľa plánu voľno. Ak sa cítiš dobre, zacvič si $chosen – len nezabudni aj na oddych. 🙂"
            },
            confirm = "Začať aj tak",
            onConfirm = { state.launch { startSession(p.training) } },
            onDismiss = { offPlanPick = null },
        )
    }
}

private class Pick(val training: Training?)

/** Prázdna appka (nová inštalácia): žiadny tréning, povzbudenie zostaviť si prvý. */
@Composable
private fun Welcome(onNewTraining: () -> Unit, onFree: () -> Unit) {
    SectionCard {
        Text("Vitaj v Cvičku! 👋", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Zatiaľ tu nemáš žiadny tréning. Zostav si prvý z pripravených cvikov, zaberie to len pár minút.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Muted("1. Vytvor tréning a pridaj doň cviky.")
        Muted("2. V Pláne ho priraď ku dňom v týždni.")
        Muted("3. Príď sem, daj Začať a zapisuj série. 💪")
        Button(onClick = onNewTraining, modifier = Modifier.fillMaxWidth()) { Text("Vytvoriť prvý tréning") }
        OutlinedButton(onClick = onFree, modifier = Modifier.fillMaxWidth()) { Text("Alebo začni hneď voľný tréning") }
    }
}

/** Tréningy už sú, ale týždenný plán je prázdny. */
@Composable
private fun NoPlan(onOpenPlan: () -> Unit) {
    SectionCard {
        Text("Ešte nemáš týždenný plán", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Priraď svoje tréningy ku dňom v týždni a Cvičko ti každý deň ukáže, čo ťa čaká, a pripomenie ti ho.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onOpenPlan, modifier = Modifier.fillMaxWidth()) { Text("Nastaviť plán") }
    }
}

/** Namiesto plánovaného tréningu, keď sa dnes odcvičilo niečo iné. */
@Composable
private fun OffPlanBanner(off: OffPlanDay) {
    val done = off.done.joinToString(", ") { it.trainingName }
    val missing = "${off.missing.icon} ${off.missing.name}"
    SectionCard {
        Text("Dnes máš odcvičené $done namiesto plánovaného $missing. 💪", style = MaterialTheme.typography.titleMedium)
        Text(
            "$missing ti teraz chýba. Zváž, či ho presunieš na iný deň" +
                if (off.freeDays.isEmpty()) "." else ", napríklad na voľný deň: " +
                    off.freeDays.joinToString(", ") { "${DAY_SHORT[it.weekdayIndex]} ${fmtDateShort(it)}" } + ".",
            style = MaterialTheme.typography.bodyMedium,
        )
        Muted("A nezabudni si oddýchnuť – regenerácia je tiež tréning. 😴")
    }
}

@Composable
private fun ActiveSession(state: AppState, session: Session) {
    val j = state.journal
    // aktivity pridané mimo plánu sa uložia až prvým zápisom, dovtedy sú len v stave obrazovky
    var extra by remember(session.id) { mutableStateOf(listOf<String>()) }
    val planned = j.sessionItems(session)
    val cards = planned + extra.filter { id -> planned.none { it.activity.id == id } }
        .mapNotNull { j.activities[it] }
        .map { SessionItem(it, it.defaultTarget, "") }
    var note by remember(session.id) { mutableStateOf(session.note) }
    var confirmCancel by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionTitle(session.trainingName)
            Muted("Začiatok ${session.startedAt.toLocalDateTime(j.tz).hhmm()}")
        }
        items(cards, key = { it.activity.id }) { item -> ActivityCard(state, session, item) }
        item { AddActivity(state, cards.map { it.activity.id }.toSet()) { extra = extra + it } }
        item {
            // postava sa vypĺňa priebežne podľa zapísaných sérií
            MuscleCoverageToggle(
                state, j.sessionCoverage(session),
                available = !activityCoverage(cards.map { it.activity }).isEmpty,
            )
        }
        item {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Poznámka") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { state.launch { finishSession(session, note) } }, modifier = Modifier.weight(1f)) {
                    Text("Ukončiť")
                }
                OutlinedButton(onClick = { confirmCancel = true }) { Text("Zrušiť") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmCancel) {
        ConfirmDialog(
            title = "Zrušiť tréning?",
            text = "Tréning aj všetky zapísané série sa zmažú.",
            confirm = "Zrušiť tréning",
            onConfirm = { state.launch { cancelSession(session.id) } },
            onDismiss = { confirmCancel = false },
        )
    }
}

@Composable
private fun AddActivity(state: AppState, present: Set<String>, onAdd: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val options = state.journal.activities.values.filter { !it.archived && it.id !in present }.sortedBy { it.name }
    Box {
        TextButton(onClick = { open = true }) { Text("+ Pridať aktivitu mimo plánu") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { a ->
                DropdownMenuItem(text = { Text("${a.icon} ${a.name}") }, onClick = {
                    open = false
                    onAdd(a.id)
                })
            }
        }
    }
}

@Composable
private fun ActivityCard(state: AppState, session: Session, item: SessionItem) {
    val j = state.journal
    val a = item.activity
    val entries = j.sessionEntries(session.id).filter { it.activityId == a.id }
    // minulý tréning tej istej šablóny (napr. minulá Sila A), z neho sa berie aj predvyplnená séria
    val prev = j.previousSameTraining(a.id, session)

    var info by remember { mutableStateOf(false) }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text("${a.icon} ${a.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                IconButton(onClick = { info = true }, modifier = Modifier.size(32.dp)) {
                    Text("ⓘ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (item.target.isNotEmpty()) Muted(item.target)
        }
        if (item.note.isNotEmpty()) Muted(item.note)
        if (prev != null) {
            val (ps, pe) = prev
            val txt = pe.joinToString(", ") { if (a.kind == Kind.STRENGTH) setText(it, a) else cardioText(it) }
            Muted("Minule (${fmtDateShort(j.sessionDate(ps))}): $txt")
        }
        when (a.kind) {
            Kind.STRENGTH -> StrengthLog(state, session, a, item.target, entries, prev?.second.orEmpty())
            Kind.CARDIO, Kind.FUN -> CardioLog(state, session, a, entries)
        }
    }
    if (info) ActivityInfoDialog(state, a, onDismiss = { info = false })
}

/** Popis a prírastok váhy aktivity počas tréningu; úpravy sa uložia rovno do aktivity. */
@Composable
private fun ActivityInfoDialog(state: AppState, a: Activity, onDismiss: () -> Unit) {
    var description by remember(a.id) { mutableStateOf(a.description) }
    var increment by remember(a.id) { mutableStateOf(fmtField(a.increment)) }
    val weighted = a.kind == Kind.STRENGTH && a.repUnit == RepUnit.REPS
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${a.icon} ${a.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Popis") },
                    placeholder = { Text("Technika, na čo si dať pozor…") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (weighted) {
                    NumberField(
                        increment, { increment = it }, "Prírastok váhy", "kg", Modifier.fillMaxWidth(),
                        hint = "O koľko kg pridať pri progrese",
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val inc = if (weighted) parseNum(increment) ?: 0.0 else a.increment
                if (inc.isNaN() || inc < 0) {
                    state.toast("Neplatný prírastok")
                } else {
                    state.launch { saveActivity(a.copy(description = description.trim(), increment = inc)) }
                    onDismiss()
                }
            }) { Text("Uložiť") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Zrušiť") } },
    )
}

@Composable
private fun StrengthLog(
    state: AppState,
    session: Session,
    a: Activity,
    target: String,
    entries: List<Entry>,
    prevEntries: List<Entry>,
) {
    val sg = suggest(a, prevEntries, target)
    if (!sg?.text.isNullOrEmpty()) {
        Text(sg!!.text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
    if (entries.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entries.forEachIndexed { i, e ->
                Chip("${i + 1}. ${setText(e, a)}") { state.launch { deleteEntry(e.id) } }
            }
        }
    }
    // predvyplnenie: posledná zapísaná séria, pred prvou sériou najlepšia séria z minula (prekonaj ju)
    val best = bestSet(prevEntries)
    if (entries.isEmpty() && best != null) Muted("Minule najlepšie: ${setText(best, a)} – vyrovnaj alebo prekonaj")
    val fill = entries.lastOrNull() ?: best
    var weight by remember(a.id, entries.size) { mutableStateOf(fmtField(if (fill != null) fill.weight else sg?.weight)) }
    var reps by remember(a.id, entries.size) { mutableStateOf(fmtField(fill?.reps ?: sg?.reps)) }
    val seconds = a.repUnit == RepUnit.SECONDS
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberField(weight, { weight = it }, "Váha", "kg", Modifier.weight(1f))
        NumberField(reps, { reps = it }, if (seconds) "Čas" else "Opakovania", if (seconds) "s" else "opak.", Modifier.weight(1f), decimal = false)
        Button(onClick = {
            val w = parseNum(weight)
            val r = parseNum(reps)
            if (r == null || r.isNaN() || r <= 0 || (w != null && (w.isNaN() || w < 0))) {
                state.toast(if (seconds) "Zadaj sekundy" else "Zadaj počet opakovaní")
            } else {
                state.launch { addEntry(Entry(sessionId = session.id, activityId = a.id, weight = w?.takeIf { it > 0 }, reps = r)) }
            }
        }) { Text("+ Séria") }
    }
}

@Composable
private fun CardioLog(state: AppState, session: Session, a: Activity, entries: List<Entry>) {
    if (entries.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entries.forEach { e -> Chip(cardioText(e)) { state.launch { deleteEntry(e.id) } } }
        }
    }
    val cardio = a.kind == Kind.CARDIO
    var dur by remember(a.id, entries.size) { mutableStateOf("") }
    var dist by remember(a.id, entries.size) { mutableStateOf("") }
    var rpe by remember(a.id, entries.size) { mutableStateOf("") }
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
            else -> state.launch {
                addEntry(Entry(sessionId = session.id, activityId = a.id, durationMin = d, distanceKm = k?.takeIf { it > 0 }, rpe = r))
            }
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("+ Zapísať") }
}

private fun fmtField(x: Double?): String = if (x == null) "" else fmtNum(x, 2)
