package app.hearth.wildfire

import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** The zoom with a stand-in for the engine, as GitHub can't run the real one: whether 200% is twice as big shows only on a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class ZoomTest : RealApp() {
    /**
     * Takes the fingers as Firefox does: the first [swallows] pixels of a pinch are lost, then the page follows, up to [most] (screen pixels for one
     * CSS pixel), and it tells so [late] milliseconds afterwards. Not at all when it doesn't [follow].
     */
    private inner class Engine(val a: MainActivity, val swallows: Float = 35f, val most: Float = 20f, val follow: Boolean = true, val late: Long = 32) {
        var raw = 2f
        var pinches = 0; var cancelled = 0
        var down = false
        val sizes = mutableListOf<Float>()
        val middles = mutableListOf<Pair<Float, Float>>()
        private var two = false; private var pinching = false
        private var span = 0f; private var change = 0f
        private val later = android.os.Handler(android.os.Looper.getMainLooper())
        val t = a.browser.tab!!

        init {
            MainActivity.engineTouch = { tab, e -> take(tab, e) }
            t.url = "https://example.org/"; t.progress = 100
            a.onPageStarts(t); a.onZoom(t, raw, false); a.onPagePaints(t); a.onPageStops(t)
            letRun(100)
            assertEquals("as it came", 1f, t.zoom, 0f)
        }

        private fun take(tab: Tab, e: MotionEvent) {
            assertTrue("the fingers stay with their tab", tab === t)
            val v = a.geckoView!!
            for (i in 0 until e.pointerCount) assertTrue("on the page: ${e.getX(i)}, ${e.getY(i)}", e.getX(i) in 0f..v.width - 1f && e.getY(i) in 0f..v.height - 1f)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { assertFalse("two pinches at once", down); down = true; pinches++ }
                MotionEvent.ACTION_POINTER_DOWN -> { two = true; pinching = false; change = 0f; span = apart(e); middles += (e.getX(0) + e.getX(1)) / 2 to (e.getY(0) + e.getY(1)) / 2 }
                MotionEvent.ACTION_MOVE -> {
                    assertTrue(down && two)
                    val now = apart(e)
                    if (!pinching) { change += abs(now - span); if (change > swallows) pinching = true }
                    else if (follow) { raw = (raw * now / span).coerceIn(2f, most); sizes += raw; val is_ = raw; later.postDelayed({ a.onZoom(t, is_, true) }, late) }
                    span = now
                }
                MotionEvent.ACTION_POINTER_UP -> two = false
                MotionEvent.ACTION_UP -> down = false
                MotionEvent.ACTION_CANCEL -> { down = false; two = false; cancelled++ }
            }
        }
        private fun apart(e: MotionEvent) = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0))
    }

    private fun withEngine(swallows: Float = 35f, most: Float = 20f, follow: Boolean = true, late: Long = 32, test: (MainActivity, Engine) -> Unit) = inApp(true) { a ->
        try { test(a, Engine(a, swallows, most, follow, late)) } finally { MainActivity.engineTouch = null }
    }

    private fun MainActivity.hold(code: Int) { dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)) }
    private fun MainActivity.let(code: Int) { dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)) }
    private val smaller = KeyEvent.KEYCODE_BUTTON_L2
    private val bigger = KeyEvent.KEYCODE_BUTTON_R2

    /** [gone]: so long after the step that its message, 3 seconds, is over. */
    private fun isAt(what: String, want: Float, a: MainActivity, e: Engine, gone: Boolean = false) {
        assertEquals("$what: what the page has", want, e.raw / 2f, want * 0.011f)
        assertEquals("$what: what Wildfire knows", e.raw / 2f, e.t.zoom, 0.001f)
        assertEquals("$what: what it says", if (gone) null else "Zoom ${Math.round(e.raw / 2f * 100)}%", a.message?.text)
        assertFalse("$what: the fingers are gone", e.down)
    }

    private fun steps(swallows: Float, late: Long) = withEngine(swallows, late = late) { a, e ->
        a.key(bigger); letRun(1800); isAt("one step up", 1.25f, a, e)
        a.key(bigger); letRun(1800); isAt("two steps up", 1.5625f, a, e)
        a.key(smaller); letRun(1800); isAt("one down", 1.25f, a, e)
        a.key(smaller); letRun(1800); isAt("back", 1f, a, e)
        val before = e.pinches
        a.key(smaller); letRun(300); assertEquals("nothing is smaller than 100%", before, e.pinches); isAt("still", 1f, a, e)
    }

    @Test fun theFirstPartIsSwallowed() = steps(35f, 32)
    @Test fun moreIsSwallowedThanKnown() = steps(70f, 32)
    @Test fun nothingIsSwallowed() = steps(0f, 32)
    @Test fun aPageThatTakesItsTime() = steps(35f, 400)

    /** Correcting is never seen: on the way up the page never gets smaller, and never jumps. */
    @Test fun aStepIsSmooth() { for (swallows in listOf(35f, 70f)) withEngine(swallows) { a, e ->
        a.key(bigger); letRun(1800)
        for ((one, next) in e.sizes.zipWithNext()) { assertTrue("$one, then $next", next >= one * 0.995f); assertTrue("a jump from $one to $next", next <= one * 1.08f) }
    } }

    @Test fun aPageThatIgnoresItAll() = withEngine(follow = false) { a, e ->
        a.key(bigger); letRun(4000)
        isAt("it stays", 1f, a, e)
        assertTrue("it gives up: ${e.pinches}", e.pinches <= 3)
        assertTrue("another place on the page may follow, so + stays", e.t.zoomMost > 2f)
        // held it doesn't try for ever
        val before = e.pinches
        a.hold(bigger); letRun(6000); a.let(bigger); letRun(100)
        assertTrue("held: ${e.pinches - before}", e.pinches - before <= 3)
        isAt("held", 1f, a, e, gone = true)
    }

    @Test fun aPageWithALimit() = withEngine(most = 2.9f) { a, e ->
        a.key(bigger); letRun(1800); isAt("one step", 1.25f, a, e)
        a.key(bigger); letRun(3500); isAt("the limit", 1.45f, a, e)
        assertEquals("+ is grey there", 1.45f, e.t.zoomMost, 0.01f)
        a.key(bigger); letRun(1500); isAt("no further", 1.45f, a, e)
        a.key(smaller); letRun(1800); isAt("down from there", 1.16f, a, e)
        // a new page has its own
        a.onPageStarts(e.t); assertTrue(e.t.zoomMost > 2f)
    }

    @Test fun pinchingCountsToo() = withEngine { a, e ->
        e.raw = 4.4f; a.onZoom(e.t, 4.4f, true); letRun(50)
        assertEquals(2.2f, e.t.zoom, 0.001f)
        a.key(smaller); letRun(1800); isAt("down from there", 1.76f, a, e)
        a.hold(smaller); a.hold(bigger); a.let(smaller); a.let(bigger); letRun(2500)
        isAt("both", 1f, a, e)
    }

    @Test fun bothButtonsGoBack() = withEngine { a, e ->
        repeat(6) { a.key(bigger); letRun(1500) }
        isAt("far in", 3.815f, a, e)
        a.hold(smaller); letRun(60); a.hold(bigger); letRun(3000); isAt("both, one after the other and held", 1f, a, e)
        a.let(smaller); a.let(bigger); letRun(600); isAt("let go", 1f, a, e, gone = true)
    }

    @Test fun heldItGoesOn() = withEngine { a, e ->
        a.hold(bigger); letRun(1600); a.let(bigger); letRun(1500)
        val size = e.raw / 2f
        assertTrue("several steps, and not yet the limit: $size", size > 1.9f && size < 9f)
        val steps = Math.log(size.toDouble()) / Math.log(1.25)
        assertEquals("whole steps: $steps", Math.round(steps).toDouble(), steps, 0.15)
        letRun(1500); assertEquals("let go it stops", size, e.raw / 2f, 0f)
        a.hold(smaller); letRun(8000); a.let(smaller); letRun(500); isAt("down to the end", 1f, a, e, gone = true)
    }

    /** A short press is one step, never two. */
    @Test fun aShortPressIsOneStep() = withEngine { a, e -> a.hold(bigger); letRun(300); a.let(bigger); letRun(1800); isAt("one", 1.25f, a, e) }

    @Test fun pressedAgainWhileItRuns() = withEngine { a, e ->
        a.key(bigger); letRun(80); a.key(bigger); letRun(2500); isAt("both presses count", 1.5625f, a, e)
        a.key(bigger); letRun(80); a.key(smaller); letRun(2500); isAt("up and down again", 1.5625f, a, e)
    }

    @Test fun theCursorInACorner() = withEngine { a, e ->
        val v = a.geckoView!!
        val w = v.width - 1f; val h = a.barsSlide.seenEnd - a.pageTop - 1f
        for ((x, y) in listOf(0f to 0f, w to 0f, 0f to h, w to h, 0f to h / 2, w / 2 to 0f, w * 0.7f to h * 0.4f)) {
            a.cursorX = x; a.cursorY = y; a.cursorVisible = true
            a.key(bigger); letRun(1500); isAt("up at $x, $y", 1.25f, a, e)
            val (mx, my) = e.middles.last()
            val near = 110 * a.resources.displayMetrics.density / 2
            assertTrue("around the cursor: $mx, $my for $x, $y", hypot(mx - x, my - y) <= near + 3)
            a.cursorX = x; a.cursorY = y; a.cursorVisible = true
            a.key(smaller); letRun(1500); isAt("down at $x, $y", 1f, a, e)
        }
    }

    @Test fun nothingIsLeftBehind() {
        withEngine { a, e ->
            a.key(bigger); letRun(80); assertTrue(e.down)
            a.onPageStarts(e.t); letRun(50)
            assertFalse("a new page", e.down); assertEquals(1, e.cancelled)
        }
        withEngine { a, e ->
            a.key(bigger); letRun(80); assertTrue(e.down)
            tap(a, androidx.compose.ui.geometry.Offset(a.window.decorView.width / 2f, a.window.decorView.height / 2f)); letRun(50)
            assertFalse("a finger", e.down); assertEquals(1, e.cancelled)
        }
        withEngine { a, e ->
            a.browser.open("https://example.com/", private = false, show = false)
            a.key(bigger); letRun(80); assertTrue(e.down)
            a.switchTo(a.browser.tabs[1]); letRun(100)
            assertFalse("another tab", e.down); assertEquals(1, e.cancelled)
            assertEquals("the other tab has its own", 1f, a.browser.tab!!.zoom, 0f)
        }
    }

    @Test fun theButtonsInTheMenu() = withEngine { a, e ->
        fun press(name: String) {
            fun button() = nodes(a).last { name in words(it) }
            // the row stands further down: into the middle of its list first
            var list = button().parent
            while (androidx.compose.ui.semantics.SemanticsActions.ScrollBy !in list!!.config) list = list.parent
            list.config[androidx.compose.ui.semantics.SemanticsActions.ScrollBy].action?.invoke(0f, button().positionInRoot.y - list.boundsInRoot.center.y)
            letRun(700)
            assertTrue("$name is in view", button().boundsInRoot.height >= button().size.height - 2)
            tap(a, button()); letRun(1500)
            assertTrue("the menu stays open", a.menuUp)
        }
        a.openMenu(); letRun(500)
        press("Less"); assertEquals("- does nothing at 100%", 0, e.pinches)
        press("More"); isAt("+", 1.25f, a, e)
        assertTrue("the row shows it", nodes(a).any { "${Math.round(e.raw / 2f * 100)}%" in words(it) })
        press("Less"); isAt("-", 1f, a, e)
    }

    // ---- what 100% is ----

    private val phone = 411 * 2; private val side = 891 * 2

    @Test fun turningTheDevice() {
        val z = PageZoom(2f)
        // a page laid out as on a computer, made to fit
        z.starts(); z.see(0.84f, false, "a", phone); z.stops("a", phone)
        assertEquals(1f, z.now, 0f)
        z.see(1.82f, false, "a", side); assertEquals("turned, it fits again", 1f, z.now, 0f)
        z.see(0.84f, false, "a", phone)
        z.see(1.68f, true, "a", phone); assertEquals(2f, z.now, 0.001f)
        z.see(3.64f, false, "a", side); assertEquals("turned while zoomed", 2f, z.now, 0.001f)
        z.see(1.82f, true, "a", side); assertEquals("its 100% there", 1f, z.now, 0.001f)
    }

    @Test fun aPageThatShrinksWhileItLoads() {
        val z = PageZoom(2f)
        z.starts(); z.see(2f, false, "a", phone); z.see(1.6f, false, "a", phone)
        assertEquals(1f, z.now, 0f)
        z.stops("a", phone); z.see(3.2f, true, "a", phone); assertEquals(2f, z.now, 0.001f)
    }

    @Test fun goingBack() {
        val z = PageZoom(2f)
        z.starts(); z.see(0.84f, false, "wide", phone); z.stops("wide", phone); z.see(1.68f, true, "wide", phone)
        z.starts(); z.see(2f, false, "phone", phone); z.paints(); z.stops("phone", phone)
        assertEquals("a new page", 1f, z.now, 0f)
        z.starts(); z.see(1.68f, false, "wide", phone); z.stops("wide", phone)
        assertEquals("back, still zoomed", 2f, z.now, 0.001f)
        z.starts(); z.see(2f, false, "phone", side); z.stops("phone", side); z.see(5f, true, "phone", side)
        z.starts(); z.see(3.64f, false, "wide", side); z.stops("wide", side)
        assertEquals("back, and the device was turned", 2f, z.now, 0.01f)
        z.starts(); z.see(5f, false, "phone", phone); z.stops("phone", phone)
        assertEquals("a page made for phones", 2.5f, z.now, 0.001f)
        z.starts(); z.see(0.84f, false, "wide", phone); z.stops("wide", phone)
        assertEquals("opened anew, as it came", 1f, z.now, 0.001f)
    }

    /** The next page has the same size as the last one, so nothing seems to change; the player zooms it before it is loaded. */
    @Test fun zoomedWhileItStillLoads() {
        val z = PageZoom(2f)
        z.starts(); z.see(2f, false, "a", phone); z.stops("a", phone)
        z.starts(); z.paints(); z.see(4f, true, "b", phone)
        assertEquals(2f, z.now, 0.001f)
        z.stops("b", phone); assertEquals("loaded", 2f, z.now, 0.001f)
        z.starts(); z.see(4f, true, "b", phone); assertEquals("the old page still shows", 2f, z.now, 0.001f)
        z.see(2f, false, "c", phone); z.stops("c", phone); assertEquals("a page after a zoomed one", 1f, z.now, 0f)
    }

    /** With density 1 the engine says nothing about a page as it came. */
    @Test fun aScreenOfDensityOne() {
        val z = PageZoom(1f)
        z.starts(); z.paints(); z.stops("a", 800); assertEquals(1f, z.now, 0f)
        z.see(1.25f, true, "a", 800); assertEquals(1.25f, z.now, 0.001f)
        assertEquals(10f, z.most, 0.001f)
    }

    @Test fun theStepAloneEndsByItself() {
        var down = false
        val s = ZoomStep(object : ZoomFingers {
            override fun down(x1: Int, y1: Int, x2: Int, y2: Int) { down = true }
            override fun move(x1: Int, y1: Int, x2: Int, y2: Int) {}
            override fun up() { down = false }
            override fun cancel() { down = false }
        }, 2f)
        s.go(1.25f, 1f, 5f, 5f, 800, 600, 0)
        var now = 0L
        while (s.running && now < 20_000) { now += 16; s.frame(1f, now) }
        assertFalse(s.running); assertFalse(down); assertTrue(s.stuck); assertNull(s.limit)
        assertTrue("soon enough: $now ms", now < 2500)
    }
}
