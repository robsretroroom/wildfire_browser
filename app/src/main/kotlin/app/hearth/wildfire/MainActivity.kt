package app.hearth.wildfire

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import org.mozilla.geckoview.ScreenLength
import kotlin.math.abs
import kotlin.math.sign

enum class Overlay { NONE, TABS, MENU, BOOKMARKS, ADDRESS, SETTINGS, LICENCES, PROMPT }

/**
 * Wildfire's one screen. The page fills it; the tab panel, quick menu, bookmarks, address bar and settings open over it.
 *
 * The controller: on a page the D-pad jumps from link to link (as Tab and Shift+Tab), the left stick moves a free cursor,
 * the right stick scrolls. In everything Wildfire draws itself, the D-pad and the left stick move the focus. See README.md.
 */
class MainActivity : ComponentActivity(), Browser.Events {
    lateinit var prefs: Prefs
    lateinit var browser: Browser

    var look by mutableStateOf(Look(palette(ThemeMode.DARK, 0), false))
    var overlay by mutableStateOf(Overlay.NONE)
    var prompt by mutableStateOf<Pair<Tab, PagePrompt>?>(null)
    var message by mutableStateOf<String?>(null)
    private var messageUntil = 0L
    /** Bumped whenever a setting changes, so the settings screen draws the new values. */
    var settingsVersion by mutableIntStateOf(0)

    // the tab panel: normal or private tabs, and which card has the focus
    var tabsPrivate by mutableStateOf(false)
    var focusedTab: Tab? = null
    var focusedBookmark: Bookmark? = null
    var licencesScroll: ((Int) -> Unit)? = null

    // the cursor, in the page's pixels
    var geckoView: GeckoView? = null
    var cursorX by mutableFloatStateOf(200f)
    var cursorY by mutableFloatStateOf(200f)
    var cursorVisible by mutableStateOf(false)
    /** The last input came from a controller (true) or from touch (false). A phone held upright shows touch buttons instead of hints. */
    var controller by mutableStateOf(true)
    private var pressing = false
    private var cursorIdleSince = 0L
    private var touchDown = 0L

    // what the sticks and held buttons are doing right now
    private var lx = 0f; private var ly = 0f; private var rx = 0f; private var ry = 0f
    private var shoulderHeld = 0
    private var l2Down = false; private var r2Down = false
    private val dpadHeld = mutableSetOf<Int>()
    private var hatX = 0; private var hatY = 0
    private var stickDir = 0
    private var stickNext = 0L

