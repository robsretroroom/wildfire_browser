package app.hearth.wildfire

import android.view.KeyEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A handheld, a 4:3 one and a phone, as Android names them: the real app makes its own units. */
private const val WIDE = "w830dp-h467dp-land-xhdpi"
private const val FOUR_TO_THREE = "w622dp-h467dp-land-xhdpi"
private const val UPRIGHT = "w411dp-h891dp-port-xhdpi"

/** What the page's menu can do, by the words on it. */
private val OF_THE_PAGE = listOf(
    "Reload", "Bookmark", "Back", "Forward", "Open in Example", "Find in page", "Reader view", "Less", "More", "Translate page", "Desktop site",
    "Controller to the page", "Share", "Add to home screen",
)
private val OF_WILDFIRE = listOf("Settings", "Bookmarks", "History", "Downloads", "New private tab", "Text size")
private val OF_THE_DEVICE = listOf("Brightness", "Volume", "Wi-Fi", "Bluetooth", "Do not disturb", "Rotation lock", "Theme", "Keep awake", "Android settings")
private val OF_THE_ACCESS = listOf("Allow restricted settings", "Turn on Wildfire")
private val OF_THE_NOTIFICATIONS = listOf("Pause", "Next", "Max", "Clear all")

/** Where a row of the menu can be a row of Settings: what stands there. */
private val IN_SETTINGS = mapOf("Theme" to "AMOLED")

