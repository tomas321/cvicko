package sk.cvicko.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import sk.cvicko.domain.fmtDateShort
import sk.cvicko.domain.fmtNum

data class ChartPoint(val date: LocalDate, val value: Double)

/** Jednoduchý čiarový graf v čase (Compose Canvas, bez knižnice). */
@Composable
fun LineChart(points: List<ChartPoint>, unit: String, color: Color = MaterialTheme.colorScheme.primary) {
    if (points.isEmpty()) {
        Muted("Zatiaľ bez dát")
        return
    }
    val sorted = points.sortedBy { it.date }
    var min = sorted.minOf { it.value }
    var max = sorted.maxOf { it.value }
    if (min == max) {
        min -= 1
        max += 1
    }
    val pad = (max - min) * 0.12
    min -= pad
    max += pad
    val t0 = sorted.first().date.toEpochDays().toDouble()
    val span = sorted.last().date.toEpochDays().toDouble() - t0
    val grid = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Muted(fmtNum(max, if (max >= 100) 0 else 1))
            Spacer(Modifier.weight(1f))
        }
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val w = size.width
            val h = size.height
            fun x(p: ChartPoint) = if (span > 0) ((p.date.toEpochDays() - t0) / span * w).toFloat() else w / 2
            fun y(v: Double) = ((1 - (v - min) / (max - min)) * h).toFloat()
            listOf(0f, 0.5f, 1f).forEach { f ->
                drawLine(grid, Offset(0f, f * h), Offset(w, f * h), strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            val path = Path()
            sorted.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p), y(p.value)) else path.lineTo(x(p), y(p.value)) }
            drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            if (sorted.size <= 60) sorted.forEach { p -> drawCircle(color, 3.5.dp.toPx(), Offset(x(p), y(p.value))) }
        }
        Row(Modifier.fillMaxWidth()) {
            Muted(fmtNum(min, if (min >= 100) 0 else 1))
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Muted(fmtDateShort(sorted.first().date))
            Spacer(Modifier.weight(1f))
            Muted(fmtDateShort(sorted.last().date))
        }
        val last = sorted.last()
        val diff = last.value - sorted.first().value
        Row {
            Text("Posledné: ", style = MaterialTheme.typography.bodySmall)
            Text("${fmtNum(last.value)} $unit", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            if (sorted.size > 1) {
                Muted("  (${if (diff > 0) "+" else if (diff < 0) "−" else "±"}${fmtNum(kotlin.math.abs(diff))} $unit od začiatku)")
            }
        }
    }
}
