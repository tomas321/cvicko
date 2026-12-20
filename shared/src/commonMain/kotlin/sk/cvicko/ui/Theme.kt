package sk.cvicko.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import sk.cvicko.domain.Status

/** Akcentová limetková farba zo zadania. */
val Lime = Color(0xFFC6F432)
private val LimeDark = Color(0xFF4F6B00)

val StatusGreen = Color(0xFF2EB85C)
val StatusOrange = Color(0xFFF2994A)
val StatusRed = Color(0xFFE5484D)

/** Precvičená partia na postave: zelená = vyvážene (1–2 aktivity za týždeň). */
val MuscleGood = Color(0xFF22C55E)

/**
 * Partia v týždennom reporte (4 a viac aktivít): červená = priveľa. Pri 3 aktivitách je partia
 * zelená s červenými bodkami ako „popáleniny“ (trochu veľa), pozri [sk.cvicko.domain.MuscleCoverage.level].
 */
val MuscleTooMuch = Color(0xFFE5484D)

fun Status.color(): Color = when (this) {
    Status.GREEN -> StatusGreen
    Status.ORANGE -> StatusOrange
    Status.RED -> StatusRed
}

private val Dark = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF1A2400),
    primaryContainer = Color(0xFF3A4D00),
    onPrimaryContainer = Lime,
    secondary = Lime,
    background = Color(0xFF0F1110),
    surface = Color(0xFF0F1110),
    surfaceContainer = Color(0xFF1A1D1B),
    surfaceContainerHigh = Color(0xFF222623),
)

private val Light = lightColorScheme(
    primary = LimeDark,
    onPrimary = Color.White,
    primaryContainer = Lime,
    onPrimaryContainer = Color(0xFF1A2400),
    secondary = LimeDark,
)

/** Tmavá aj svetlá téma podľa systému. */
@Composable
fun CvickoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
