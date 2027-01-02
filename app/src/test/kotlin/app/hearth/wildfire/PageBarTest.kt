package app.hearth.wildfire

import android.graphics.BitmapFactory
import app.hearth.wildfire.firelight.FireScrollBarSpec
import androidx.compose.ui.graphics.toArgb
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Trial: Wildfire's own scroll bar. The engine can't be loaded here, so the script's words and the page's movements are told in their place;
 * where the bar stands is read from the picture of the screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class PageBarTest : RealApp() {
    private val orange = accentNames.indexOf("Orange")
    private val accent = accentColors[orange].toArgb()

    private fun onAPage(controller: Boolean = true, animations: Boolean = false, set: (Prefs) -> Unit = {}, test: (MainActivity, Tab) -> Unit) =
        inApp(controller, set = { it.accent = orange; it.hideBars = true; set(it) }) { a ->
            a.dialog = null
            a.prefs.animations = animations; a.settingsVersion++
            val t = a.browser.tab!!
            open(a, t); test(a, t)
        }

    private fun open(a: MainActivity, t: Tab) { t.url = "https://example.org/"; t.progress = 100; a.onPageStarts(t); a.onPagePaints(t); a.onPageStops(t); letRun(300) }

    /** The script beside a new page says all it has to. */
    private fun script(t: Tab, height: Float, line: Any = Any()): Any { t.bar.begins(line); assertTrue(t.bar.told(line, height)); t.bar.engineBarGone(line, true); return line }

    private fun goes(a: MainActivity, t: Tab, y: Float, zoom: Float = 2f) { val other = zoom != t.scrollZoom; t.scrollZoom = zoom; a.onMoved(t, y * zoom, other, true); letRun(48) }

    /** Where the accent bar stands on the screen, in pixels, at its place beside the page's right edge; null: none. */
    private fun bar(a: MainActivity, name: String = "bar"): IntRange? {
        val f = java.io.File("build/trial/$name.png").also { it.parentFile!!.mkdirs(); it.delete() }
        a.window.decorView.captureRoboImage(f.path)
        val b = BitmapFactory.decodeFile(f.path)
        val v = a.geckoView!!; val at = IntArray(2).also { v.getLocationInWindow(it) }
        val x = (at[0] + v.width - (FireScrollBarSpec.EDGE.value + FireScrollBarSpec.WIDE.value / 2) * unit(a)).toInt()
        val on = (0 until b.height).filter { b.getPixel(x, it) == accent }
        return if (on.isEmpty()) null else on.first()..on.last()
    }

    private fun seen(a: MainActivity): Pair<Float, Float> { val v = a.geckoView!!; val at = IntArray(2).also { v.getLocationInWindow(it) }; val (from, high) = a.seenOfPage(v.height, a.barsSlide.on); return at[1] + from to high }

    private fun standsRight(a: MainActivity, t: Tab, y: Float, height: Float, zoom: Float, what: String) {
        val got = bar(a); assertNotNull("$what: a bar", got)
        val (top, high) = seen(a); val u = unit(a)
        val (from, _) = a.seenOfPage(a.geckoView!!.height, a.barsSlide.on)
        val way = high - 2 * FireScrollBarSpec.ENDS.value * u
        val whole = height * zoom
        val long = (way * high / whole).coerceAtLeast(FireScrollBarSpec.LEAST.value * u)
        val begins = top + FireScrollBarSpec.ENDS.value * u + (way - long) * ((y * zoom + from) / (whole - high)).coerceIn(0f, 1f)
        assertEquals("$what: begins", begins, got!!.first.toFloat(), 4f)
        assertEquals("$what: long", long, (got.last - got.first + 1).toFloat(), 6f)
    }

    /** Pixels for one of the app's units. Only the sliding bars know it, so it is kept for where they don't slide. */
    private var known = 1f
    private fun unit(a: MainActivity): Float { if (a.barsSlide.unit != 1f) known = a.barsSlide.unit; return known }

    // --- without the app

    @Test fun neverBothNeverNone() {
        val b = PageBar(); val one = Any()
        assertFalse("nothing is known: the engine's", b.ours)
        b.moved(100f, 500f, 2f); assertEquals(0, b.state.moves)
        b.begins(one); assertFalse("the script runs, but no height", b.ours)
        assertFalse("no height is none", b.told(one, 0f)); assertFalse(b.told(one, Float.NaN)); assertFalse(b.told(one, -3f)); assertFalse(b.told(one, Float.POSITIVE_INFINITY))
        assertFalse(b.ours)
        assertTrue("now the engine's may go", b.told(one, 4000f)); assertFalse("it isn't gone yet", b.ours)
        b.moved(100f, 500f, 2f); assertEquals("so ours isn't drawn", 0, b.state.moves)
        b.engineBarGone(one, false); assertFalse("it didn't go", b.ours)
        b.engineBarGone(one, true); assertTrue(b.ours)
        assertFalse("only asked for once", b.told(one, 5000f))
        b.ends(one); assertFalse("the script is gone: the engine's", b.ours); assertEquals(0f, b.height, 0f)
        assertFalse("and says nothing any more", b.told(one, 9000f)); b.engineBarGone(one, true); assertFalse(b.ours)
    }

    @Test fun anOlderPageCountsNoMore() {
        val b = PageBar(); val old = Any(); val new = Any()
        b.begins(old); b.told(old, 4000f); b.engineBarGone(old, true)
        b.begins(new); assertFalse(b.ours)
        b.told(new, 900f); b.engineBarGone(new, true)
        b.told(old, 7777f); b.ends(old)
        assertTrue("the old one's end doesn't touch the new one", b.ours); assertEquals(900f, b.height, 0f)
    }

    @Test fun oneUnit() {
        val b = PageBar(); val l = Any()
        b.begins(l); b.told(l, 1000f); b.engineBarGone(l, true)
        b.moved(600f, 500f, 2f)
        assertEquals(2000f, b.state.whole, 0f); assertEquals(600f, b.state.at, 0f); assertEquals(500f, b.state.seen, 0f)
        b.moved(1500f, 500f, 5f); assertEquals("zoomed in", 5000f, b.state.whole, 0f)
        b.told(l, 1200f); assertEquals("it grows while zoomed in", 6000f, b.state.whole, 0f)
        val moves = b.state.moves
        b.told(l, 1400f); assertEquals("growing doesn't show it", moves, b.state.moves)
    }

    @Test fun whatItSays() {
        val b = PageBar(); val l = Any()
        assertTrue(b.says(), b.says().endsWith("height unknown · the engine's bar"))
        b.begins(l); b.told(l, 4321f); assertTrue(b.says(), b.says().endsWith("height 4321 px · the engine's bar"))
        b.engineBarGone(l, true); assertTrue(b.says(), b.says().endsWith("height 4321 px · Wildfire's bar"))
    }

    // --- on the real screen

    private fun standsOnPage(controller: Boolean) = onAPage(controller) { a, t ->
        goes(a, t, 300f); assertNull("no script: none of ours", bar(a))
        script(t, 6000f); letRun(48); assertNull("not before the page moves", bar(a))
        goes(a, t, 400f); standsRight(a, t, 400f, 6000f, 2f, "with the bars")
        goes(a, t, 2500f); standsRight(a, t, 2500f, 6000f, 2f, "in the middle")
        a.barsHidden = true; letRun(300); goes(a, t, 2600f); standsRight(a, t, 2600f, 6000f, 2f, "the bars are away")
        goes(a, t, 2600f, 4f); standsRight(a, t, 2600f, 6000f, 4f, "zoomed in")
        t.bar.told(lineOf(t), 12000f); letRun(300); goes(a, t, 2601f, 4f); standsRight(a, t, 2601f, 12000f, 4f, "it grew")
        letRun(FireScrollBarSpec.STAY_MS + 50); assertNull("without animations it is gone at once", bar(a))
    }
    private fun lineOf(t: Tab): Any = org.robolectric.util.ReflectionHelpers.getField(t.bar, "line")

    @Test fun standsSideways() = standsOnPage(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun standsFourToThree() = standsOnPage(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun standsSquare() = standsOnPage(true)
    @Test @Config(qualifiers = UPRIGHT) fun standsUpright() = standsOnPage(false)

    @Test fun barsThatNeverGo() = onAPage { a, t ->
        unit(a); a.prefs.hideBars = false; a.settingsVersion++; letRun(300)
        assertFalse(a.barsSlide.on)
        script(t, 6000f); goes(a, t, 1000f); standsRight(a, t, 1000f, 6000f, 2f, "the page ends at the bars")
    }

    @Test fun hintsOverThePage() = onAPage(set = { it.hintMode = HINTS_CURSOR }) { a, t ->
        script(t, 6000f); a.hintsOver = 0f; goes(a, t, 1000f)
        val without = a.seenOfPage(a.geckoView!!.height, a.barsSlide.on).second
        a.hintsOver = 80f; goes(a, t, 1100f)
        assertEquals(without - 80f, a.seenOfPage(a.geckoView!!.height, a.barsSlide.on).second, 0.5f)
        standsRight(a, t, 1100f, 6000f, 2f, "above the hints")
    }

    /** At the end of a page the bars go while it stands still: then one sees more of it, and the bar reaches its end. */
    @Test fun theBarsGoAtTheEnd() = onAPage { a, t ->
        val v = a.geckoView!!.height
        script(t, 1000f); val end = (2000f - v) / 2f
        goes(a, t, end - 5f); goes(a, t, end); val before = bar(a)!!
        a.barsHidden = true; letRun(400)
        val after = bar(a)!!; val (top, high) = seen(a)
        assertEquals("the page's own end", top + high - FireScrollBarSpec.ENDS.value * unit(a), after.last.toFloat() + 1, 4f)
        assertTrue("$before $after", after.last > before.last)
        standsRight(a, t, end, 1000f, 2f, "at the end")
    }

    @Test fun aNewPage() = onAPage { a, t ->
        val old = script(t, 6000f); goes(a, t, 1000f); assertNotNull(bar(a))
        a.onPageStarts(t); letRun(48); assertNull("a new page: nothing", bar(a))
        // it still loads, and the old page is still there and can be scrolled
        goes(a, t, 1100f); assertNotNull("never none", bar(a))
        t.bar.ends(old); letRun(48); assertNull(bar(a))
        goes(a, t, 50f); assertNull("the new one hasn't told its height", bar(a))
        script(t, 3000f); goes(a, t, 60f); standsRight(a, t, 60f, 3000f, 2f, "the new page")
    }

    @Test fun eachTabHasItsOwn() = onAPage { a, t ->
        script(t, 6000f); goes(a, t, 1000f); assertNotNull(bar(a))
        val two = a.browser.open("", private = true); open(a, two)
        assertNull("another tab", bar(a))
        t.scrollZoom = 2f; a.onMoved(t, 2600f, false, true); letRun(48); assertNull("the first one moves unseen", bar(a))
        script(two, 2000f); goes(a, two, 300f); standsRight(a, two, 300f, 2000f, 2f, "a private tab")
        a.browser.current = a.browser.tabs.indexOf(t); letRun(100)
        assertNull("coming back is no movement", bar(a))
        goes(a, t, 1400f); standsRight(a, t, 1400f, 6000f, 2f, "the first one again")
    }

    @Test fun notUnderWhatLiesOverThePage() = onAPage { a, t ->
        script(t, 6000f)
        fun away(what: String, open: () -> Unit, close: () -> Unit) {
            goes(a, t, 1000f); assertNotNull("before $what", bar(a))
            open(); letRun(48); assertNull("under $what", bar(a))
            goes(a, t, 1200f); assertNull("under $what, moved", bar(a))
            letRun(1200); close(); letRun(400); assertNull("after $what: no movement, no bar", bar(a))
        }
        away("the quick menu", { a.overlay = Overlay.MENU }, { a.overlay = Overlay.NONE })
        away("the tab view", { a.overlay = Overlay.TABS }, { a.overlay = Overlay.NONE })
        away("Settings", { a.overlay = Overlay.SETTINGS }, { a.overlay = Overlay.NONE })
        away("a window", { a.dialog = Dlg.Downloads }, { a.dialog = null })
        away("a video on the full screen", { t.fullscreen = true }, { t.fullscreen = false })
        goes(a, t, 1000f); t.url = ""; letRun(100); assertNull("Wildfire's own pages have none", bar(a))
    }

    @Test fun fadesWithAnimations() = onAPage(animations = true) { a, t ->
        script(t, 6000f); goes(a, t, 1000f); assertNotNull(bar(a))
        letRun(600); assertNotNull("it stays 0.8 s", bar(a))
        letRun(300 + 150); assertNull("on its way out it isn't the full colour", bar(a))
        letRun(400); assertNull(bar(a))
    }

    @Test fun aShortPageHasNone() = onAPage { a, t ->
        script(t, 100f); goes(a, t, 1f); assertNull(bar(a))
    }

    @Test fun takesNoTouchAndNoFocus() = onAPage { a, t ->
        val before = items(a).size
        script(t, 6000f); goes(a, t, 1000f); assertNotNull(bar(a))
        assertEquals("nothing to press or to focus", before, items(a).size)
        val v = a.geckoView!!; val at = IntArray(2).also { v.getLocationInWindow(it) }
        var got = 0
        v.setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) got++; true }
        val b = bar(a)!!
        tap(a, androidx.compose.ui.geometry.Offset(at[0] + v.width - 8f * unit(a), (b.first + b.last) / 2f))
        assertEquals("a finger on it goes to the page", 1, got)
    }

    @Test fun inTheLineForDiagnostics() = onAPage(set = { it.diag = true }) { a, t ->
        fun line() = nodes(a).flatMap { words(it) }.firstOrNull { "Scroll bar:" in it }
        letRun(50); assertTrue("${line()}", line()!!.endsWith("height unknown · the engine's bar"))
        script(t, 6000f); letRun(50); assertTrue("${line()}", line()!!.endsWith("height 6000 px · Wildfire's bar"))
        t.url = ""; letRun(50); assertNull("not on Wildfire's own pages", line())
    }

    /** What the extension may do, and where it runs: read from the files that go into the app. */
    @Test fun whatTheExtensionMayDo() {
        val m = org.json.JSONObject(java.io.File("src/main/assets/scrollbar/manifest.json").readText())
        fun org.json.JSONArray.all() = (0 until length()).map { getString(it) }
        assertEquals(listOf("geckoViewAddons", "nativeMessaging", "nativeMessagingFromContent", "http://*/*", "https://*/*"), m.getJSONArray("permissions").all())
        val s = m.getJSONArray("content_scripts"); assertEquals(1, s.length())
        assertEquals(listOf("http://*/*", "https://*/*"), s.getJSONObject(0).getJSONArray("matches").all())
        assertFalse("no frames", s.getJSONObject(0).getBoolean("all_frames"))
        for (no in listOf("web_accessible_resources", "externally_connectable", "optional_permissions")) assertFalse(no, m.has(no))
        assertEquals(ScrollScript.ID, m.getJSONObject("browser_specific_settings").getJSONObject("gecko").getString("id"))
        val js = java.io.File("src/main/assets/scrollbar/height.js").readText()
        for (no in listOf("location", "innerText", "textContent", "innerHTML", "storage", "fetch", "XMLHttp", "postMessage(\"", "window.postMessage", "\"message\"", "cookie", "title")) assertFalse("the script uses $no", no in js)
    }
}
