package sk.cvicko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import sk.cvicko.domain.ChangelogRelease
import sk.cvicko.domain.fmtDate

/** Nadpisy sekcií Keep a Changelog po slovensky; text položiek ostáva taký, ako je v CHANGELOG.md. */
private val SECTION_TITLES = mapOf(
    "Added" to "Nové",
    "Changed" to "Zmenené",
    "Fixed" to "Opravené",
    "Removed" to "Odstránené",
    "Deprecated" to "Zastarané",
    "Security" to "Bezpečnosť",
)

private val SECTION_RE = Regex("""^###\s+(.+)$""", RegexOption.MULTILINE)

/** Popup „Čo je nové“ po aktualizácii appky: sekcie CHANGELOG.md od naposledy videnej verzie, najnovšia prvá. */
@Composable
fun WhatsNewDialog(releases: List<ChangelogRelease>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Čo je nové") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                releases.forEach { r ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Verzia ${r.version}", style = MaterialTheme.typography.titleMedium)
                        r.date?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull()?.let { Muted(fmtDate(it)) } }
                        MarkdownText(SECTION_RE.replace(r.body) { m -> "### " + (SECTION_TITLES[m.groupValues[1].trim()] ?: m.groupValues[1]) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Rozumiem") } },
    )
}
