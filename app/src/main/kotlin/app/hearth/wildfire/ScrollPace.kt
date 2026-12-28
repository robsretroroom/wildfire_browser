package app.hearth.wildfire

import kotlin.math.hypot

/**
 * How much faster than its tilt the right stick scrolls: once it is held all the way for a moment, the page goes faster and faster, up
 * to [MOST] times. A smaller tilt is always 1, as precise as ever, and so is every new push. All times in milliseconds.
 */
class ScrollPace {
    /** Since when the stick is held all the way, or null. */
    private var since: Long? = null
    private var askedAt = 0L
    // where it pointed then: pushed the other way it starts anew
    private var x = 0f
    private var y = 0f

    /** Asked with every frame while the stick is tilted by [rx] and [ry] (-1 to 1). */
    fun times(rx: Float, ry: Float, now: Long): Float {
        val tilt = hypot(rx, ry)
        // not asked for a while: the stick was let go, or something was open over the page
        if (now - askedAt > PAUSE || rx * x + ry * y < 0f) since = null
        askedAt = now
        // a stick held all the way is never quite still, so what began at [FULL] goes on down to [KEEP]
        if (tilt < (if (since == null) FULL else KEEP)) { since = null; x = 0f; y = 0f; return 1f }
        if (since == null) { since = now; x = rx; y = ry }
        val held = now - (since ?: now)
        return 1f + (MOST - 1f) * ((held - WAIT).toFloat() / GROW).coerceIn(0f, 1f)
    }

    companion object {
        /** From this tilt on the stick counts as held all the way, and down to this one it still does. */
        const val FULL = 0.9f
        const val KEEP = 0.75f
        /** So long the page keeps its pace, then it grows for so long, up to so many times. */
        const val WAIT = 500L
        const val GROW = 2500L
        const val MOST = 5f
        const val PAUSE = 200L
    }
}
