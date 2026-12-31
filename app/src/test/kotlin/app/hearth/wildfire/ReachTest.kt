package app.hearth.wildfire

import android.view.KeyEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the page's menu can do, by the words on it. */
private val OF_THE_PAGE = listOf(
    "Reload", "Bookmark", "Back", "Forward", "Open in Example", "Find in page", "Reader view", "Less", "More", "Translate page", "Desktop site",
    "Controller to the page", "Share", "Add to home screen",
)
private val OF_WILDFIRE = listOf("Settings", "Bookmarks", "History", "Downloads", "New private tab", "Text size")
private val OF_THE_DEVICE = listOf("Brightness", "Volume", "Wi-Fi", "Bluetooth", "Do not disturb", "Rotation lock", "Theme", "Keep awake", "Android settings")
private val OF_THE_ACCESS = listOf("Allow restricted settings", "Turn on Wildfire")
private val OF_THE_NOTIFICATIONS = listOf("Pause", "Next", "Max", "Clear all")

/** What may stand in Settings in place of the menu, and what stands there then. Everything else has to be in the menu. */
private val IN_SETTINGS = mapOf("Theme" to "AMOLED") + OF_THE_ACCESS.associateWith { it }

/**
 * Every action of the quick menu can be reached: with a controller by real presses of the D-pad, L1 and R1, by touch in view of a finger. It
 * may stand in the menu, or in Settings and the window its row opens. An action may move; when one is missing, this fails.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class ReachTest : RealApp() {
    /** What the D-pad leads to from the item that has the focus now: all of it, or until everything in [want] is found. */
    private fun walk(a: MainActivity, where: String, want: Collection<String>): Set<String> {
        val first = focused()
        assertTrue("$where: nothing has the focus", first != null)
        val found = linkedMapOf(first!!.id to words(first))
        val next = ArrayDeque(listOf(first.id))
        while (next.isNotEmpty()) {
            // the newest first, and its way down last: so it goes on where it is
            val from = next.removeLast()
            for (way in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN)) {
                if (found.values.flatten().containsAll(want)) return found.values.flatten().toSet()
                if (focused()?.id != from) {
                    rule.onNode(SemanticsMatcher("the one before") { it.id == from }).performSemanticsAction(SemanticsActions.RequestFocus)
                    letRun(0)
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
            letRun(0)
            val n = one.fetchSemanticsNode()
            if (onScreen(a, n.boundsInRoot)) words(n) else emptyList()
        }.toSet()
    }

    /** What the menu holds, tab by tab, until everything in [want] is found. */
    private fun menu(a: MainActivity, controller: Boolean, want: Collection<String>): Set<String> {
        a.openMenu()
        letRun(400)
        assertTrue("the menu is open", a.qamSlide.fullyOpen)
        val all = linkedSetOf<String>()
        if (controller) {
            val start = a.qamTab
            var turns = 0
            do { all += walk(a, "${a.qamTab}", want - all); a.key(KeyEvent.KEYCODE_BUTTON_R1); letRun(50) } while (a.qamTab != start && turns++ < 10 && !all.containsAll(want))
        } else {
            val panel = hasTestTag("quick menu")
            for (tab in QamTab.entries) {
                if (all.containsAll(want)) break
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
        if (a.dialog != null) { all += if (controller) walk(a, "the window of Notification access", OF_THE_ACCESS) else look(a, null); a.closeDialog(); letRun(300) }
        a.settingsBack(); a.settingsBack()
        letRun(200)
        assertEquals(Overlay.NONE, a.overlay)
        return all
    }

    private fun everyActionIsReached(controller: Boolean) = inApp(controller) { a ->
        val t = a.browser.tab!!
        /** [rows]: what Settings has. What stands there is not looked for in the menu. */
        fun has(where: String, want: List<String>, rows: Set<String>) {
            val inMenu = want.filter { IN_SETTINGS[it] !in rows }
            val found = menu(a, controller, inMenu)
            assertEquals("$where: can't be reached", emptyList<String>(), inMenu.filter { it !in found })
        }
        t.url = "https://example.org/"; t.canBack = true; t.canForward = true; t.zoom = 2f
        t.app = "Example" to android.content.Intent(android.content.Intent.ACTION_VIEW)
        letRun(200)
        val rows = settings(a, controller)
        has("on a page", OF_THE_PAGE + OF_WILDFIRE + OF_THE_DEVICE + OF_THE_ACCESS, rows)
        t.progress = 50
        has("while it loads", listOf("Stop loading"), emptySet())
        t.progress = 100
        // with access, music and one notification
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", a.packageName)
        Notifs.connected = true
        Notifs.media = MediaInfo("none.music", "Music", "Lo-fi", "Chill Hop", null, true, 65_000, 180_000, 0, 1f)
        Notifs.items = listOf(NItem("one", "none.one", "Discord", "Max", "Up for co-op?", 0L, false, null, true))
        has("the notifications", OF_THE_NOTIFICATIONS + "(only an icon)", emptySet())
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", "")
        Notifs.connected = false; Notifs.media = null; Notifs.items = emptyList()
        t.url = ""; t.app = null
        letRun(200)
        has("on the start page", OF_WILDFIRE + OF_THE_DEVICE + OF_THE_ACCESS, rows)
        assertNull(a.dialog)
    }

    @Test @Config(qualifiers = WIDE) fun sidewaysWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = WIDE) fun sidewaysByTouch() = everyActionIsReached(false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun fourToThreeWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun fourToThreeByTouch() = everyActionIsReached(false)
    @Test @Config(qualifiers = UPRIGHT) fun uprightWithAController() = everyActionIsReached(true)
    @Test @Config(qualifiers = UPRIGHT) fun uprightByTouch() = everyActionIsReached(false)
}
