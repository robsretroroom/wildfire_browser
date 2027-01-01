package app.hearth.wildfire

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/** Said each time the bars are hidden by hand: nothing on the screen tells how to get them back. */
const val BARS_HIDDEN = "Bars hidden. Hold R3 to show them"

/**
 * Whether the bars are away: hidden by scrolling ([scrolled]), or by holding R3 ([byHand]). By hand they stay away over every page until
 * R3 is held again, but come back while something is [open] over the page (its hints are in the bar), and without a [controller],
 * as nobody could hold R3 then.
 */
fun areBarsAway(scrolled: Boolean, byHand: Boolean, open: Boolean, controller: Boolean) = scrolled || (byHand && !open && controller)

/**
 * When the bars go and come back: they follow what the player does, never how the page moves. So they also go at the end of a page, where it
 * stands still, and on one too short to scroll. The way of the finger, the right stick, the D-pad and the cursor at the edge is added up:
 * [enough] of it down and they go, as much up and they come back. What counts is the way since the last turn, so the speed doesn't
 * matter and a trembling finger turns nothing round.
 */
class BarsRule(private val enough: Float) {
    private var at = 0f
    private var low = 0f
    private var high = 0f
    /** The last way went up. */
    var up = false; private set

    /** [by] more of the way, down the page or (negative) up, while the bars are [away] or not. True: they go, false: they come back, null: they stay. */
    fun push(by: Float, away: Boolean): Boolean? {
        if (by == 0f) return null
        up = by < 0f
        at += by
        low = minOf(low, at); high = maxOf(high, at)
        val turn = if (!away && at - low >= enough) true else if (away && high - at >= enough) false else return null
        fresh()
        return turn
    }

    /** What was before counts no more. */
    fun fresh() { at = 0f; low = 0f; high = 0f }
}

/**
 * The way of one finger over the page. Nothing of it counts until it is clear that it goes up or down and not to the side, and until the engine
 * has said that the page doesn't use the finger itself, as a map or a game does. Then all of it counts. With a second finger it is a pinch.
 */
class FingerWay(private val slop: Float) {
    /** Which touch this is: an answer may come when the next one is already there. */
    var id = 0; private set
    private var x0 = 0f; private var y0 = 0f
    private var y = 0f
    private var clear = false
    private var lost = true
    private var ours = false
    private var waiting = 0f

    fun down(x: Float, y: Float) { id++; x0 = x; y0 = y; this.y = y; clear = false; lost = false; ours = false; waiting = 0f }

    /** A second finger, or the gesture was taken away. */
    fun lose() { lost = true; waiting = 0f }

    /** How much of the way counts now, down the page or (negative) up. */
    fun move(x: Float, y: Float): Float {
        if (lost) return 0f
        if (!clear) {
            val dx = kotlin.math.abs(x - x0); val dy = kotlin.math.abs(y - y0)
            if (maxOf(dx, dy) < slop) return 0f
            if (dx >= dy) { lose(); return 0f }
            clear = true
        }
        waiting += this.y - y
        this.y = y
        return count()
    }

    /** The engine's answer to touch [id]: the page uses it itself ([taken]) or not. */
    fun answer(id: Int, taken: Boolean): Float {
        if (id != this.id || lost) return 0f
        if (taken) { lose(); return 0f }
        ours = true
        return count()
    }

    private fun count(): Float { if (!ours) return 0f; val w = waiting; waiting = 0f; return w }
}

/**
 * Where the bars and the page stand. The page keeps its size: it reaches from the slim strip (on a phone the time) to the edge below, and the
 * bars slide over it. At the top of a page that would hide its beginning under the header, so the page can also stand lower, below it
 * ([down]); it glides under the header while the player scrolls, and only then.
 */
class BarsSlide {
    /** The bars slide over the page. Off where the page ends at the bars instead: with the find bar or the keyboard, or when the bars never go. */
    var on = false; private set
    /** How far the bars are gone: 0 they stand, 1 they are away. */
    var out by mutableFloatStateOf(0f)
    /** How far the page stands below the header: 1 all of it does, 0 its beginning lies under the header. */
    var down by mutableFloatStateOf(1f)
    /** The page is on its way down to below the header. */
    private var settling = false

    // the screen in pixels: where the page begins with the bars away, how much further down the header reaches, how much higher than the edge the lower bar is
    var unit = 1f; private set
    var top = 0f; private set
    private var header = 0f
    private var bar = 0f
    private var end = 0f
    /** How often the page was laid out, for the tests. */
    internal var laidOut = 0; private set

    fun measured(unit: Float, top: Int, header: Int, bar: Int, end: Int) {
        this.unit = unit; this.top = top.toFloat(); this.header = header.toFloat(); this.bar = bar.toFloat(); this.end = end.toFloat(); laidOut++
    }

    /** What is seen of the page, from the top of the screen. */
    val seenTop: Float get() = top + header * (1f - out)
    val seenEnd: Float get() = end - bar * (1f - out)
    /** Where the page view stands. */
    val pageTop: Float get() = top + header * down
    /** How much of the page the bars can cover together, for the engine. */
    val most: Int get() = (header + bar).roundToInt()
    /** How much at its lower end is covered right now. */
    val covered: Int get() = (pageTop + (end - top) - seenEnd).roundToInt().coerceIn(0, most)

    fun turn(on: Boolean, gone: Boolean) {
        if (on == this.on) return
        this.on = on
        out = if (gone) 1f else 0f
        down = 1f - out
        settling = false
    }

    /** The player scrolls by [by] pixels: while the bars stand the page glides under the header, or comes out from under it. */
    fun push(by: Float) {
        if (!on || header <= 0f) return
        if (by > 0f) settling = false
        down = (down - by / header).coerceIn(0f, 1f - out)
    }

    /** Nothing of the page may stay under the header. */
    fun settle() { settling = true }

    /** With every frame: [gone] is where the bars belong. */
    fun frame(dt: Float, gone: Boolean, animated: Boolean) {
        val to = if (gone) 1f else 0f
        if (gone) settling = false
        val by = if (animated && on) dt / TIME else 1f
        if (out != to) out = if (out < to) minOf(to, out + by) else maxOf(to, out - by)
        // the page never stands lower than the header reaches, or there would be a gap
        if (settling) { down = minOf(1f - out, down + by); if (down >= 1f) settling = false }
        else if (down > 1f - out) down = 1f - out
    }

    private companion object { /** Seconds for the whole way of the bars. */ const val TIME = 0.18f }
}