    private val themeListener: () -> Unit = { updateLook() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        look = resolveLook(prefs)
        controller = hasGamepad()
        browser = Browser(this, prefs, this)
        browser.restore()
        intent?.dataString?.let { if (it.startsWith("http")) browser.open(it, private = false) }
        HearthTheme.addListener(themeListener)
        setContent {
            CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look) {
                BrowserScreen(this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { if (it.startsWith("http")) { overlay = Overlay.NONE; browser.open(it, private = false) } }
    }

    override fun onResume() {
        super.onResume()
        HearthTheme.show(this, this, prefs)
    }

    override fun onPause() {
        super.onPause()
        HearthTheme.hide(this, this)
        browser.save()
    }

    override fun onDestroy() {
        HearthTheme.removeListener(themeListener)
        if (isFinishing) {
            browser.save()
            browser.closeAll()
            if (prefs.clearOnExit) { prefs.openTabs = ""; Engine.clearData() }
        }
        super.onDestroy()
    }

    fun updateLook() {
        look = resolveLook(prefs)
        settingsVersion++
    }

    // ---- what the screens call ----

    fun open(o: Overlay) {
        if (o == Overlay.TABS) tabsPrivate = browser.tab?.private == true
        overlay = o
        cursorVisible = false
    }

    fun close() {
        when (overlay) {
            Overlay.PROMPT -> answerPrompt(null)
            Overlay.LICENCES -> { overlay = Overlay.SETTINGS; return }
            else -> {}
        }
        overlay = Overlay.NONE
    }

    fun toast(text: String) {
        message = text
        messageUntil = SystemClock.uptimeMillis() + 2500
    }

    fun switchTo(t: Tab) {
        val i = browser.tabs.indexOf(t)
        if (i >= 0) browser.current = i
        overlay = Overlay.NONE
    }

    fun newTab(private: Boolean) {
        browser.open("", private)
        overlay = Overlay.NONE
    }

    fun go(typed: String) {
        val t = browser.tab ?: return
        browser.load(t, typed)
        overlay = Overlay.NONE
    }

    fun openUrl(url: String) {
        val t = browser.tab
        if (t == null) browser.open(url, private = false) else browser.load(t, url)
        overlay = Overlay.NONE
    }

    fun toggleBookmark() {
        val t = browser.tab ?: return
        if (t.isStart) return
        val list = prefs.bookmarks
        val saved = list.any { it.url == t.url }
        prefs.bookmarks = if (saved) list.filter { it.url != t.url } else list + Bookmark(t.label, t.url)
        toast(if (saved) "Removed from bookmarks" else "Saved to bookmarks")
        settingsVersion++
    }

    fun removeBookmark(b: Bookmark) {
        prefs.bookmarks = prefs.bookmarks.filter { it != b }
        settingsVersion++
    }

    fun share() {
        val t = browser.tab ?: return
        if (t.isStart) return
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url)
        runCatching { startActivity(Intent.createChooser(i, null)) }
    }

    fun textSize(step: Int) {
        prefs.textSize = if (step == 0) 100 else (prefs.textSize + step).coerceIn(50, 200)
        Engine.applyLook(prefs)
        toast("Text size ${prefs.textSize}%")
        settingsVersion++
    }

    fun answerPrompt(answer: Any?) {
        val (_, p) = prompt ?: return
        prompt = null
        if (overlay == Overlay.PROMPT) overlay = Overlay.NONE
        when (p) {
            is PagePrompt.Message -> p.done()
            is PagePrompt.Question -> p.answer(answer == true)
            is PagePrompt.Choice -> p.pick(answer as? PagePrompt.Option)
        }
    }

    /** A button pressed by touching its hint: goes the same way as the controller's own press. */
    fun press(key: String) {
        val code = when (key) {
            "A" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
            "B" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
            "X" -> KeyEvent.KEYCODE_BUTTON_X
            "Y" -> KeyEvent.KEYCODE_BUTTON_Y
            "L1" -> KeyEvent.KEYCODE_BUTTON_L1
            "R1" -> KeyEvent.KEYCODE_BUTTON_R1
            "L2" -> KeyEvent.KEYCODE_BUTTON_L2
            "R2" -> KeyEvent.KEYCODE_BUTTON_R2
            "L3" -> KeyEvent.KEYCODE_BUTTON_THUMBL
            "R3" -> KeyEvent.KEYCODE_BUTTON_THUMBR
            "START" -> KeyEvent.KEYCODE_BUTTON_START
            "SELECT" -> KeyEvent.KEYCODE_BUTTON_SELECT
            else -> return
        }
        val now = SystemClock.uptimeMillis()
        pressing = true
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        pressing = false
    }

    private fun hasGamepad(): Boolean = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) controller = false
        return super.dispatchTouchEvent(ev)
    }

    // ---- Browser.Events ----

    override fun onPrompt(tab: Tab, prompt: PagePrompt) {
        if (tab != browser.tab) {
            // a page in the background may not ask: answer as if Back was pressed
            when (prompt) {
                is PagePrompt.Message -> prompt.done()
                is PagePrompt.Question -> prompt.answer(false)
                is PagePrompt.Choice -> prompt.pick(null)
            }
            return
        }
        this.prompt = tab to prompt
        overlay = Overlay.PROMPT
    }

    override fun onMessage(text: String) = toast(text)

    override fun onFullscreen(on: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        WindowCompat.setDecorFitsSystemWindows(window, !on)
        if (on) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            c.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ---- the controller ----

    /** Whether the page is on screen and takes the buttons: no panel open and not the start page. */
    private val onPage get() = overlay == Overlay.NONE && browser.tab?.isStart == false

    private fun isController(ev: KeyEvent): Boolean {
        val d = ev.device ?: return true
        if (d.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK) != 0) return true
        return d.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC
    }

    /** The D-pad cursor: hold L1 or R1. "Auto" turns it on only when no stick is connected. */
    private fun dpadCursorAllowed(): Boolean = when (prefs.cursorMode) {
        1 -> true
        2 -> false
        else -> !hasStick()
    }

    private fun hasStick(): Boolean = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        d.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK && d.getMotionRange(MotionEvent.AXIS_X) != null
    }

    private fun translated(ev: KeyEvent, code: Int) = KeyEvent(ev.downTime, ev.eventTime, ev.action, code, ev.repeatCount, ev.metaState)

    override fun dispatchKeyEvent(ev: KeyEvent): Boolean {
        val code = ev.keyCode
        val down = ev.action == KeyEvent.ACTION_DOWN
        val first = down && ev.repeatCount == 0
        val confirm = if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        val back = if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        val isDpad = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

        // the system's back gesture or key
        if (code == KeyEvent.KEYCODE_BACK) {
            if (overlay != Overlay.NONE) { if (first) close(); return true }
            val t = browser.tab
            if (t != null && t.fullscreen) { if (first) t.session.exitFullScreen(); return true }
            if (t != null && t.canBack) { if (first) t.session.goBack(); return true }
            return super.dispatchKeyEvent(ev)
        }
        if (!isController(ev) && !isDpad) return super.dispatchKeyEvent(ev)
        if (!pressing && ev.device != null && !controller) controller = true

        when (code) {
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                shoulderHeld = (if (down) shoulderHeld or bit(code) else shoulderHeld and bit(code).inv())
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (first) when (overlay) {
                    Overlay.TABS -> close()
                    Overlay.NONE -> open(Overlay.TABS)
                    else -> {}
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                if (first) when (overlay) {
                    Overlay.MENU -> close()
                    Overlay.NONE -> open(Overlay.MENU)
                    else -> {}
                }
                return true
            }
        }

        if (overlay != Overlay.NONE) return overlayKey(ev, code, down, first, confirm, back)

        // the start page: Wildfire's own tiles, moved through like a panel
        if (browser.tab?.isStart != false) {
            when (code) {
                confirm -> return super.dispatchKeyEvent(translated(ev, KeyEvent.KEYCODE_DPAD_CENTER))
                back -> return true
                KeyEvent.KEYCODE_BUTTON_X -> { if (first) open(Overlay.ADDRESS); return true }
                KeyEvent.KEYCODE_BUTTON_Y -> { if (first) open(Overlay.BOOKMARKS); return true }
            }
            return super.dispatchKeyEvent(ev)
        }

        return pageKey(ev, code, down, first, confirm, back, isDpad)
    }

    private fun bit(code: Int) = if (code == KeyEvent.KEYCODE_BUTTON_L1) 1 else 2

    private fun overlayKey(ev: KeyEvent, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int): Boolean {
        when (code) {
            back -> { if (first) close(); return true }
            confirm -> return super.dispatchKeyEvent(translated(ev, KeyEvent.KEYCODE_DPAD_CENTER))
        }
        when (overlay) {
            Overlay.TABS -> when (code) {
                KeyEvent.KEYCODE_BUTTON_X -> { if (first) focusedTab?.let { browser.close(it) }; return true }
                KeyEvent.KEYCODE_BUTTON_Y -> { if (first) newTab(tabsPrivate); return true }
                KeyEvent.KEYCODE_BUTTON_L2 -> { if (first) tabsPrivate = false; return true }
                KeyEvent.KEYCODE_BUTTON_R2 -> { if (first) tabsPrivate = true; return true }
            }
            Overlay.BOOKMARKS -> when (code) {
                KeyEvent.KEYCODE_BUTTON_Y -> { if (first) close(); return true }
                KeyEvent.KEYCODE_BUTTON_X -> { if (first) focusedBookmark?.let { removeBookmark(it) }; return true }
            }
            Overlay.LICENCES -> when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> { if (down) licencesScroll?.invoke(-1); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { if (down) licencesScroll?.invoke(1); return true }
            }
            else -> {}
        }
        return super.dispatchKeyEvent(ev)
    }

    private fun pageKey(ev: KeyEvent, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int, isDpad: Boolean): Boolean {
        val t = browser.tab ?: return true
        if (isDpad) {
            if (shoulderHeld != 0 && dpadCursorAllowed()) {
                // D-pad cursor: the frame loop moves it while the direction is held
                if (down) dpadHeld += code else dpadHeld -= code
                showCursor()
                return true
            }
            if (down) {
                cursorVisible = false
                val backwards = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_LEFT
                pageKeyPress(t, KeyEvent.KEYCODE_TAB, if (backwards) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
            }
            return true
        }
        when (code) {
            confirm, KeyEvent.KEYCODE_BUTTON_THUMBL -> {
                if (cursorVisible) {
                    if (first) touch(MotionEvent.ACTION_DOWN)
                    if (!down) touch(MotionEvent.ACTION_UP)
                } else if (code == confirm && first) {
                    pageKeyPress(t, KeyEvent.KEYCODE_ENTER, 0)
                }
                return true
            }
            back -> {
                if (first) when {
                    t.fullscreen -> t.session.exitFullScreen()
                    t.canBack -> t.session.goBack()
                    else -> toast("This is the first page of the tab")
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X -> { if (first) open(Overlay.ADDRESS); return true }
            KeyEvent.KEYCODE_BUTTON_Y -> { if (first) open(Overlay.BOOKMARKS); return true }
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> {
                val left = code == KeyEvent.KEYCODE_BUTTON_L2
                if (left) l2Down = down else r2Down = down
                if (first) {
                    if (l2Down && r2Down) textSize(0) else textSize(if (left) -10 else 10)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_THUMBR -> { if (first) t.session.panZoomController.scrollToTop(); return true }
        }
        return true
    }

    private fun pageKeyPress(t: Tab, code: Int, meta: Int) {
        val now = SystemClock.uptimeMillis()
        val input = t.session.textInput
        input.onKeyDown(code, KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        input.onKeyUp(code, KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val joystick = ev.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!joystick || ev.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(ev)
        lx = dead(ev.getAxisValue(MotionEvent.AXIS_X)); ly = dead(ev.getAxisValue(MotionEvent.AXIS_Y))
        rx = dead(ev.getAxisValue(MotionEvent.AXIS_Z)); ry = dead(ev.getAxisValue(MotionEvent.AXIS_RZ))
        // a D-pad that reports itself as a hat: turn it into D-pad keys
        val hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X).let { if (abs(it) > 0.5f) sign(it).toInt() else 0 }
        val hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y).let { if (abs(it) > 0.5f) sign(it).toInt() else 0 }
        if (hx != hatX) { hatKey(hatX, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, false); hatX = hx; hatKey(hx, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, true) }
        if (hy != hatY) { hatKey(hatY, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, false); hatY = hy; hatKey(hy, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, true) }
        if (lx != 0f || ly != 0f) cursorIdleSince = SystemClock.uptimeMillis()
        // a real tilt or D-pad press, not the stick's noise at rest
        if (!controller && (lx != 0f || ly != 0f || rx != 0f || ry != 0f || hx != 0 || hy != 0)) controller = true
        return true
    }

    private fun hatKey(v: Int, neg: Int, pos: Int, down: Boolean) {
        if (v == 0) return
        val now = SystemClock.uptimeMillis()
        dispatchKeyEvent(KeyEvent(now, now, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, if (v < 0) neg else pos, 0))
    }

    private fun dead(v: Float) = if (abs(v) < 0.18f) 0f else v

    private fun showCursor() {
        if (!cursorVisible) {
            val v = geckoView
            if (v != null && (cursorX > v.width || cursorY > v.height)) { cursorX = v.width / 2f; cursorY = v.height / 2f }
            cursorVisible = true
        }
        cursorIdleSince = SystemClock.uptimeMillis()
    }

    /** Called once a frame by the screen. [dt] in seconds. */
    fun frame(dt: Float) {
        val now = SystemClock.uptimeMillis()
        if (message != null && now > messageUntil) message = null
        val v = geckoView

        if (!onPage) {
            // in panels and on the start page the left stick moves the focus, like the D-pad
            stickNavigate(now)
            return
        }
        val t = browser.tab ?: return
        if (v == null) return

        // the cursor: left stick, or the D-pad while L1 or R1 is held
        var mx = lx; var my = ly
        if (dpadHeld.isNotEmpty()) {
            if (KeyEvent.KEYCODE_DPAD_LEFT in dpadHeld) mx -= 0.7f
            if (KeyEvent.KEYCODE_DPAD_RIGHT in dpadHeld) mx += 0.7f
            if (KeyEvent.KEYCODE_DPAD_UP in dpadHeld) my -= 0.7f
            if (KeyEvent.KEYCODE_DPAD_DOWN in dpadHeld) my += 0.7f
            if (shoulderHeld == 0) dpadHeld.clear()
        }
        if (mx != 0f || my != 0f) {
            showCursor()
            val speed = (700f + 450f * prefs.cursorSpeed) * resources.displayMetrics.density / 2.5f
            // a light tilt moves slowly for precise aiming, a full tilt fast
            cursorX += mx * abs(mx) * speed * dt
            cursorY += my * abs(my) * speed * dt
            var edgeScroll = 0f
            if (cursorY < 0f) { edgeScroll = cursorY; cursorY = 0f }
            if (cursorY > v.height - 1f) { edgeScroll = cursorY - (v.height - 1f); cursorY = v.height - 1f }
            cursorX = cursorX.coerceIn(0f, v.width - 1f)
            if (edgeScroll != 0f) scroll(t, 0f, edgeScroll)
            hover(v)
        } else if (cursorVisible && now - cursorIdleSince > 4000 && touchDown == 0L) {
            cursorVisible = false
        }

        // scrolling: right stick, further tilt scrolls faster
        if (rx != 0f || ry != 0f) {
            val speed = (900f + 700f * prefs.scrollSpeed) * resources.displayMetrics.density / 2.5f
            scroll(t, rx * abs(rx) * speed * dt, ry * abs(ry) * speed * dt)
        }
    }

    private fun scroll(t: Tab, dx: Float, dy: Float) {
        t.session.panZoomController.scrollBy(
            ScreenLength.fromPixels(dx.toDouble()), ScreenLength.fromPixels(dy.toDouble()), PanZoomController.SCROLL_BEHAVIOR_AUTO,
        )
    }

    private fun stickNavigate(now: Long) {
        val dir = when {
            ly < -0.6f && abs(ly) >= abs(lx) -> KeyEvent.KEYCODE_DPAD_UP
            ly > 0.6f && abs(ly) >= abs(lx) -> KeyEvent.KEYCODE_DPAD_DOWN
            lx < -0.6f -> KeyEvent.KEYCODE_DPAD_LEFT
            lx > 0.6f -> KeyEvent.KEYCODE_DPAD_RIGHT
            else -> 0
        }
        if (dir == 0) { stickDir = 0; return }
        if (dir != stickDir) { stickDir = dir; stickNext = now + 380 } else if (now < stickNext) return else stickNext = now + 110
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, dir, 0))
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, dir, 0))
    }

    /** A touch at the cursor: down when the button goes down, up when it comes up, so pressing and holding works too. */
    private fun touch(action: Int) {
        val v = geckoView ?: return
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) touchDown = now
        if (touchDown == 0L) return
        val ev = MotionEvent.obtain(touchDown, now, action, cursorX, cursorY, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        v.dispatchTouchEvent(ev)
        ev.recycle()
        if (action == MotionEvent.ACTION_UP) touchDown = 0L
        cursorIdleSince = now
    }

    /** Tells the page where the cursor is, so menus that open on hover open. */
    private fun hover(v: GeckoView) {
        val now = SystemClock.uptimeMillis()
        if (touchDown != 0L) {
            val ev = MotionEvent.obtain(touchDown, now, MotionEvent.ACTION_MOVE, cursorX, cursorY, 0)
            ev.source = InputDevice.SOURCE_TOUCHSCREEN
            v.dispatchTouchEvent(ev)
            ev.recycle()
            return
        }
        val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_MOVE, cursorX, cursorY, 0)
        ev.source = InputDevice.SOURCE_MOUSE
        v.dispatchGenericMotionEvent(ev)
        ev.recycle()
    }
}
