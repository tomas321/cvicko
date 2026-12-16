package sk.cvicko.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import sk.cvicko.data.SettingKeys
import sk.cvicko.domain.MuscleCoverage
import sk.cvicko.domain.Status

private fun DrawScope.shape(s: BodyShape, color: Color, scale: Float, dx: Float) {
    val topLeft = Offset(dx + s.left * scale, s.top * scale)
    val size = Size((s.right - s.left) * scale, (s.bottom - s.top) * scale)
    if (s.oval) {
        drawOval(color, topLeft, size)
    } else {
        val r = minOf(size.width, size.height) * 0.3f
        drawRoundRect(color, topLeft, size, CornerRadius(r, r))
    }
}

/**
 * Postava spredu a zozadu; precvičené partie sú vyplnené farbou témy.
 * Pri aktivite „Celé telo“ sa jemne zafarbia aj ostatné partie.
 * [semaphore] (týždenný report): farba podľa počtu aktivít na partiu – 1 zelená, 2 oranžová, 3+ červená.
 */
@Composable
fun BodyFigure(coverage: MuscleCoverage, modifier: Modifier = Modifier, semaphore: Boolean = false) {
    val outline = MaterialTheme.colorScheme.surfaceVariant
    val idle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val trained = MaterialTheme.colorScheme.primary
    val light = trained.copy(alpha = 0.30f)
    val gap = 24f
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth(0.75f).aspectRatio((2 * BODY_W + gap) / BODY_H)) {
            val scale = minOf(size.width / (2 * BODY_W + gap), size.height / BODY_H)
            val offsetX = (size.width - (2 * BODY_W + gap) * scale) / 2
            listOf(BODY_FRONT, BODY_BACK).forEachIndexed { i, regions ->
                val dx = offsetX + i * (BODY_W + gap) * scale
                BODY_OUTLINE.forEach { shape(it, outline, scale, dx) }
                regions.forEach { r ->
                    val load = r.muscle?.let { coverage.load(it) }
                    val color = when {
                        load != null && semaphore -> load.color()
                        load != null -> trained
                        coverage.fullBody.isNotEmpty() -> light
                        else -> idle
                    }
                    shape(r, color, scale, dx)
                }
            }
        }
        Row(Modifier.fillMaxWidth(0.75f)) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Muted("Spredu") }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Muted("Zozadu") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (semaphore) {
                LegendDot(Status.GREEN.color(), "1 aktivita")
                LegendDot(Status.ORANGE.color(), "2")
                LegendDot(Status.RED.color(), "3 a viac")
            } else {
                LegendDot(trained, "precvičené")
            }
            if (coverage.fullBody.isNotEmpty()) LegendDot(light, "celé telo")
            LegendDot(idle, "bez tréningu")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Postava a krátky text o tom, ktoré partie sa precvičili. */
@Composable
fun MuscleCoverageView(coverage: MuscleCoverage, counts: Boolean = true) {
    BodyFigure(coverage, Modifier.fillMaxWidth())
    coverage.summary(counts).forEach { Muted(it) }
}

/**
 * Voliteľné zobrazenie partií pri silovom tréningu: skryté, kým si ho používateľ nezapne.
 * Voľba sa pamätá v nastaveniach pre všetky tréningy. Bez silových aktivít s partiami sa neukáže nič.
 */
@Composable
fun MuscleCoverageToggle(
    state: AppState,
    coverage: MuscleCoverage,
    counts: Boolean = true,
    available: Boolean = !coverage.isEmpty,
) {
    if (!available) return
    val shown = state.settings[SettingKeys.SHOW_MUSCLES] == "1"
    Column {
        TextButton(onClick = {
            state.launch { setSetting(SettingKeys.SHOW_MUSCLES, if (shown) "0" else "1") }
        }) { Text(if (shown) "▾ Skryť partie svalov" else "▸ Partie svalov") }
        if (shown) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { MuscleCoverageView(coverage, counts) }
        }
    }
}
