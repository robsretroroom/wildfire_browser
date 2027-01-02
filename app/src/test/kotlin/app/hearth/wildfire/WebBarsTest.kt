package app.hearth.wildfire

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The bars over a web page, with real presses, sticks and fingers on the real app. GitHub can't run the engine: where the page stands is told
 * in its place ([goes]), and a page nobody moves is one at its end, or too short to scroll.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class WebBarsTest : RealApp() {
    /** A web page is open. [taken]: it uses every finger itself. */
    private fun onAPage(controller: Boolean = true, taken: () -> Boolean = { false }, late: Long = 0, set: (Prefs) -> Unit = {}, test: (MainActivity) -> Unit) = inApp(controller, set = set) { a ->
        // Firefox's own files for the phone can't be loaded here: that is the only thing that may have gone wrong at the start, and it is told once
        (a.dialog as? Dlg.Crash)?.let { assertTrue("Wildfire closed by itself: ${it.report}", "GeckoLoader.loadMozGlue" in it.report); a.dialog = null; letRun(100) }
        val t = a.browser.tab!!
        MainActivity.engineTouch = { _, _ -> }
        MainActivity.touchAnswer = { answer -> val is_ = taken(); android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ answer(is_) }, late) }
        try {
            t.url = "https://example.org/"; t.progress = 100
            a.onPageStarts(t); a.onPagePaints(t); a.onPageStops(t)
            letRun(300)
            isThere(a, "a new page"); if (a.barsSlide.on) allIsSeen(a)
            test(a)
        } finally { MainActivity.engineTouch = null; MainActivity.touchAnswer = null }
    }

    private fun goes(a: MainActivity, to: Float, byPlayer: Boolean = true, zoomed: Boolean = false) { a.onMoved(a.browser.tab!!, to, zoomed, byPlayer); letRun(32) }

    private fun isThere(a: MainActivity, what: String) {
        assertFalse("$what: the bars are there", a.barsGone)
        assertEquals("$what: they stand", 0f, a.barsSlide.out, 0f)
        assertTrue("$what: the header can be used", items(a).any { "Quick menu" in words(it) })
    }
    private fun isAway(a: MainActivity, what: String) {
        assertTrue("$what: the bars are away. ${state(a)}", a.barsGone)
        assertEquals("$what: all the way", 1f, a.barsSlide.out, 0f)
        assertFalse("$what: nothing of them is left to press", items(a).any { "Quick menu" in words(it) })
        // the page's first and last line are free, and the engine knows
        assertEquals(a.barsSlide.top, a.pageTop, 1f)
        assertEquals("the page ends at the edge", a.pageTop + a.geckoView!!.height, a.barsSlide.seenEnd, 1f)
        assertEquals("$what: nothing is covered, says Wildfire to the engine", -a.toldMost, a.toldClip)
    }
    /** What else could be in the way, for the report of a failure. */
    private fun state(a: MainActivity): String {
        fun of(name: String) = org.robolectric.util.ReflectionHelpers.getField<Any?>(a, name)
        return "stick ${of("rx")} ${of("ry")}, skipped ${of("skipRight")}, pushed at ${of("pushedAt")} of ${android.os.SystemClock.uptimeMillis()}, on ${a.barsSlide.on}, ${a.overlay}, ${a.dialog}, menu ${a.menuUp}, " +
            "tour ${a.touring}, setup ${a.setup}, splash ${a.splash}, out ${a.barsSlide.out}, at ${a.browser.tab?.scrollY}, url ${a.browser.tab?.url}, speed ${a.prefs.scrollSpeed}"
    }
    /** Nothing of the page's beginning lies under the header. */
    private fun allIsSeen(a: MainActivity) = assertEquals("the page begins below the header", a.barsSlide.seenTop, a.pageTop, 1f)

    private fun unit(a: MainActivity) = a.barsSlide.unit

    private fun stick(a: MainActivity, left: Float = 0f, right: Float = 0f, ms: Long) {
        fun send(l: Float, r: Float) {
            val now = android.os.SystemClock.uptimeMillis()
            val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0 })
            val at = arrayOf(MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_Y, l); setAxisValue(MotionEvent.AXIS_RZ, r) })
            val e = MotionEvent.obtain(now, now, MotionEvent.ACTION_MOVE, 1, props, at, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_JOYSTICK, 0)
            a.dispatchGenericMotionEvent(e); e.recycle()
        }
        send(left, right); letRun(ms); send(0f, 0f); letRun(32)
    }

    /** A finger from the middle of the page, [by] units down the page (it moves up) or, negative, up. */
    private fun finger(a: MainActivity, by: Float, side: Float = 0f, steps: Int = 10, second: Boolean = false, up: Boolean = true) {
        val v = a.geckoView!!
        val at = IntArray(2).also { v.getLocationInWindow(it) }
        val x = at[0] + v.width / 2f; val y = at[1] + v.height / 2f
        val began = android.os.SystemClock.uptimeMillis()
        fun send(action: Int, dx: Float, dy: Float, count: Int = 1) {
            val props = Array(count) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val c = Array(count) { i -> MotionEvent.PointerCoords().apply { this.x = x + dx + i * 90; this.y = y + dy; pressure = 1f; size = 1f } }
            val e = MotionEvent.obtain(began, android.os.SystemClock.uptimeMillis(), action, count, props, c, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            a.dispatchTouchEvent(e); e.recycle()
            letRun(0)
        }
        send(MotionEvent.ACTION_DOWN, 0f, 0f)
        if (second) send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0f, 0f, 2)
        for (n in 1..steps) send(MotionEvent.ACTION_MOVE, side * unit(a) * n / steps, -by * unit(a) * n / steps, if (second) 2 else 1)
        if (up) { if (second) send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), side * unit(a), -by * unit(a), 2); send(MotionEvent.ACTION_UP, side * unit(a), -by * unit(a)) }
        letRun(64)
    }

    private fun cursor(a: MainActivity, down: Boolean) {
        a.cursorVisible = true; a.cursorX = a.geckoView!!.width / 2f
        a.cursorY = if (down) a.screenH - a.pageTop - 2f else -a.pageTop + 2f
        stick(a, left = if (down) 1f else -1f, ms = 600)
        a.cursorVisible = false
    }

    private fun MainActivity.dpad(code: Int, times: Int = 1) = repeat(times) { key(code); letRun(32) }

    /** Down and up by every way, with a page that never moves: the end of a page, one a little longer than the screen, and one too short. */
    private fun everyWay(controller: Boolean) = onAPage(controller) { a ->
        val ways = mapOf<String, (Boolean) -> Unit>(
            "the right stick, slowly" to { down -> stick(a, right = if (down) 0.3f else -0.3f, ms = 1200) },
            "the right stick, fast" to { down -> stick(a, right = if (down) 1f else -1f, ms = 400) },
            "the cursor at the edge" to { down -> cursor(a, down) },
            "a finger, slowly" to { down -> finger(a, if (down) 60f else -60f, steps = 60) },
            "a finger, fast" to { down -> finger(a, if (down) 150f else -150f, steps = 4) },
        )
        val size = a.geckoView!!.height
        for (place in listOf(0f, 3000f)) for ((name, go) in ways) {
            a.browser.tab!!.scrollY = place
            val what = "$name at $place"
            go(true); isAway(a, "$what, down")
            assertEquals("$what: the page keeps its size", size, a.geckoView!!.height)
            go(true); isAway(a, "$what, further down")
            go(false); isThere(a, "$what, up")
            letRun(400)
            if (place == 0f) allIsSeen(a)
            assertEquals("$what: the page keeps its size", size, a.geckoView!!.height)
        }
    }
    @Test fun everyWaySideways() = everyWay(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun everyWayFourToThree() = everyWay(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun everyWaySquare() = everyWay(true)
    @Test @Config(qualifiers = UPRIGHT) fun everyWayUpright() = everyWay(false)

    /** A little is not enough, whatever it is done with, and turning round starts anew. */
    @Test fun aLittleAndTurningRound() = onAPage(false) { a ->
        finger(a, 20f); isThere(a, "20 down")
        finger(a, -20f); finger(a, 20f); isThere(a, "down, up, down")
        finger(a, 20f); isAway(a, "20 and 20 add up")
        finger(a, -20f); isAway(a, "20 up")
        finger(a, 30f); finger(a, -20f); isAway(a, "turned round")
        finger(a, -20f); isThere(a, "20 and 20 up")
    }

    /** They go already while the finger scrolls, and the page glides under the header by as much as it does, never on its own. */
    @Test fun whileItScrolls() = onAPage(false, late = 100) { a ->
        finger(a, 60f, steps = 20, up = false); isAway(a, "the finger is still down")
        letRun(2000); isAway(a, "and stays there")
    }

    @Test fun theTopOfAPage() = onAPage { a ->
        val head = a.barsSlide.seenTop - a.barsSlide.top
        assertTrue("the header is higher than the strip: $head", head > 10 * unit(a))
        // in the middle the header comes back over the page; the page comes out from under it with the next bit of scrolling up
        a.browser.tab!!.scrollY = 3000f
        stick(a, right = 1f, ms = 400); isAway(a, "down")
        finger(a, -31f); isThere(a, "up")
        val covered = a.barsSlide.seenTop - a.pageTop
        assertTrue("the header came over the page: $covered", covered > head / 2)
        letRun(3000); assertEquals("the page waits for me", covered, a.barsSlide.seenTop - a.pageTop, 1f)
        finger(a, -60f); allIsSeen(a)
        // at the top a little push down leaves nothing under the header for long
        a.browser.tab!!.scrollY = 0f
        finger(a, 15f); letRun(800); isThere(a, "a little push"); allIsSeen(a)
    }

    /** Scrolled up to the top, in one go and with less than it takes elsewhere. */
    @Test fun reachingTheTop() = onAPage { a ->
        a.browser.tab!!.scrollY = 50f
        stick(a, right = 1f, ms = 400); isAway(a, "down")
        finger(a, -15f); isAway(a, "a little up")
        goes(a, 0f); letRun(200); isThere(a, "the top"); allIsSeen(a)
        // the page goes there by itself
        a.browser.tab!!.scrollY = 50f
        stick(a, right = 1f, ms = 400); letRun(2000)
        goes(a, 0f, byPlayer = false); isAway(a, "the page went to its top by itself")
        // back to the top with R3
        a.key(KeyEvent.KEYCODE_BUTTON_THUMBR); letRun(200); isThere(a, "R3"); allIsSeen(a)
    }

    @Test fun stoppingChangesNothing() = onAPage { a ->
        a.browser.tab!!.scrollY = 3000f
        letRun(10_000); isThere(a, "10 seconds with them")
        stick(a, right = 1f, ms = 400); letRun(10_000); isAway(a, "10 seconds without them")
    }

    @Test fun whatLeavesThemAlone() = onAPage { a ->
        a.browser.tab!!.scrollY = 3000f
        a.browser.tab!!.canBack = true
        for (gone in listOf(false, true)) {
            fun same(what: String) = if (gone) isAway(a, what) else isThere(a, what)
            if (gone) stick(a, right = 1f, ms = 400)
            same("before")
            a.cursorVisible = true; a.cursorX = a.geckoView!!.width / 2f; a.cursorY = a.geckoView!!.height / 2f
            stick(a, left = 0.5f, ms = 150); same("aiming down"); stick(a, left = -0.5f, ms = 300); same("aiming up")
            a.key(KeyEvent.KEYCODE_BUTTON_A); same("A, a click")
            a.cursorVisible = false
            for (k in listOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_B)) {
                a.key(k); letRun(300); same(KeyEvent.keyCodeToString(k))
            }
            letRun(2000)
            // the page moves by itself, turns, or is zoomed
            goes(a, 5000f, byPlayer = false); same("the page moved down"); goes(a, 2000f, byPlayer = false); same("the page moved up")
            goes(a, 3000f, zoomed = true); same("zoomed"); goes(a, 1000f, zoomed = true); same("zoomed back")
        }
    }

    @Test fun fingersThatDontScroll() {
        var taken = true
        onAPage(false, taken = { taken }, late = 200) { a ->
            finger(a, 200f); letRun(300); isThere(a, "a map takes the finger")
            taken = false
            finger(a, 10f, side = 200f); letRun(300); isThere(a, "to the side")
            finger(a, 200f, second = true); letRun(300); isThere(a, "a pinch")
            finger(a, 200f, steps = 3); letRun(300); isAway(a, "short, and the answer came after it")
            taken = true
            finger(a, -200f); letRun(300); isAway(a, "the map again")
        }
    }

    @Test fun whatBringsThemBack() = onAPage { a ->
        val opens = mapOf<String, () -> Unit>(
            "Address" to { a.key(KeyEvent.KEYCODE_BUTTON_X) }, "Bookmarks" to { a.key(KeyEvent.KEYCODE_BUTTON_Y) },
            "Menu" to { a.key(KeyEvent.KEYCODE_BUTTON_SELECT) }, "Tabs" to { a.key(KeyEvent.KEYCODE_BUTTON_START) }, "Find" to { a.openFind() },
        )
        for ((name, open) in opens) {
            a.browser.tab!!.scrollY = 3000f
            stick(a, right = 1f, ms = 400); isAway(a, "before $name")
            open(); letRun(500); assertFalse("$name: the bars are there", a.barsGone)
            if (a.findOpen) a.closeFind() else a.key(KeyEvent.KEYCODE_BUTTON_B)
            letRun(600)
            if (a.overlay != Overlay.NONE || a.dialog != null) { a.key(KeyEvent.KEYCODE_BUTTON_B); letRun(600) }
            assertTrue("$name is closed", a.overlay == Overlay.NONE && a.dialog == null && !a.menuUp)
            isThere(a, "after $name")
        }
        fun away() { a.browser.tab!!.scrollY = 3000f; stick(a, right = 1f, ms = 400); isAway(a, "scrolled") }
        away(); a.onPageStarts(a.browser.tab!!); letRun(200); isThere(a, "a new page"); allIsSeen(a)
        away(); a.onBars(a.browser.tab!!, true); letRun(200); isThere(a, "the page got shorter")
        away(); val other = a.browser.open("https://example.com/", private = false, show = false)
        a.onPageStarts(other); a.onMoved(other, 0f, false, true); letRun(200); isAway(a, "a tab behind loads")
        a.switchTo(other); letRun(300); isThere(a, "another tab"); allIsSeen(a)
    }

    /** Going from link to link no bar covers the one it goes to, as far as the engine doesn't tell where that is. */
    @Test fun theDpad() = onAPage { a ->
        val down = KeyEvent.KEYCODE_DPAD_DOWN; val up = KeyEvent.KEYCODE_DPAD_UP
        a.dpad(down); isAway(a, "one press down: the link may lie under the lower bar")
        a.dpad(down, 3)
        // the links in view: the page does not move, so the focus may still stand low
        a.dpad(up, 3); isAway(a, "up, and the page didn't move")
        a.dpad(up); isThere(a, "the first link again"); allIsSeen(a)
        // further down: the page moves up to the link
        a.dpad(down, 9); a.browser.tab!!.scrollY = 3000f
        a.dpad(up, 4); isAway(a, "up, in view")
        a.dpad(up); goes(a, 2990f, byPlayer = false); isAway(a, "a little")
        a.dpad(up); goes(a, 2990f - 40 * unit(a), byPlayer = false); letRun(200); isThere(a, "the page came up with it"); allIsSeen(a)
        a.dpad(KeyEvent.KEYCODE_DPAD_RIGHT); isAway(a, "the next link, to the right")
        // a window opens and closes: the link is free again
        a.key(KeyEvent.KEYCODE_BUTTON_Y); letRun(400); assertFalse(a.barsGone)
        a.key(KeyEvent.KEYCODE_BUTTON_B); letRun(400); isAway(a, "closed: the link may lie under a bar")
    }

    /** What the engine is told is what is covered, in every step. */
    @Test fun theEngineKnows() = onAPage(set = { it.animations = true }) { a ->
        a.browser.tab!!.scrollY = 3000f
        assertEquals("with the bars", 0, a.toldClip)
        assertTrue("${a.toldMost}", a.toldMost > 40 * unit(a) && a.toldMost < a.geckoView!!.height / 2)
        val tops = mutableListOf<Float>(); val clips = mutableListOf<Int>()
        a.pushed(200f)
        repeat(30) { letRun(0); tops += a.pageTop; clips += a.toldClip; assertTrue(a.toldClip in -a.toldMost..0) }
        assertTrue("it slides: $clips", clips.distinct().size > 4)
        for (list in listOf(tops, clips.map { it.toFloat() })) for ((x, y) in list.zipWithNext()) assertTrue("one way only: $list", y <= x + 0.5f)
        isAway(a, "gone")
    }

    /** The cursor stays where it is on the screen while the page glides, and presses what lies under it. */
    @Test fun theCursorStays() = onAPage { a ->
        a.browser.tab!!.scrollY = 3000f
        val got = mutableListOf<Float>()
        a.geckoView!!.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_DOWN) got += e.y; true }
        stick(a, left = 0.4f, ms = 50)
        a.cursorX = 200f; a.cursorY = a.geckoView!!.height / 2f
        val at = a.pageTop + a.cursorY
        for (way in listOf(1f, -1f)) {
            stick(a, right = way, ms = 400)
            assertEquals("on the screen", at, a.pageTop + a.cursorY, 1.5f)
            a.key(KeyEvent.KEYCODE_BUTTON_A)
            val top = IntArray(2).also { a.geckoView!!.getLocationInWindow(it) }[1] - a.rootTop
            assertEquals("under it", at, top + got.last(), 1.5f)
        }
        // on a bar it presses the bar, never the page under it
        got.clear()
        a.cursorY = a.barsSlide.seenEnd - a.pageTop + 4 * unit(a); a.cursorX = 1f
        a.key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("the lower bar", emptyList<Float>(), got)
        a.cursorY = -6f; a.key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("the header", emptyList<Float>(), got)
    }

    /** With the setting off nothing goes by scrolling and the page ends at the bars; R3 held hides them in both, and scrolling doesn't bring them back. */
    @Test fun theSettingAndR3() {
        // the kit notices a controller by its device, which a test has none of
        fun controller(there: Boolean) { org.robolectric.util.ReflectionHelpers.callInstanceMethod<Any?>(app.hearth.wildfire.firelight.FireController, "setInUse", org.robolectric.util.ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, there)) }
        fun hold(a: MainActivity) { a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_THUMBR)); letRun(700); a.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_THUMBR)); letRun(300) }
        try { onAPage(set = { it.hideBars = false }) { a ->
            controller(true)
            val end = a.pageTop + a.geckoView!!.height
            assertTrue("the page ends above the lower bar", end < a.screenH - 40 * unit(a) / 1f || a.screenH - end > 20)
            assertEquals("nothing to tell the engine", 0, a.toldMost)
            stick(a, right = 1f, ms = 600); a.dpad(KeyEvent.KEYCODE_DPAD_DOWN); assertFalse("by scrolling. ${state(a)}", a.barsGone)
            hold(a); assertTrue("held. ${state(a)}", a.barsGone); hold(a); assertFalse(a.barsGone)
        }
        onAPage(set = { it.hideBars = true }) { a ->
            controller(true)
            a.browser.tab!!.scrollY = 3000f
            hold(a); isAway(a, "held")
            stick(a, right = -1f, ms = 600); isAway(a, "scrolling up")
            hold(a); isThere(a, "held again")
        } } finally { controller(false) }
    }

    /** A page that stands still costs nothing: nothing is laid out again. */
    @Test fun standingStillIsFree() = onAPage { a ->
        a.browser.tab!!.scrollY = 3000f
        for (gone in listOf(false, true)) {
            if (gone) stick(a, right = 1f, ms = 400)
            letRun(1000)
            val before = a.barsSlide.laidOut
            letRun(2000)
            assertTrue("gone $gone: laid out ${a.barsSlide.laidOut - before} times in 2 seconds", a.barsSlide.laidOut - before <= 2)
        }
    }

    /** With the find bar the page ends at the bars, so nothing that was found lies under one; afterwards it is as before. */
    @Test fun withTheFindBar() = onAPage { a ->
        val size = a.geckoView!!.height
        a.openFind(); letRun(400)
        assertFalse(a.barsSlide.on)
        assertTrue("the page is smaller", a.geckoView!!.height < size)
        a.closeFind(); letRun(400)
        assertEquals(size, a.geckoView!!.height); isThere(a, "closed"); allIsSeen(a)
        assertTrue(abs(a.pageTop - a.barsSlide.seenTop) <= 1f)
    }
}
