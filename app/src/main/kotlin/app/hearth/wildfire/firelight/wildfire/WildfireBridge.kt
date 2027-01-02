package app.hearth.wildfire.firelight.wildfire

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.FireFlare
import app.hearth.wildfire.firelight.FireFlareLight
import app.hearth.wildfire.firelight.FireFocusKind
import app.hearth.wildfire.firelight.FireMode
import app.hearth.wildfire.firelight.FirePal
import app.hearth.wildfire.firelight.LocalFireBand
import app.hearth.wildfire.firelight.fireFocus
import app.hearth.wildfire.firelight.fireGlass
import app.hearth.wildfire.firelight.firePal
import app.hearth.wildfire.firelight.fireSolid
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.hearth.wildfire.firelight.fireFocusFill
import app.hearth.wildfire.firelight.fireFocusShare
import app.hearth.wildfire.firelight.fireMix
import app.hearth.wildfire.Pal
import app.hearth.wildfire.LocalPal

/*
 * The bridge from Wildfire's own drawing parts to Firelight.
 *
 * Wildfire's screens are drawn by its own small kit: Kit.kt (FocusBox, HButton, SettingRow, Toggle, HintKey, HintBar). Those parts decide focus (focus requesters, onFocus,
 * long press, where focus goes) and that stays exactly as it is. Only what they draw moves to Firelight, through this
 * file:
 *
 *  1. Wrap the app's root once in [ProvideFire]: it gives every screen the Firelight palette ([LocalFire]) and type.
 *  2. In the app's own parts, replace the drawing (background, border, shadow, the focus ring) by [fireItem] and the
 *     text colours by [onItem] / [onItemSub]. Keep every focus and click modifier where it is, in the same order.
 *  3. Whole screens are drawn with the layouts of the kit and of WildfireFire.kt. All of them have moved.
 */

/** The Firelight palette for Wildfire's palette: its theme picks Dark, Light or AMOLED, and its accent tints the glow. */
fun Pal.fire(): FirePal = firePal(
    when {
        !dark -> FireMode.Light
        bg == Color.Black -> FireMode.Amoled
        else -> FireMode.Dark
    },
    accent,
)

/** The Firelight palette of the screen being drawn. */
val LocalFire = staticCompositionLocalOf { firePal(FireMode.Dark) }

/**
 * Wildfire's own palette in Firelight's colours, so every screen that still reads [LocalPal] already draws with them:
 * the background, glass for buttons, solid for panels and dialogs, Firelight's text, edge and accent.
 */
fun Pal.lit(fire: FirePal): Pal = copy(
    bg = fire.bg,
    surface = fire.solid,
    surface2 = fire.solid,
    text = fire.text,
    sub = fire.sub,
    accent = fire.accent,
    onAccent = fire.onAccent,
    btn = fire.glass,
    line = fire.line,
)

/**
 * The palette inside a focused item: its text and second line in the dark colours on the cream of focus, fading with
 * the fill ([share] from 0, not focused, to 1). Everything inside a FocusBox reads it from [LocalPal], so a row that
 * draws with the app's normal colours stays readable when focused (Hearth: Pal.onFocus()).
 */
fun Pal.onFocus(fire: FirePal, share: Float): Pal = if (share <= 0f) this else copy(
    text = fireMix(text, fire.onFocus, share),
    sub = fireMix(sub, fire.onFocusSub, share),
    accent = fireMix(accent, fire.onFocusAccent, share),
    btn = fireMix(btn, fire.onFocus.copy(alpha = 0.10f), share),
)

/** Gives [content] the Firelight palette of [pal], Wildfire's palette in Firelight's colours and Firelight's type (Fraunces for titles). */
@Composable
fun ProvideFire(pal: Pal = LocalPal.current, content: @Composable () -> Unit) {
    val fire = pal.fire()
    CompositionLocalProvider(LocalFire provides fire, LocalPal provides pal.lit(fire), LocalFireBand provides false, app.hearth.wildfire.LocalOverTime provides androidx.compose.runtime.remember { app.hearth.wildfire.OverTime() }) { WildfireFireType(content) }
}

/**
 * Whether the item around is focused. A FocusBox drawn "plain" draws nothing itself and provides this, so the kit
 * part inside draws the focus instead (Hearth: LocalItemFocused). Two focus looks are never drawn on top of each other.
 */