/**
 * Every action of the quick menu can be reached: with a controller by real presses of the D-pad, L1 and R1, by touch in view of a finger. It
 * may stand in the menu, or in Settings and the window its row opens. An action may move; when one is missing, this fails.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class ReachTest {
    @get:Rule
    val rule = createComposeRule()

    private fun letRun(ms: Long) {
        rule.mainClock.autoAdvance = false
        repeat((ms / 16).toInt() + 1) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16)); rule.mainClock.advanceTimeBy(16) }
    }

    /** The real app, used with a [controller] or by touch. */
    private fun inApp(controller: Boolean, test: (MainActivity) -> Unit) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        Prefs(app).also { it.animations = false; it.setupDone = true; it.tourDone = true; it.layoutMode = if (controller) 1 else 2 }
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(!controller)
        MainActivity.ownClock = false
        MainActivity.gamepad = true
        val c = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        try { letRun(300); test(c.get()) } finally {
            c.pause().stop().destroy()
            MainActivity.ownClock = true; MainActivity.gamepad = null
            Notifs.connected = false; Notifs.items = emptyList(); Notifs.media = null
        }
    }

    private fun MainActivity.key(code: Int) {
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        letRun(16)
    }

    /** What is written on an item, or read out for its icon. */
    private fun words(n: SemanticsNode): List<String> =
        (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).ifEmpty { listOf("(only an icon)") }

    private fun focused(): SemanticsNode? = rule.onAllNodes(isFocused() and hasClickAction()).fetchSemanticsNodes().lastOrNull()

    /** Everything the D-pad leads to from the item that has the focus now. */
    private fun walk(a: MainActivity, where: String): Set<String> {
        val first = focused()
        assertTrue("$where: nothing has the focus", first != null)
        val found = linkedMapOf(first!!.id to words(first))
        val next = ArrayDeque(listOf(first.id))
        while (next.isNotEmpty()) {
            val from = next.removeFirst()
            for (way in listOf(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT)) {
                if (focused()?.id != from) {
                    rule.onNode(SemanticsMatcher("the one before") { it.id == from }).performSemanticsAction(SemanticsActions.RequestFocus)
                    letRun(16)
                }
                a.key(way)
                val to = focused()
                assertTrue("$where: the focus is lost after ${found[from]}", to != null)
                if (to!!.id !in found) { found[to.id] = words(to); next += to.id }
            }
        }
        return found.values.flatten().toSet()
    }

    private fun onScreen(a: MainActivity, r: Rect) = r.left >= -1f && r.top >= -1f && r.right <= a.window.decorView.width + 1f && r.bottom <= a.window.decorView.height + 1f && r.width > 1f && r.height > 1f

    /** Everything in the menu's open tab, or in the open window, that a finger can bring into view. */
    private fun look(a: MainActivity, inside: SemanticsMatcher?): Set<String> {
        val which = hasClickAction().let { if (inside == null) it else it and hasAnyAncestor(inside) }
        return rule.onAllNodes(which).fetchSemanticsNodes().map { it.id }.flatMap { id ->
            val one = rule.onNode(SemanticsMatcher("one of them") { it.id == id })
            // what stands above the list has nothing to scroll
            runCatching { one.performScrollTo() }
            letRun(16)
            val n = one.fetchSemanticsNode()
            if (onScreen(a, n.boundsInRoot)) words(n) else emptyList()
        }.toSet()
    }

    private fun tap(a: MainActivity, n: SemanticsNode) {
        val at = n.boundsInWindow.center
        val now = android.os.SystemClock.uptimeMillis()
        for (what in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            val e = android.view.MotionEvent.obtain(now, now, what, at.x, at.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
            a.dispatchTouchEvent(e); e.recycle()
            letRun(16)
        }
        letRun(100)
    }

    /** What the menu holds, tab by tab. */
    private fun menu(a: MainActivity, controller: Boolean): Set<String> {
        a.openMenu()
        letRun(400)
        assertTrue("the menu is open", a.qamSlide.fullyOpen)
        val all = linkedSetOf<String>()
        if (controller) {
            val start = a.qamTab
            var turns = 0
            do { all += walk(a, "${a.qamTab}"); a.key(KeyEvent.KEYCODE_BUTTON_R1); letRun(100) } while (a.qamTab != start && turns++ < 10)
        } else {
            val panel = hasTestTag("quick menu")
            for (tab in QamTab.entries) {
                val button = rule.onAllNodes(hasContentDescription(tab.label) and hasClickAction() and hasAnyAncestor(panel)).fetchSemanticsNodes().firstOrNull() ?: continue
                tap(a, button)
                assertEquals("a tap on its round button opens it", tab, a.qamTab)
                all += look(a, panel)
            }
        }
        a.leaveMenu()
        letRun(300)
        return all
    }

    /** The rows of all pages of Settings, and what stands in the window of "Notification access". */
    private fun settings(a: MainActivity, controller: Boolean): Set<String> {
        val all = linkedSetOf<String>()
        a.openSettings()
        letRun(200)
        for (page in SettingsPages.cards.indices) {
            a.openSettingsPage(page)
            letRun(300)
            all += rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().flatMap { words(it) }
        }
        a.openSettingsPage(SettingsPages.SYSTEM)
        letRun(300)
        val row = rule.onNode(hasText("Notification access") and hasClickAction())
        row.performScrollTo()
        letRun(100)
        if (controller) { row.performSemanticsAction(SemanticsActions.RequestFocus); letRun(50); a.key(KeyEvent.KEYCODE_BUTTON_A) } else tap(a, row.fetchSemanticsNode())
        letRun(300)
        if (a.dialog != null) { all += if (controller) walk(a, "the window of Notification access") else look(a, null); a.closeDialog(); letRun(300) }
        a.settingsBack(); a.settingsBack()
        letRun(200)
        assertEquals(Overlay.NONE, a.overlay)
        return all
    }

    private fun everyActionIsReached(controller: Boolean) = inApp(controller) { a ->
        val t = a.browser.tab!!
        fun has(where: String, want: List<String>, found: Set<String>, inSettings: Set<String>) {
            val missing = want.filter { it !in found && (IN_SETTINGS[it] ?: it) !in inSettings }
            assertEquals("$where: can't be reached", emptyList<String>(), missing)
        }
        t.url = "https://example.org/"; t.canBack = true; t.canForward = true; t.zoom = 2f
        t.app = "Example" to android.content.Intent(android.content.Intent.ACTION_VIEW)
        letRun(200)
        val rows = settings(a, controller)
        has("on a page", OF_THE_PAGE + OF_WILDFIRE + OF_THE_DEVICE + OF_THE_ACCESS, menu(a, controller), rows)
        t.progress = 50
        has("while it loads", listOf("Stop loading"), menu(a, controller), emptySet())
        t.progress = 100
        // with access, music and one notification
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", a.packageName)
        Notifs.connected = true
        Notifs.media = MediaInfo("none.music", "Music", "Lo-fi", "Chill Hop", null, true, 65_000, 180_000, 0, 1f)
        Notifs.items = listOf(NItem("one", "none.one", "Discord", "Max", "Up for co-op?", 0L, false, null, true))
        has("the notifications", OF_THE_NOTIFICATIONS + "(only an icon)", menu(a, controller), emptySet())
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", "")
        Notifs.connected = false; Notifs.media = null; Notifs.items = emptyList()
        t.url = ""; t.app = null
        letRun(200)
        has("on the start page", OF_WILDFIRE + OF_THE_DEVICE + OF_THE_ACCESS, menu(a, controller), rows)
        assertNull(a.dialog)
    }

    @Test @Config(qualifiers = WIDE) fun sidewaysWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = WIDE) fun sidewaysByTouch() = everyActionIsReached(false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun fourToThreeWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun fourToThreeByTouch() = everyActionIsReached(false)
    @Test @Config(qualifiers = UPRIGHT) fun uprightWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = UPRIGHT) fun uprightByTouch() = everyActionIsReached(false)
}
