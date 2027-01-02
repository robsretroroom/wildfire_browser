package app.hearth.wildfire.firelight

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animate as run

// Firelight kit: the scroll bar over a web page, in place of the engine's own (only Wildfire). Same file in every app, see FireSpec.kt. Lists of the apps have none: there the soft edges say that more follows.

object FireScrollBarSpec {
    val WIDE = 4.dp
    /** From the page's right edge. */
    val EDGE = 6.dp
    /** From the upper and the lower edge of the part of the page one sees: the radius of its corners. */
    val ENDS = 20.dp
    /** However long the page is. */
    val LEAST = 40.dp
    val GLOW = 8.dp
    /** So long it stays after the last movement, and so long it takes to go. */
    const val STAY_MS = 800L
    const val FADE_MS = 300
    /** A page that gets longer: the bar gets shorter within this time. */
    const val LENGTH_MS = 200
}

/**
 * What the bar shows, one for each tab. The app calls [moved] with every movement of the page, and [length] with what the page says about its height, both in one unit (the page's own, times its zoom).
 * [gone] for a new page: nothing is known about it yet.
 */
class FireScrollBarState {
    internal var at by mutableFloatStateOf(0f)
    internal var seen by mutableFloatStateOf(0f)
    internal var whole by mutableFloatStateOf(0f)
    /** Counts the movements: each one shows the bar anew. */
    internal var moves by mutableIntStateOf(0)

    /** The page stands [at] from its top, and one sees [seen] of it. */
    fun moved(at: Float, seen: Float) { val other = at != this.at; this.at = at; this.seen = seen; if (other) moves++ }
    /** The whole page is so high. A page that only grows doesn't show the bar. */
    fun length(whole: Float) { this.whole = whole }
    fun gone() { at = 0f; whole = 0f; moves = 0 }
}

/** Where the bar begins and how long it is, on a way of [way]; null where the whole page is in view, or its height isn't known. All but [seen], [whole] and [at] in pixels. */
internal fun fireScrollBar(at: Float, seen: Float, whole: Float, way: Float, least: Float): Pair<Float, Float>? {
    if (seen <= 0f || whole <= seen + 1f || way <= 0f) return null
    val long = (way * seen / whole).coerceIn(minOf(least, way), way)
    return (way - long) * (at / (whole - seen)).coerceIn(0f, 1f) to long
}

/**
 * The bar, over the part of the page one sees: give it exactly that place. It only shows where one is: no touch, no focus. There at once when the page moves; 0.8 seconds after the last movement it goes.
 */
@Composable
fun FireScrollBar(state: FireScrollBarState, pal: FirePal, modifier: Modifier = Modifier, animate: Boolean = true) {
    var shown by remember(state) { mutableFloatStateOf(0f) }
    var whole by remember(state) { mutableFloatStateOf(state.whole) }
    LaunchedEffect(state, state.moves) {
        if (state.moves == 0) { shown = 0f; return@LaunchedEffect }
        shown = 1f
        delay(FireScrollBarSpec.STAY_MS)
        if (animate) run(1f, 0f, animationSpec = tween(FireScrollBarSpec.FADE_MS, easing = LinearEasing)) { v, _ -> shown = v } else shown = 0f
    }
    LaunchedEffect(state, state.whole) {
        // it is known for the first time, or nobody sees it: at once
        if (!animate || whole <= 0f || state.whole <= 0f || shown == 0f) whole = state.whole
        else run(whole, state.whole, animationSpec = tween(FireScrollBarSpec.LENGTH_MS)) { v, _ -> whole = v }
    }
    Canvas(modifier.fillMaxSize()) {
        if (shown <= 0f) return@Canvas
        val ends = FireScrollBarSpec.ENDS.toPx()
        val (from, long) = fireScrollBar(state.at, state.seen, whole, size.height - ends * 2, FireScrollBarSpec.LEAST.toPx()) ?: return@Canvas
        val wide = FireScrollBarSpec.WIDE.toPx()
        val left = size.width - FireScrollBarSpec.EDGE.toPx() - wide
        val top = ends + from
        fun bar(out: Float, c: Color) = drawRoundRect(c, Offset(left - out, top - out), Size(wide + out * 2, long + out * 2), CornerRadius(wide / 2 + out))
        // the glow in a few soft steps, then a thin dark line, so it shows on a white page as on a black one
        val steps = 6
        for (i in steps downTo 1) bar(FireScrollBarSpec.GLOW.toPx() * i / steps, pal.accent.copy(alpha = 0.07f * shown))
        bar(1.dp.toPx(), Color.Black.copy(alpha = 0.28f * shown))
        bar(0f, pal.accent.copy(alpha = shown))
    }
}
