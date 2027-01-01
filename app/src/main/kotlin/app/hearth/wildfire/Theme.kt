package app.hearth.wildfire

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.hearth.wildfire.firelight.FireMode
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

/** Hearth's theme choices, in Hearth's order; the last follows Android's dark mode. */
val themeNames = listOf("Light", "Dark", "AMOLED", "Follow system")
val themeSubs = listOf("Light background", "The default", "True black", "Switches with Android")
/** The accent is saved by its position: a new one only ever goes at the end. Flare makes everything around it grey (Firelight kit). */
val accentNames = listOf("Amber", "Mint", "Blue", "Violet", "Pink", "Red", "Orange", "Yellow", "Lime", "Cyan", "Grey", "Flare")
val accentColors = listOf(
    Color(0xFFFFB454), Color(0xFF7CE0C3), Color(0xFF6AA9FF), Color(0xFFA58BFF), Color(0xFFFF7EB6), Color(0xFFFF6B6B),
    Color(0xFFFFA24D), Color(0xFFF2D14B), Color(0xFFA6E05A), Color(0xFF4DD6E8), Color(0xFFC8CDD6), Color(0xFFFF7A1F),
)

/** The colours of a theme with an accent: the kit's. On Light the accent is darker, so it can be read there. */
fun palette(mode: ThemeMode, accent: Int): Pal {
    val base = accentColors[accent.coerceIn(0, accentColors.size - 1)]
    val own = if (mode == ThemeMode.LIGHT) lerp(base, Color.Black, 0.22f) else base
    val fire = firePal(when (mode) { ThemeMode.LIGHT -> FireMode.Light; ThemeMode.DARK -> FireMode.Dark; ThemeMode.AMOLED -> FireMode.Amoled }, own)
    return Pal(fire.bg, fire.solid, fire.solid, fire.text, fire.sub, own, fire.onAccent, mode != ThemeMode.LIGHT, fire.glass, fire.line)
}

val LocalPal = staticCompositionLocalOf { palette(ThemeMode.DARK, 0) }

/** The style of Android's start screen that goes with [pal]: the same three as Firelight's (Pal.fire). */
fun startTheme(pal: Pal): Int = when {
    !pal.dark -> R.style.Wildfire_Light
    pal.bg == Color.Black -> R.style.Wildfire_Amoled
    else -> R.style.Wildfire
}
