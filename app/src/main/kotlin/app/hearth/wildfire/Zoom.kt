package app.hearth.wildfire

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One step of L2, R2, "−" and "+". */
const val ZOOM_STEP = 1.25f

/**
 * What 100% is for the page in a tab. The engine tells how many screen pixels one CSS pixel takes ([see]). That is not 1 for a page as it
 * came: it is the screen's density for a page made for phones, and less for one laid out as on a computer, which is made to fit.
 *
 *  - The first value comes with a page's first paint. Until the player zooms, whatever the engine sets is the page as it came: it
 *    may still shrink a page that turns out wider while it loads.
 *  - Once the player has zoomed, what the engine changes by itself leaves the percent alone: turning the device scales the page and
 *    what 100% is by the same factor, and turning back undoes both (MobileViewportManager).
 *  - Going back to a page that was left zoomed, or loading it again, the engine brings its zoom back, so its first value isn't 100%.
 *    What was 100% there is kept ([left]).
 */
class PageZoom(private val density: Float) {
    /** How big the page is, 1 = as it came. */
    var now = 1f; private set
    /** As big as the engine lets this page get, in the same measure: 10 times its layout (apz.max_zoom). */
    val most: Float get() = if (base > 0f) max(1f, MOST * density / base) else MOST

    private class Left(val base: Float, val width: Int)
    private val left = object : LinkedHashMap<String, Left>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Left>) = size > 50
    }
    private var raw = 0f
    private var base = 0f
    private var width = 0
    private var page = ""
    /** A page began to load and nothing of it was painted yet: what comes may still be the old one's. */
    private var fresh = true
    /** Something of the new page was painted: from now on everything is about it. */
    private var painted = false
    private var zoomed = false

    /** Another page begins to load in the tab. */
    fun starts() {
        if (!fresh && base > 0f) { if (now > 1.01f) left[page] = Left(base, width) else left.remove(page) }
        fresh = true
        painted = false
    }

    fun paints() { painted = true }

    /** [url] is loaded, or the page gave itself another address. */
    fun stops(url: String, width: Int) { if (fresh && raw > 0f) settle(url, width) }
    fun moved(url: String) { if (!fresh) page = url }

    /** The engine shows the page at [value] screen pixels for one CSS pixel. [byPlayer]: a pinch did it, not the page or the engine. */
    fun see(value: Float, byPlayer: Boolean, url: String, width: Int) {
        if (value <= 0f || !value.isFinite()) return
        val before = raw
        raw = value
        if (byPlayer) {
            val changed = abs(value - before) > before * 1e-4f
            // the page is there but still loads, and the player zooms it already: what it was until now is how it came
            if (fresh && painted && changed && before > 0f) { raw = before; settle(url, width); raw = value }
            // nothing came before it: on a screen of density 1 the engine has nothing to tell about a page as it came
            if (base == 0f) base = if (density == 1f) 1f else value
            if (changed && before > 0f) zoomed = true
        } else if (fresh) {
            if (before == value && !painted) return
            settle(url, width); return
        } else if (zoomed) { if (before > 0f) base *= value / before }
        else base = value
        this.width = width
        now = raw / base
    }

    private fun settle(url: String, width: Int) {
        fresh = false
        page = url
        val was = left[url]
        base = when {
            was == null -> raw
            // a page made for phones is as wide as the screen and keeps its size; one that is made to fit grows with the width
            abs(was.base / density - 1f) < 0.01f || was.width <= 0 || width <= 0 -> was.base
            else -> was.base * width / was.width
        }
        this.width = width
        now = raw / base
        zoomed = now > 1.01f
        // it came back as it came the first time
        if (!zoomed) { base = raw; now = 1f }
    }

    companion object { const val MOST = 10f }
}

/** Where the two made-up fingers go. Places in the page's pixels; the engine knows only whole ones. */
interface ZoomFingers {
    fun down(x1: Int, y1: Int, x2: Int, y2: Int)
    fun move(x1: Int, y1: Int, x2: Int, y2: Int)
    fun up()
    /** Takes them away without an end to the gesture: something else needs the screen. */
    fun cancel()
}

/**
 * Zooms a page one step as pinching does, and looks what came of it. The engine swallows the first part of every pinch (35 pixels,
 * GestureEventListener), so the fingers go past that first. Then they go as far as the step needs, over some frames, wait until the page
 * stands still, and go on by what is missing. There are never two pinches at once: a new press only moves the goal of the one that runs.
 *
 * [frame] is called with every frame, with the page's measured zoom. All times in milliseconds.
 */
class ZoomStep(private val fingers: ZoomFingers, density: Float) {
    private enum class Phase { IDLE, GRIP, GO, WAIT }
    private var phase = Phase.IDLE
    private var goal = 1f
    private var tries = 0
    private var idle = 0

    private val need = 96f * density
    private var w = 0; private var h = 0
    private var cx = 0f; private var cy = 0f
    private var flat = true
    private var room = 0f

    private var span = 0
    /** How far the fingers were apart, and how big the page was, when both were last known. */
    private var knownSpan = 0
    private var knownZoom = 1f
    private var from = 0f; private var to = 0f; private var step = 0
    private var seen = 1f
    private var seenAt = 0L
    private var waitFrom = 0L
    private var followed = false

    val running: Boolean get() = phase != Phase.IDLE
    /** The last step did not arrive: the page doesn't follow, or goes no further. */
    var stuck = false; private set
    /** The page followed and then went no further: the size where it stopped, else null. */
    var limit: Float? = null; private set
    /** Where the running step goes. */
    val target: Float get() = goal

