package sk.cvicko.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sk.cvicko.domain.Status

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
fun StatusDot(status: Status, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(status.color()))
}

/** Krúžok okolo ikonky v kalendári: plný = semafor, prerušovaný červený = vynechaný deň. */
@Composable
fun RingedIcon(icon: String, ring: Color?, dashed: Boolean = false, faded: Boolean = false, size: Dp = 30.dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        if (ring != null) {
            Canvas(Modifier.size(size)) {
                drawCircle(
                    color = ring,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 5f)) else null,
                    ),
                )
            }
        }
        Text(icon, modifier = Modifier.alpha(if (faded) 0.35f else 1f))
    }
}

/** Číselné pole s jednotkou (akceptuje čiarku). */
@Composable
fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    suffix: String,
    modifier: Modifier = Modifier,
    decimal: Boolean = true,
    hint: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        supportingText = hint?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

/** Kúsok zapísanej série so zmazaním. */
@Composable
fun Chip(text: String, onDelete: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(50))
            .padding(start = 10.dp, end = if (onDelete != null) 4.dp else 10.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        if (onDelete != null) {
            Text(
                "✕",
                modifier = Modifier.clip(CircleShape).clickable(onClick = onDelete).padding(horizontal = 8.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

val EMOJIS = listOf(
    "🏋️", "💪", "🧱", "🦘", "🏊", "🚴", "🏃", "🧗", "⛷️", "🏂", "🔁", "🧘",
    "🤸", "🥊", "🎾", "⚽", "🏀", "🚣", "🥾", "🛹", "⛹️", "🤾", "🏓", "❤️",
)

@Composable
fun EmojiPicker(selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EMOJIS.forEach { e ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (e == selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { onSelect(e) },
            ) { Text(e, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

/** Kompaktný výber ikony: tlačidlo s aktuálnou ikonou, mriežka sa otvorí v dialógu. */
@Composable
fun IconPickerButton(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) {
        Text(selected, style = MaterialTheme.typography.titleLarge)
        Text("  Zmeniť ikonu")
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Vyber ikonu") },
            text = {
                EmojiPicker(selected) {
                    onSelect(it)
                    open = false
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Zavrieť") } },
        )
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Späť") } },
    )
}

/** Jednoduchý Markdown: nadpisy #–###, odrážky, **tučné**, _kurzíva_. */
@Composable
fun MarkdownText(src: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (line in src.lines()) {
            val h = Regex("^(#{1,3})\\s+(.*)").find(line)
            val li = Regex("^\\s*[-*]\\s+(.*)").find(line)
            when {
                h != null -> Text(
                    inlineMd(h.groupValues[2]),
                    style = when (h.groupValues[1].length) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
                li != null -> Row {
                    Text("•  ")
                    Text(inlineMd(li.groupValues[1]))
                }
                line.isNotBlank() -> Text(inlineMd(line))
            }
        }
    }
}

private val INLINE_RE = Regex("""\*\*(.+?)\*\*|(^|[\s(])_(.+?)_(?=[\s).,]|$)""")

private fun inlineMd(s: String) = buildAnnotatedString {
    var i = 0
    for (m in INLINE_RE.findAll(s)) {
        append(s.substring(i, m.range.first))
        if (m.groupValues[1].isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
        } else {
            append(m.groupValues[2])
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        i = m.range.last + 1
    }
    append(s.substring(i))
}

@Composable
fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Muted(label)
        content()
    }
}
