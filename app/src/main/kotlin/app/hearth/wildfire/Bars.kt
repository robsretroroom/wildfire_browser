package app.hearth.wildfire

/** Said each time the bars are hidden by hand: nothing on the screen tells how to get them back. */
const val BARS_HIDDEN = "Bars hidden. Hold R3 to show them"

/**
 * Whether the bars are away: hidden by scrolling ([scrolled]), or by holding R3 ([byHand]). By hand they stay away over every page until
 * R3 is held again, but come back while something is [open] over the page (its hints are in the bar), and without a [controller],
 * as nobody could hold R3 then.
 */
fun areBarsAway(scrolled: Boolean, byHand: Boolean, open: Boolean, controller: Boolean) = scrolled || (byHand && !open && controller)

/**
 * When the bars hide and come back while a page is scrolled. Hiding them makes the page larger and moves it, which looks like scrolling
 * to the page itself; without care that brings them back at once, and so on, round and round:
 *
 *  - with a finger nothing changes until it is lifted and the page has come to rest: then what counts is how far it went in all;
 *  - what the page does right after the bars changed is their own doing and never counts.
 *
 * All places in pixels from the top of the page, all times in milliseconds. [step]: a movement that counts; [top]: so far down the bars may hide.
 */
class BarsRule(private val step: Float, private val top: Float) {
    private var changedAt = -SETTLE
    private var movedAt = 0L
    private var y = 0
    /** Where the page was when the finger came down; null without one. It stays while the page still runs on after the finger left. */
    private var from: Int? = null
    private var finger = false

    /** The bars hid or came back, for whatever reason. */
    fun changed(now: Long) { changedAt = now }

    fun fingerDown(now: Long) { finger = true; from = y; movedAt = now }
    fun fingerUp(now: Long) { finger = false; movedAt = now }

    /** Another tab, or a page that starts anew: nothing before it counts. */
    fun start(at: Int) { y = at; from = null; finger = false }

    /** The page is now at [to]. True: hide the bars, false: show them, null: leave them. */
    fun scrolled(to: Int, now: Long): Boolean? {
        val by = to - y
        y = to
        movedAt = now
        if (now - changedAt < SETTLE) { if (from != null) from = (from ?: 0) + by; return null }
        return if (from != null) null else decide(by)
    }

    /** Asked with every frame: what a finger did, once it is lifted and the page rests. */
    fun rest(now: Long): Boolean? {
        val start = from ?: return null
        if (finger || now - movedAt < REST) return null
        from = null
        return decide(y - start)
    }

    private fun decide(by: Int): Boolean? = when {
        y <= 0 -> false
        by > step && y > top -> true
        by < -step -> false
        else -> null
    }

    companion object {
        /** How long the page's movement counts as the bars' own doing. */
        const val SETTLE = 500L
        /** How long the page has to be still after a finger. */
        const val REST = 150L
    }
}