    /** Goes to [goal], around the place [x], [y] of a page [width] by [height]. While a step runs only its goal changes. */
    fun go(goal: Float, zoom: Float, x: Float, y: Float, width: Int, height: Int, now: Long) {
        if (width < 8 || height < 8) return
        this.goal = goal
        tries = 0; idle = 0; stuck = false; limit = null
        if (running) { if (phase != Phase.GRIP) aim(); return }
        if (near(zoom)) return
        w = width; h = height; cx = x; cy = y
        followed = false
        grip(zoom, now)
    }

    /** Ends it at once; the page stays as it is. */
    fun cancel() { if (running) { phase = Phase.IDLE; fingers.cancel() } }

    fun frame(zoom: Float, now: Long) {
        if (!running) return
        if (abs(zoom - seen) > seen * 0.0005f) { seen = zoom; seenAt = now; followed = true }
        when (phase) {
            Phase.GRIP -> {
                // past what the engine swallows, in one go: so none of it is lost for the step
                put(span + if (goal > knownZoom) SWALLOWED else -SWALLOWED)
                knownSpan = span
                phase = Phase.GO
                aim()
            }
            Phase.GO -> {
                step++
                val t = (step / FRAMES.toFloat()).coerceAtMost(1f)
                put((from + (to - from) * t * t * (3f - 2f * t)).roundToInt())
                if (step >= FRAMES) { phase = Phase.WAIT; waitFrom = now }
            }
            Phase.WAIT -> {
                val moved = seenAt >= gripAt && followed && abs(seen - knownZoom) > knownZoom * 0.002f
                // a page that looks at every touch itself gets the fingers late
                if (if (moved) now - max(seenAt, waitFrom) < STILL else now - waitFrom < (if (followed) SOON else LATE)) return
                check(zoom, moved, now)
            }
            Phase.IDLE -> {}
        }
    }

    private var gripAt = 0L

    private fun near(zoom: Float): Boolean = abs(zoom / goal - 1f) <= max(0.004f, if (span > 0) 1.5f / span else 0f)

    private fun check(zoom: Float, moved: Boolean, now: Long) {
        if (near(zoom)) return finish(true)
        idle = if (moved) 0 else idle + 1
        if (++tries >= TRIES || idle >= 2) {
            // it followed before: then this is as far as it goes
            if (followed && idle >= 2) limit = zoom
            return finish(false)
        }
        val full = if (goal > zoom) span >= room - 1 else span <= LEAST + 1
        if (full) { fingers.up(); grip(zoom, now); return }
        if (moved) { knownSpan = span; knownZoom = zoom; aim() }
        // nothing came yet: it may swallow more than we know, so the same way once more
        else { knownSpan = span; aim() }
        phase = Phase.GO
    }

    private fun finish(arrived: Boolean) {
        phase = Phase.IDLE
        stuck = !arrived
        fingers.up()
    }

    /** Puts two fingers on the page, close together to zoom in, far apart to zoom out. */
    private fun grip(zoom: Float, now: Long) {
        // they lie in a line, sideways or upright, whichever has more room around the place, so both stay on the page. In a corner their middle
        // moves in as little as it has to
        val free = listOf(min(cx, w - 1 - cx), min(cy, h - 1 - cy)).map { max(0f, it) }
        flat = free[0] >= free[1]
        val long = (if (flat) w else h) - 1f
        room = min(long - 2f, max(2f * max(free[0], free[1]) - 2f, need)).coerceAtLeast(LEAST + 2f)
        val mid = long / 2f
        val at = if (flat) cx else cy
        val half = room / 2f + 1f
        val moved = if (half >= mid) mid else at.coerceIn(half, long - half)
        mx = if (flat) moved else cx.coerceIn(1f, w - 2f)
        my = if (flat) cy.coerceIn(1f, h - 2f) else moved
        span = if (goal > zoom) max(LEAST.toFloat(), room * 0.3f).roundToInt() else room.toInt()
        knownZoom = zoom; seen = zoom; seenAt = 0L; gripAt = now
        phase = Phase.GRIP
        val (a, b) = ends(span)
        if (flat) fingers.down(a, my.roundToInt(), b, my.roundToInt()) else fingers.down(mx.roundToInt(), a, mx.roundToInt(), b)
    }
    private var mx = 0f; private var my = 0f

    private fun ends(s: Int): Pair<Int, Int> {
        val long = (if (flat) w else h) - 1
        val a = ((if (flat) mx else my) - s / 2f).roundToInt().coerceIn(0, max(0, long - s))
        return a to min(long, a + s)
    }

    private fun put(s: Int) {
        span = s.coerceIn(LEAST, max(LEAST, room.toInt()))
        val (a, b) = ends(span)
        if (flat) fingers.move(a, my.roundToInt(), b, my.roundToInt()) else fingers.move(mx.roundToInt(), a, mx.roundToInt(), b)
    }

    /** From where the fingers are to where the page has its goal, by what is known. */
    private fun aim() {
        from = span.toFloat()
        to = (knownSpan * goal / knownZoom).coerceIn(LEAST.toFloat(), room)
        step = 0
        if (phase == Phase.WAIT) phase = Phase.GO
    }

    private companion object {
        /** A pixel more than the engine's own 35, and one for what rounding takes. */
        const val SWALLOWED = 37
        const val LEAST = 12
        const val FRAMES = 9
        const val TRIES = 8
        /** The page has come to rest when its zoom didn't change for so long. */
        const val STILL = 70L
        /** So long the engine may take for a page that wants every touch first (apz.content_response_timeout is 400). */
        const val LATE = 600L
        /** The same once the page has followed the fingers. */
        const val SOON = 250L
    }
}