val LocalItemFocused = staticCompositionLocalOf { false }

/** What an item sits on when it is not focused. */
enum class FireSurface { Glass, Solid, None }

/**
 * Firelight's drawing of one focusable item, in place of the app's own background, border, shadow and ring: the focus
 * glow ([FireFocusKind.Grow] for tiles and cards, [FireFocusKind.Dense] for rows, keys, tabs and buttons), the cream
 * fill when [focused], and glass, solid or nothing otherwise. It draws only; it never takes or moves focus.
 */
@Composable
fun Modifier.fireItem(
    focused: Boolean,
    kind: FireFocusKind = FireFocusKind.Dense,
    radius: Dp = 12.dp,
    surface: FireSurface = FireSurface.Glass,
    animate: Boolean = true,
): Modifier {
    val pal = LocalFire.current
    val shape = RoundedCornerShape(radius)
    return this
        .fireFocus(focused, kind, radius, pal, animate)
        .clip(shape)
        .fireFocusFill(focused, pal, shape, animate, surface.rest(pal, shape))
}

/** What an item sits on while it has no focus. */
private fun FireSurface.rest(pal: FirePal, shape: Shape): Modifier = when (this) {
    FireSurface.Glass -> Modifier.fireGlass(pal, shape)
    FireSurface.Solid -> Modifier.fireSolid(pal, shape)
    FireSurface.None -> Modifier
}

/**
 * [fireItem] for an item of any rounded [shape] (a pill, a circle, a card): the focus follows the shape's corners.
 * [rest] is what it sits on without focus, when it is not one of the [FireSurface]s (an accent fill).
 */
fun Modifier.fireItem(
    focused: Boolean,
    shape: Shape,
    kind: FireFocusKind = FireFocusKind.Dense,
    surface: FireSurface = FireSurface.Glass,
    animate: Boolean = true,
    rest: Modifier? = null,
): Modifier = composed {
    val pal = LocalFire.current
    val density = LocalDensity.current
    var size by remember { mutableStateOf(Size.Zero) }
    val corner = with(density) { ((shape as? CornerBasedShape)?.topStart?.toPx(size, density) ?: 0f).toDp() }
    val under = rest ?: surface.rest(pal, shape)
    this
        .onSizeChanged { size = Size(it.width.toFloat(), it.height.toFloat()) }
        .fireFocus(focused, kind, corner, pal, animate)
        .clip(shape)
        .fireFocusFill(focused, pal, shape, animate, under)
}

/** How far an item is into its focus, for colours that fade with it: [fireFocusShare] of the app's own animations setting. */
@Composable
fun itemShare(focused: Boolean, animate: Boolean): Float = fireFocusShare(focused, animate)

/** The text colour on an item drawn by [fireItem]. */
@Composable
fun onItem(focused: Boolean): Color = LocalFire.current.let { if (focused) it.onFocus else it.text }

/** The colour of a second line on an item drawn by [fireItem]. */
@Composable
fun onItemSub(focused: Boolean): Color = LocalFire.current.let { if (focused) it.onFocusSub else it.sub }

/**
 * [color] as a text on [on], still readable: moved towards [text], the normal text colour there, only as far as it takes
 * to reach a contrast of 4.5 to 1. Some accents (mint, lime, cyan, yellow) are too light for the cream of focus or for Light.
 */
fun readable(color: Color, on: Color, text: Color): Color {
    fun contrast(c: Color): Float { val a = c.luminance() + 0.05f; val b = on.luminance() + 0.05f; return maxOf(a, b) / minOf(a, b) }
    for (i in 0..9) { val c = fireMix(color, text, i / 10f); if (contrast(c) >= 4.5f) return c }
    return text
}

/**
 * The tile and the letter in place of a missing icon, on the card whose colours [pal] has (Pal.onFocus on a focused one). In the
 * accent's tone; only with Flare, whose tone would be brown, a grey tile with an orange letter: light on a dark card, dark on a light one.
 */
fun letterTile(pal: Pal, fire: FirePal): Pair<Color, Color> = when {
    !fire.neutral -> pal.accent.copy(alpha = 0.22f) to pal.text
    pal.text.luminance() > 0.2f -> Color(0xFFDEDDDA) to FireFlareLight
    else -> Color(0xFF2C2C2C) to FireFlare
}
