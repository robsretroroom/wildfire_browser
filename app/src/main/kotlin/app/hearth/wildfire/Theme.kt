package app.hearth.wildfire

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Hearth's palette, the same colours as in Hearth, Cauldron and Ember. */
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
    Color(0xFFFFA24D), Color(0xFFF2D14B), Color(0xFFA6E05A), Color(0xFF4DD6E8), Color(0xFFC8CDD6), Color(0xFFFF4D1C),
)

fun palette(mode: ThemeMode, accent: Int): Pal {
    val base = accentColors[accent.coerceIn(0, accentColors.size - 1)]
    return when (mode) {
        ThemeMode.LIGHT -> Pal(
            Color(0xFFF4F1EA), Color(0xFFFFFFFF), Color(0xFFDDD8CB), Color(0xFF1B1C1F), Color(0xFF5E6168),
            lerp(base, Color.Black, 0.22f), Color(0xFF1B1409), false, Color(0xFFE9E5DA), Color(0xFFDDD8CB),
        )
        ThemeMode.AMOLED -> Pal(
            Color(0xFF000000), Color(0xFF0B0C0E), Color(0xFF16181C), Color(0xFFF2F3F5), Color(0xFF8D919A),
            base, Color(0xFF1B1409), true, Color(0xFF16181C), Color(0xFF16181C),
        )
        ThemeMode.DARK -> Pal(
            Color(0xFF14161B), Color(0xFF1D2026), Color(0xFF2A2E36), Color(0xFFF2F3F5), Color(0xFF9AA0AA),
            base, Color(0xFF1B1409), true, Color(0xFF2A2E36), Color(0xFF2A2E36),
        )
    }
}

val LocalPal = staticCompositionLocalOf { palette(ThemeMode.DARK, 0) }

/** Hearth's coral, used by the logo. */
val Coral = Color(0xFFFF7A45)
/** The green of the shield badge. */
val ShieldGreen = Color(0xFF6FD08C)

/** The style of Android's start screen that goes with [pal]: the same three as Firelight's (Pal.fire). */
fun startTheme(pal: Pal): Int = when {
    !pal.dark -> R.style.Wildfire_Light
    pal.bg == Color.Black -> R.style.Wildfire_Amoled
    else -> R.style.Wildfire
}
