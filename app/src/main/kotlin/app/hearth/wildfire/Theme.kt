package app.hearth.wildfire

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.hearth.wildfire.firelight.FireMode
import app.hearth.wildfire.firelight.FireTheme
import app.hearth.wildfire.firelight.fireAccent
import app.hearth.wildfire.firelight.firePal

/** The colours a screen of Wildfire's own parts reads. They are the kit's ([palette], and [app.hearth.wildfire.firelight.wildfire.lit]). */
data class Pal(
    val bg: Color, val surface: Color, val surface2: Color,
    val text: Color, val sub: Color,
    val accent: Color, val onAccent: Color, val dark: Boolean,
    val btn: Color,
    /** Thin borders. */
    val line: Color,
)

enum class ThemeMode { LIGHT, DARK, AMOLED }

/** The themes with their lines, the kit's, in the order of every app; the last follows Android's dark mode. */
val themeNames = FireTheme.entries.map { it.word }
val themeSubs = FireTheme.entries.map { it.sub }
/** The accent is saved by its position: a new one only ever goes at the end. Flare makes everything around it grey (Firelight kit). */
val accentNames = listOf("Amber", "Mint", "Blue", "Violet", "Pink", "Red", "Orange", "Yellow", "Lime", "Cyan", "Grey", "Flare")
val accentColors = listOf(
    Color(0xFFFFB454), Color(0xFF7CE0C3), Color(0xFF6AA9FF), Color(0xFFA58BFF), Color(0xFFFF7EB6), Color(0xFFFF6B6B),
    Color(0xFFFFA24D), Color(0xFFF2D14B), Color(0xFFA6E05A), Color(0xFF4DD6E8), Color(0xFFC8CDD6), Color(0xFFFF7A1F),
)

/** The colours of a theme with one of Wildfire's own accents: the kit's, which makes the accent darker on Light. A colour that Hearth sent never comes here: it is darkened already. */
fun palette(mode: ThemeMode, accent: Int): Pal {
    val base = accentColors[accent.coerceIn(0, accentColors.size - 1)]
    val m = when (mode) { ThemeMode.LIGHT -> FireMode.Light; ThemeMode.DARK -> FireMode.Dark; ThemeMode.AMOLED -> FireMode.Amoled }
    val own = fireAccent(m, base)
    val fire = firePal(m, own)
    return Pal(fire.bg, fire.solid, fire.solid, fire.text, fire.sub, own, fire.onAccent, mode != ThemeMode.LIGHT, fire.glass, fire.line)
}

val LocalPal = staticCompositionLocalOf { palette(ThemeMode.DARK, 0) }

/** The style of Android's start screen that goes with [pal]: the same three as Firelight's (Pal.fire). */
fun startTheme(pal: Pal): Int = when {
    !pal.dark -> R.style.Wildfire_Light
    pal.bg == Color.Black -> R.style.Wildfire_Amoled
    else -> R.style.Wildfire
}
