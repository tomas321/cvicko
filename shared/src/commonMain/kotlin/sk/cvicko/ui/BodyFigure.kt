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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import sk.cvicko.data.SettingKeys
import sk.cvicko.domain.MuscleCoverage

private fun shapePath(s: BodyShape, scale: Float, dx: Float): Path {
    val rect = Rect(Offset(dx + s.left * scale, s.top * scale), Size((s.right - s.left) * scale, (s.bottom - s.top) * scale))
    return Path().apply {
        if (s.oval) {
            addOval(rect)
        } else {
            val r = minOf(rect.width, rect.height) * 0.3f
            addRoundRect(RoundRect(rect, CornerRadius(r, r)))
        }
    }
}

/** Plocha partie; [burns] = červené bodky ako popáleniny (partia precvičená trochu veľa). */
private fun DrawScope.shape(s: BodyShape, color: Color, scale: Float, dx: Float, burns: Boolean = false) {
    val path = shapePath(s, scale, dx)
    drawPath(path, color)
    if (burns) clipPath(path) { burnDots(path.getBounds(), scale) }
}

/**
 * Nepravidelne rozhádzané červené bodky rôznej veľkosti s jemným okrajom.
 * Rozmiestnenie je pevné (mriežka s posunom podľa polohy), takže sa pri prekreslení nehýbe.
 */
private fun DrawScope.burnDots(area: Rect, scale: Float) {
    val step = 5.5f * scale
    var row = 0
    var y = area.top + step / 2
    while (y < area.bottom) {
        var col = 0
        var x = area.left + step / 2 + if (row % 2 == 1) step / 2 else 0f
        while (x < area.right) {
            val h = ((row * 7 + col * 13) % 10) / 10f // 0.0–0.9, pseudonáhodne
            val c = Offset(x + (h - 0.45f) * step * 0.5f, y + (0.45f - h) * step * 0.4f)
            val r = step * (0.16f + 0.12f * h)
            drawCircle(MuscleTooMuch.copy(alpha = 0.35f), r * 1.6f, c)
            drawCircle(MuscleTooMuch, r, c)
            x += step
            col++
        }
        y += step
        row++
    }
}

/**
 * Postava spredu a zozadu; precvičené partie sú vyplnené zelenou.
 * Pri aktivite „Celé telo“ sa jemne zafarbia aj ostatné partie.
 * [weekly] (týždenný report): podľa počtu aktivít na partiu – 1–2 zelená, 3 zelená s červenými bodkami, 4+ červená.
 */
@Composable
fun BodyFigure(coverage: MuscleCoverage, modifier: Modifier = Modifier, weekly: Boolean = false) {
    val outline = MaterialTheme.colorScheme.surfaceVariant
    val idle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val trained = MuscleGood
    val light = MuscleGood.copy(alpha = 0.25f)
    val gap = 24f
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth(0.75f).aspectRatio((2 * BODY_W + gap) / BODY_H)) {
            val scale = minOf(size.width / (2 * BODY_W + gap), size.height / BODY_H)
            val offsetX = (size.width - (2 * BODY_W + gap) * scale) / 2
            listOf(BODY_FRONT, BODY_BACK).forEachIndexed { i, regions ->
                val dx = offsetX + i * (BODY_W + gap) * scale
                BODY_OUTLINE.forEach { shape(it, outline, scale, dx) }
                regions.forEach { r ->
                    val level = r.muscle?.let { coverage.level(it) } ?: 0
                    val color = when {
                        level >= 3 && weekly -> MuscleTooMuch
                        level > 0 -> trained
                        coverage.fullBody.isNotEmpty() -> light
                        else -> idle
                    }
                    shape(r, color, scale, dx, burns = weekly && level == 2)
                }
            }
        }
        Row(Modifier.fillMaxWidth(0.75f)) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Muted("Spredu") }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Muted("Zozadu") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (weekly) {
                LegendDot(trained, "1–2×")
                LegendDot(trained, "3×", burns = true)
                LegendDot(MuscleTooMuch, "4× a viac")
            } else {
                LegendDot(trained, "precvičené")
            }
            if (coverage.fullBody.isNotEmpty()) LegendDot(light, "celé telo")
            LegendDot(idle, "bez tréningu")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, burns: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (burns) {
            Canvas(Modifier.size(10.dp)) {
                val path = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(3.dp.toPx()))) }
                drawPath(path, color)
                clipPath(path) { burnDots(size.toRect(), size.width / 11f) }
            }
        } else {
            Box(Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        }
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
