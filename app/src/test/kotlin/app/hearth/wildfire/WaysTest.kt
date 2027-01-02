package app.hearth.wildfire

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.hearth.wildfire.firelight.FireSound
import app.hearth.wildfire.firelight.FireStill
import app.hearth.wildfire.firelight.FireUpdateAnswer
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val B = KeyEvent.KEYCODE_BUTTON_B
private const val A = KeyEvent.KEYCODE_BUTTON_A
/** Android's own: the gesture or the button. */
private const val BACK = KeyEvent.KEYCODE_BACK
private const val START = KeyEvent.KEYCODE_BUTTON_START

/** The ways through the real app, with real presses and a finger: out of it, through the quick menu, the tour, its windows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = WIDE, application = android.app.Application::class)
class WaysTest : RealApp() {
    private fun says(a: MainActivity, text: String) = nodes(a).any { text in words(it) }
    private fun item(a: MainActivity, text: String): SemanticsNode = items(a).last { text in words(it) }
    private fun onFocus(a: MainActivity) = focused(a)?.let { words(it) }
    private fun event(a: MainActivity, what: Int, code: Int, repeat: Int = 0): Boolean = a.dispatchKeyEvent(KeyEvent(0, 0, what, code, repeat)).also { letRun(0) }
    private fun draw(a: MainActivity, name: String) = a.window.decorView.captureRoboImage("build/screens/$name.png")
    private fun page(a: MainActivity) { a.browser.tab!!.let { it.url = "https://example.org/"; it.progress = 100; it.canBack = false }; letRun(200) }

    // ---- closing ----

    /** From here no step back is left: what B and Android's back do, alone and one after the other. */
    private fun closes(a: MainActivity, where: String) {
        fun asks(first: Int) {
            a.key(first)
            assertEquals("$where: who asked", first == B, a.closing?.b)
            letRun(100)
            if (first == B) assertTrue("$where: the words after B", says(a, "Press") && says(a, "again to close Wildfire"))
            else assertTrue("$where: the words after Android's back", says(a, "Go back again to close Wildfire"))
            assertEquals("$where: not yet", 0, MainActivity.leaves)
        }
        for (first in listOf(B, BACK)) {
            // it goes by itself after 3 seconds, and the next press asks anew
            asks(first)
            letRun(2500)
            assertNotNull("$where: 3 seconds", a.closing)
            letRun(700)
            assertNull("$where: no longer", a.closing)
            assertFalse(says(a, "again to close Wildfire") || says(a, "Go back again to close Wildfire"))
            // any other press takes it away
            asks(first)
            a.key(KeyEvent.KEYCODE_BUTTON_THUMBL)
            assertNull("$where: another press", a.closing)
            // any tap, too
            asks(first)
            tap(a, Offset(2f, 2f))
            assertNull("$where: a tap", a.closing)
            for (second in listOf(B, BACK)) {
                asks(first)
                assertTrue(event(a, KeyEvent.ACTION_DOWN, second))
                assertEquals("$where: not while it is held, the release would reach the app behind", 0, MainActivity.leaves)
                assertTrue(event(a, KeyEvent.ACTION_UP, second))
                assertEquals("$where: closed", 1, MainActivity.leaves)
                assertNull(a.closing)
                assertFalse("only to the back", a.isFinishing)
                MainActivity.leaves = 0
            }
        }
    }

    @Test fun closesOnTheStartPage() = inApp(true) { a -> a.browser.tab!!.url = ""; letRun(200); val tabs = a.browser.tabs.toList(); closes(a, "the start page"); assertEquals(tabs, a.browser.tabs.toList()) }
    @Test fun closesOnTheFirstPage() = inApp(true) { a -> page(a); closes(a, "the first page"); assertEquals("https://example.org/", a.browser.tab!!.url) }
    @Test fun closesOnTheSetupsFirstStep() = inApp(true, set = { it.setupDone = false; it.setupStep = 0 }) { a ->
        assertTrue(a.setup)
        closes(a, "the setup")
        // from the second step B goes back to the first, without a message
        a.prefs.setupStep = 1; a.settingsVersion++; letRun(300)
        a.key(B)
        assertEquals(0, a.prefs.setupStep); assertNull(a.closing)
    }
    /** By touch there is no B, only Android's back. */
    @Test @Config(qualifiers = UPRIGHT) fun closesByTouch() = inApp(false) { a ->
        a.browser.tab!!.url = ""; letRun(200)
        a.key(BACK); letRun(100)
        assertTrue(says(a, "Go back again to close Wildfire"))
        a.key(BACK)
        assertEquals(1, MainActivity.leaves)
    }

    /** Run again from Settings, the setup's first step has no message and doesn't close. */
    @Test fun setupAgainDoesNotClose() = inApp(true) { a ->
        a.startSetup(); letRun(300)
        for (code in listOf(B, BACK, B)) a.key(code)
        assertNull(a.closing); assertEquals(0, MainActivity.leaves); assertTrue(a.setup)
    }

    /** B never stops a page that loads: it goes one step back, and where none is left it asks. The hint always says "Back". */
    @Test fun backWhileAPageLoads() = inApp(true) { a ->
        page(a)
        val t = a.browser.tab!!
        t.progress = 40; letRun(200)
        assertTrue(t.loading)
        assertTrue("the hint", says(a, "B, Back")); assertFalse(says(a, "B, Stop"))
        for (code in listOf(B, BACK)) {
            t.canBack = false
            a.key(code); assertNotNull("asks", a.closing)
            a.key(KeyEvent.KEYCODE_BUTTON_THUMBL)
            t.canBack = true
            a.key(code); assertNull("a step is left", a.closing)
            assertTrue("it still loads", t.loading)
        }
        assertEquals(0, MainActivity.leaves)
    }

    /** What is open closes first, one step for each press of either kind. */
    @Test fun oneStepAtATime() = inApp(true) { a ->
        page(a)
        for (code in listOf(B, BACK)) {
            a.openSettings(); a.openSettingsPage(0); letRun(200)
            a.dialog = Dlg.Access; letRun(200)
            a.key(code); assertNull(a.dialog); assertEquals(Overlay.SETTINGS, a.overlay)
            a.key(code); assertFalse(a.settingsDetail); assertEquals(Overlay.SETTINGS, a.overlay)
            a.key(code); assertEquals(Overlay.NONE, a.overlay); assertNull(a.closing)
            letRun(300)
        }
    }

    private fun link(from: String?) = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org/")).also { if (from != null) it.putExtra(Intent.EXTRA_REFERRER, Uri.parse("android-app://$from")) }

    /** A page another app opened: the first press goes back there, without a message, with both. */
    @Test fun backToTheAppWithTheLink() {
        for (code in listOf(B, BACK)) inApp(true, link("com.example.mail")) { a ->
            letRun(200)
            a.browser.tab!!.canBack = true
            a.key(code); assertEquals("a step is left", 0, MainActivity.leaves)
            a.browser.tab!!.canBack = false
            assertTrue(event(a, KeyEvent.ACTION_DOWN, code)); assertNull("no message", a.closing); assertEquals(0, MainActivity.leaves)
            assertTrue(event(a, KeyEvent.ACTION_UP, code)); assertEquals(1, MainActivity.leaves)
            MainActivity.leaves = 0
            // another tab is not that app's
            a.newTab(false); a.browser.tab!!.canBack = false; letRun(200)
            a.key(code); assertNotNull(a.closing); assertEquals(0, MainActivity.leaves)
        }
    }

    /** A start from Hearth or the home screen asks as always. */
    @Test fun startsAreNoLinks() {
        val pm = shadowOf(org.robolectric.RuntimeEnvironment.getApplication().packageManager)
        val home = ComponentName("com.example.launcher", "com.example.launcher.Home")
        pm.addActivityIfNotPresent(home)
        pm.addIntentFilterForActivity(home, IntentFilter(Intent.ACTION_MAIN).also { it.addCategory(Intent.CATEGORY_HOME); it.addCategory(Intent.CATEGORY_DEFAULT) })
        for (from in listOf("app.hearth.home", "com.example.launcher")) inApp(true, link(from)) { a ->
            letRun(200)
            a.browser.tab!!.canBack = false
            a.key(B)
            assertNotNull("from $from", a.closing); assertEquals(0, MainActivity.leaves)
        }
    }

    private fun drawsMessage(name: String, setup: Boolean) {
        // before the app starts, or it would draw the real time
        fixedClock = "16:48" to 82
        try { inApp(true, set = { it.setupDone = !setup; it.setupStep = 0; it.accent = accentNames.indexOf("Orange") }) { a ->
            if (!setup) a.browser.tab!!.url = ""
            letRun(300)
            a.key(B); letRun(100)
            // whole on the screen, and never on the setup's large buttons
            val at = nodes(a).last { "again to close Wildfire" in words(it) }.boundsInWindow
            assertTrue("$at", at.left >= 0 && at.right <= a.window.decorView.width)
            if (setup) assertTrue("$at", at.bottom <= item(a, "Next").boundsInWindow.top)
            draw(a, "real_closing_$name")
            if (!setup) { letRun(3200); a.key(BACK); letRun(100); draw(a, "real_closing_${name}_android") }
        } } finally { fixedClock = null }
    }
    @Test @Config(qualifiers = WIDE) fun messageSideways() = drawsMessage("start", false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun messageOnFourToThree() = drawsMessage("start_43", false)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun messageOnASquare() = drawsMessage("start_11", false)
    @Test @Config(qualifiers = UPRIGHT) fun messageUpright() = drawsMessage("start_phone", false)
    @Test @Config(qualifiers = WIDE) fun messageInTheSetup() = drawsMessage("setup", true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun messageInTheSetupOnFourToThree() = drawsMessage("setup_43", true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun messageInTheSetupOnASquare() = drawsMessage("setup_11", true)
    @Test @Config(qualifiers = UPRIGHT) fun messageInTheSetupUpright() = drawsMessage("setup_phone", true)

    // ---- the quick menu ----

    private fun access(a: MainActivity, on: Boolean) {
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", if (on) a.packageName else "")
        Notifs.connected = on
        a.settingsVersion++
        letRun(300)
    }

    private fun menu(a: MainActivity) { a.openMenu(); letRun(400); assertTrue(a.qamSlide.fullyOpen) }

    private fun menuWays() = inApp(true) { a ->
        fun round() = QamTab.entries.filter { t -> items(a).any { words(it) == listOf(t.label) && it.config.getOrNull(SemanticsProperties.ContentDescription) != null } }
        fun inMenu() = generateSequence(focused(a)) { it.parent }.any { it.config.getOrNull(SemanticsProperties.TestTag) == "quick menu" }
        for (notes in listOf(false, true)) for (onPage in listOf(true, false)) {
            if (onPage) page(a) else { a.browser.tab!!.url = ""; letRun(200) }
            access(a, notes)
            val want = listOfNotNull(QamTab.PAGE.takeIf { onPage }, QamTab.WILDFIRE, QamTab.QUICK, QamTab.NOTIFICATIONS.takeIf { notes })
            repeat(2) {
                menu(a)
                // always there, whichever tab was used last
                assertEquals(if (onPage) QamTab.PAGE else QamTab.WILDFIRE, a.qamTab)
                assertEquals(listOf(if (onPage) "Reload" else "Settings"), onFocus(a)?.take(1))
                assertEquals("the round buttons", want, round())
                assertEquals(want, a.qamTabs)
                val seen = want.map { a.key(KeyEvent.KEYCODE_BUTTON_R1); a.qamTab }
                assertEquals("R1", want.drop(1) + want.first(), seen)
                val back = want.map { a.key(KeyEvent.KEYCODE_BUTTON_L1); a.qamTab }
                assertEquals("L1", want.reversed(), back)
                a.key(KeyEvent.KEYCODE_BUTTON_R1)
                a.leaveMenu(); letRun(300)
            }
        }
        // a tab goes away while it is open: Quick settings, and the focus stays in the menu
        page(a); access(a, true)
        Notifs.items = listOf(NItem("one", "none.one", "Discord", "Max", "Up for co-op?", 0L, false, null, true))
        menu(a)
        while (a.qamTab != QamTab.NOTIFICATIONS) a.key(KeyEvent.KEYCODE_BUTTON_R1)
        a.key(if (a.compact) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_LEFT)
        access(a, false)
        assertEquals(QamTab.QUICK, a.qamTab); assertTrue("the focus: ${onFocus(a)}", inMenu())
        a.leaveMenu(); letRun(300)
        menu(a)
        assertEquals(QamTab.PAGE, a.qamTab)
        a.browser.tab!!.url = ""; letRun(300)
        assertEquals(QamTab.QUICK, a.qamTab); assertTrue("the focus: ${onFocus(a)}", inMenu())
        a.leaveMenu(); letRun(300)
    }
    @Test @Config(qualifiers = WIDE) fun menuWaysSideways() = menuWays()
    @Test @Config(qualifiers = FOUR_TO_THREE) fun menuWaysOnFourToThree() = menuWays()
    @Test @Config(qualifiers = UPRIGHT) fun menuWaysUpright() = menuWays()

    /** Reload becomes Stop loading and back while the menu is open: the focus stays on that tile, and nothing moves. */
    private fun loadingInTheMenu() = inApp(true) { a ->
        page(a)
        menu(a)
        fun places() = listOf("Bookmark", "Back", "Forward", "Find in page").map { n -> item(a, n).boundsInWindow }
        val at = item(a, "Reload").boundsInWindow
        val rest = places()
        assertEquals(listOf("Reload"), onFocus(a))
        repeat(2) {
            a.browser.tab!!.progress = 30; letRun(300)
            assertEquals("the focus", listOf("Stop loading"), onFocus(a))
            assertEquals("the tile", at, item(a, "Stop loading").boundsInWindow); assertEquals("the others", rest, places())
            a.browser.tab!!.progress = 100; letRun(300)
            assertEquals("the focus", listOf("Reload"), onFocus(a))
            assertEquals("the tile", at, item(a, "Reload").boundsInWindow); assertEquals("the others", rest, places())
        }
        // all four are equally high
        assertEquals(1, listOf("Reload", "Bookmark", "Back", "Forward").map { item(a, it).size.height }.distinct().size)
    }
    @Test @Config(qualifiers = WIDE) fun loadingInTheMenuSideways() = loadingInTheMenu()
    @Test @Config(qualifiers = FOUR_TO_THREE) fun loadingInTheMenuOnFourToThree() = loadingInTheMenu()
    @Test @Config(qualifiers = SQUARE_SCREEN) fun loadingInTheMenuOnASquare() = loadingInTheMenu()
    @Test @Config(qualifiers = UPRIGHT) fun loadingInTheMenuUpright() = loadingInTheMenu()

    /** The D-pad among the four: in one row on 4:3, two by two elsewhere, and down from the lowest row to "Find in page". */
    private fun fourByDpad(inOneRow: Boolean) = inApp(true) { a ->
        page(a)
        a.browser.tab!!.let { it.canBack = true; it.canForward = true; it.app = null }
        menu(a)
        fun go(key: Int, to: String) { a.key(key); letRun(100); assertEquals(to, onFocus(a)?.first()) }
        val up = KeyEvent.KEYCODE_DPAD_UP; val down = KeyEvent.KEYCODE_DPAD_DOWN; val left = KeyEvent.KEYCODE_DPAD_LEFT; val right = KeyEvent.KEYCODE_DPAD_RIGHT
        assertEquals("Reload", onFocus(a)?.first())
        go(right, "Bookmark")
        if (inOneRow) {
            go(right, "Back"); go(right, "Forward"); go(left, "Back"); go(left, "Bookmark"); go(left, "Reload")
            for (n in 0..3) { go(down, "Find in page"); putFocus(item(a, listOf("Reload", "Bookmark", "Back", "Forward")[n])) }
        } else {
            go(down, "Forward"); go(left, "Back"); go(up, "Reload"); go(down, "Back"); go(right, "Forward"); go(up, "Bookmark"); go(left, "Reload")
            go(down, "Back"); go(down, "Find in page")
            putFocus(item(a, "Forward")); go(down, "Find in page")
        }
    }
    @Test @Config(qualifiers = WIDE) fun fourByDpadSideways() = fourByDpad(false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun fourByDpadOnFourToThree() = fourByDpad(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun fourByDpadOnASquare() = fourByDpad(false)
    @Test @Config(qualifiers = UPRIGHT) fun fourByDpadUpright() = fourByDpad(false)

    /** On every tab of the real menu no text is cut with "…" and no word is broken in two, whatever state its rows are in. */
    private fun nothingIsCut(controller: Boolean) = inApp(controller) { a ->
        val cut = linkedSetOf<String>()
        fun look(where: String) {
            fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap { all(it) }
            val root = (a.composeView as androidx.compose.ui.node.RootForTest).semanticsOwner.unmergedRootSemanticsNode
            val texts = all(all(root).first { it.config.getOrNull(SemanticsProperties.TestTag) == "quick menu" }).filter { SemanticsActions.GetTextLayoutResult in it.config }
            assertTrue("$where: ${texts.size} texts", texts.size > 3)
            for (n in texts) {
                val r = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(r)
                val t = r[0]; val s = t.layoutInput.text.text
                val short = (0 until t.lineCount).any { t.isLineEllipsized(it) } || t.didOverflowHeight || t.lineCount == 1 && t.multiParagraph.intrinsics.maxIntrinsicWidth > t.size.width + 1f
                val broken = (0 until t.lineCount - 1).any { !s[t.getLineEnd(it) - 1].isWhitespace() }
                if (short || broken) cut += "$where: $s (${t.multiParagraph.intrinsics.maxIntrinsicWidth.toInt()} in ${t.size.width}, ${t.lineCount} lines)"
            }
        }
        page(a)
        access(a, true)
        Notifs.media = MediaInfo("none.music", "Music", "Lo-fi", "Chill Hop", null, true, 65_000, 180_000, 0, 1f)
        Notifs.items = listOf(NItem("one", "none.one", "Discord", "Max", "Up for co-op?", 0L, false, null, true))
        val t = a.browser.tab!!
        t.canBack = true; t.zoom = 5f; t.pageLang = "pt"; t.app = "Example" to Intent(Intent.ACTION_VIEW)
        for (state in 0..2) {
            t.progress = if (state == 1) 30 else 100
            t.translated = state == 2; t.desktop = state == 2
            menu(a)
            for (tab in a.qamTabs) { a.qamTab = tab; letRun(300); look("$tab") }
            if (state == 0) { a.qamTab = QamTab.PAGE; letRun(200); a.toggleBookmark(); letRun(300); look("saved") }
            a.leaveMenu(); letRun(300)
        }
        t.url = ""; letRun(200); menu(a); look("the start page"); a.leaveMenu(); letRun(300)
        assertEquals("cut", emptyList<String>(), cut.toList())
    }
    @Test @Config(qualifiers = WIDE) fun nothingIsCutSideways() = nothingIsCut(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun nothingIsCutOnFourToThree() = nothingIsCut(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun nothingIsCutOnASquare() = nothingIsCut(true)
    @Test @Config(qualifiers = UPRIGHT) fun nothingIsCutUpright() = nothingIsCut(false)
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun nothingIsCutOnAPhoneSideways() = nothingIsCut(false)

    @Test fun downloadsInWords() = assertEquals(listOf("Nothing is downloading", "1 download running", "2 downloads running"), listOf(0, 1, 2).map(::downloadsLine))

    /** A tap on L1 does what L1 does, one on R1 what R1 does, in the menu, the settings and the licences. */
    @Test fun tapsOnTwoKeys() = inApp(true) { a ->
        fun tapKey(first: Boolean, label: String) {
            val at = nodes(a).last { "L1 or R1, $label" in words(it) }.boundsInWindow
            tap(a, Offset(at.left + at.width * (if (first) 0.1f else 0.45f), at.center.y)); letRun(300)
        }
        page(a)
        menu(a)
        tapKey(false, "Tab"); assertEquals(QamTab.WILDFIRE, a.qamTab)
        tapKey(true, "Tab"); assertEquals(QamTab.PAGE, a.qamTab)
        tapKey(true, "Tab"); assertEquals(QamTab.QUICK, a.qamTab)
        a.leaveMenu(); letRun(300)
        a.openSettings(); a.openSettingsPage(1); letRun(300)
        tapKey(false, "Page"); assertEquals(2, a.settingsPage)
        tapKey(true, "Page"); assertEquals(1, a.settingsPage)
        a.settingsBack(); a.settingsBack(); letRun(300)
        a.dialog = Dlg.Licences(); letRun(500)
        fun at() = nodes(a).mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }.maxByOrNull { it.maxValue() }!!.value()
        assertEquals(0f, at())
        tapKey(false, "Scroll"); letRun(1500); assertTrue(at() > 0f)
        tapKey(true, "Scroll"); letRun(1500); assertEquals(0f, at())
    }

    /** A window opened by a finger: a tap on the hint "A" presses something in it, never what lies behind it. */
    @Test fun tapOnTheHintStaysInTheWindow() = inApp(true) { a ->
        fun tapA() { tap(a, nodes(a).last { n -> words(n).any { it.startsWith("A, ") } }); letRun(300) }
        page(a)
        val tabs = a.browser.tabs.size
        menu(a)
        tap(a, item(a, "Wildfire")); assertEquals(QamTab.WILDFIRE, a.qamTab)
        // the list is moved until the row is in view, as a finger would
        generateSequence(item(a, "Text size")) { it.parent }.first { SemanticsActions.ScrollBy in it.config }.config[SemanticsActions.ScrollBy].action?.invoke(0f, 2000f); letRun(700)
        tap(a, item(a, "Text size")); letRun(300)
        assertTrue(a.dialog is Dlg.Pick)
        val size = a.prefs.textSize
        tapA()
        assertNull("its choice was taken", a.dialog); assertEquals(size, a.prefs.textSize)
        assertEquals("the menu behind it is as it was", Overlay.MENU to QamTab.WILDFIRE, a.overlay to a.qamTab)
        assertEquals(tabs, a.browser.tabs.size)
        a.leaveMenu(); letRun(300)
        access(a, false)
        a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(300)
        val row = item(a, "Notification access")
        row.config[SemanticsActions.RequestFocus].action?.invoke(); letRun(500)
        tap(a, item(a, "Notification access")); letRun(300)
        assertTrue(a.dialog is Dlg.Access)
        while (shadowOf(a).nextStartedActivity != null) { }
        tapA()
        assertTrue("the window stays for the second step", a.dialog is Dlg.Access)
        assertTrue(shadowOf(a).nextStartedActivity?.action in listOf(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        assertEquals(Overlay.SETTINGS, a.overlay)
    }

    // ---- notification access ----

    /** Both steps from Settings, with a controller; back on the row that was left; and the window closes by itself once the access is there. */
    @Test fun notificationAccess() = inApp(true) { a ->
        access(a, false)
        a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(300)
        putFocus(item(a, "Notification access")); letRun(300)
        fun started(): String? { var last: Intent? = null; while (true) last = shadowOf(a).nextStartedActivity ?: return last?.action }
        started()
        a.key(A); letRun(300)
        assertTrue(a.dialog is Dlg.Access)
        assertTrue("${onFocus(a)}", "Allow restricted settings" in onFocus(a).orEmpty())
        a.key(A); assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started())
        a.key(KeyEvent.KEYCODE_DPAD_DOWN); assertTrue("${onFocus(a)}", "Turn on Wildfire" in onFocus(a).orEmpty())
        a.key(A); assertEquals(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, started())
        a.key(B); letRun(300)
        assertNull(a.dialog); assertTrue("back on its row: ${onFocus(a)}", "Notification access" in onFocus(a).orEmpty())
        // with the access Android's list opens at once
        a.key(A); letRun(300); assertTrue(a.dialog is Dlg.Access)
        android.provider.Settings.Secure.putString(a.contentResolver, "enabled_notification_listeners", a.packageName)
        org.robolectric.util.ReflectionHelpers.callInstanceMethod<Any?>(a, "onResume")
        letRun(300)
        assertNull("done: it closes", a.dialog); assertTrue("${onFocus(a)}", "Notification access" in onFocus(a).orEmpty())
        a.key(A); letRun(100); assertNull(a.dialog)
        assertEquals(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, started())
    }

    /** Back from a page inside a page, the focus is on the row that was left. */
    @Test fun backOnTheRowThatWasLeft() = inApp(true) { a ->
        a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(300)
        for (name in listOf("Licences", "About Wildfire")) {
            val row = items(a).lastOrNull { name in words(it) } ?: continue
            putFocus(row); letRun(500)
            a.key(A); letRun(500)
            assertNotNull(name, a.dialog)
            a.key(B); letRun(500)
            assertNull(a.dialog); assertTrue("$name: ${onFocus(a)}", name in onFocus(a).orEmpty())
        }
        assertTrue("the row of the licences is there", items(a).any { "Licences" in words(it) })
    }

    // ---- the tour ----

    private val cards = listOf("The address bar", "Moving around", "Tabs", "The quick menu", "Bookmarks")

    /** Start ends the tour on every card, also after going back one, and the page behind never gets that press. */
    @Test fun startEndsTheTour() = inApp(true) { a ->
        page(a)
        for (card in cards.indices) for (again in listOf(false, true)) {
            if (again && card == cards.lastIndex) continue
            a.startTour(); letRun(300)
            repeat(card + if (again) 1 else 0) { a.key(A); letRun(100) }
            if (again) { a.key(B); letRun(100) }
            assertTrue(cards[card], says(a, cards[card]))
            assertTrue(event(a, KeyEvent.ACTION_DOWN, START)); assertFalse("${cards[card]}: it ends", a.touring)
            assertTrue("held on", event(a, KeyEvent.ACTION_DOWN, START, 1))
            assertTrue("let go", event(a, KeyEvent.ACTION_UP, START))
            letRun(600)
            assertEquals("${cards[card]}: the page got it", Overlay.NONE, a.overlay); assertNull(a.dialog)
        }
        // the next press of Start is the page's again
        a.key(START); letRun(300)
        assertEquals(Overlay.TABS, a.overlay)
    }

    /** "Skip tour" is there once on every card but the last: as the hint with a controller, as a button by touch. No card lies over what it explains. */
    private fun tourCards(controller: Boolean) = inApp(controller) { a ->
        page(a)
        a.startTour(); letRun(300)
        for ((i, card) in cards.withIndex()) {
            assertTrue(card, says(a, card))
            val hint = nodes(a).count { "Start, Skip tour" in words(it) }
            val button = items(a).count { words(it) == listOf("Skip tour") }
            val last = i == cards.lastIndex
            assertEquals("$card: hint and button", (if (controller && !last) 1 else 0) to (if (!controller && !last) 1 else 0), hint to button)
            assertEquals("$card: Back", if (i > 0) 1 else 0, items(a).count { words(it) == listOf("Back") && it.boundsInWindow.height < a.window.decorView.height / 3f && isInCard(a, it) })
            // the card itself reaches a little further than its title and its buttons
            val title = nodes(a).last { card in words(it) && it.boundsInWindow.top > 0 }.boundsInWindow
            val go = item(a, if (last) "Start browsing" else "Next").boundsInWindow
            assertTrue("$card is whole", title.top >= 0 && go.bottom <= a.window.decorView.height && go.right <= a.window.decorView.width)
            val key = when (i) { 0 -> "address"; 2 -> "tabs"; 3 -> "menu"; 4 -> if (controller) null else "bookmarks"; else -> null }
            key?.let { a.tourRects[it] }?.let { r ->
                assertTrue("$card lies over $key: $r, from ${title.top} to ${go.bottom}", r.bottom <= title.top || r.top >= go.bottom)
            }
            if (controller) a.key(A) else tap(a, item(a, if (last) "Start browsing" else "Next"))
            letRun(200)
        }
        assertFalse(a.touring)
    }
    private fun isInCard(a: MainActivity, n: SemanticsNode): Boolean {
        val go = items(a).last { w -> words(w).let { it == listOf("Next") || it == listOf("Start browsing") } }.boundsInWindow
        return kotlin.math.abs(n.boundsInWindow.center.y - go.center.y) < 4f
    }
    @Test @Config(qualifiers = WIDE) fun tourSideways() = tourCards(true)
    @Test @Config(qualifiers = WIDE) fun tourSidewaysByTouch() = tourCards(false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun tourOnFourToThree() = tourCards(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun tourOnFourToThreeByTouch() = tourCards(false)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun tourOnASquare() = tourCards(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun tourOnASquareByTouch() = tourCards(false)
    @Test @Config(qualifiers = UPRIGHT) fun tourUpright() = tourCards(true)
    @Test @Config(qualifiers = UPRIGHT) fun tourUprightByTouch() = tourCards(false)
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun tourOnAPhoneSideways() = tourCards(false)

    // ---- the setup ----

    /** What "Confirm button" says before and after it is learned, and the space between the setup's cards. */
    @Test fun confirmButtonInTheSetup() = inApp(true, set = { it.setupDone = false; it.setupStep = 0 }) { a ->
        assertEquals(listOf("Confirm button", "Press here, then press the button you use to confirm"), words(item(a, "Confirm button")))
        putFocus(item(a, "Confirm button")); a.key(A); letRun(300)
        assertTrue(says(a, "Press the button you use to confirm") && says(a, "Then choose the letter on it."))
        assertNotNull(item(a, "Cancel"))
        a.key(A); letRun(300)
        assertEquals("its own letter is marked, the other has the coal", 0, (a.dialog as Dlg.Pick).selected)
        a.key(A); letRun(300)
        assertEquals(listOf("Confirm button", "A confirms. Press to change"), words(item(a, "Confirm button")))
        a.prefs.setupStep = 2; a.settingsVersion++; letRun(400)
        val u = item(a, "Skip").size.height / 56f
        val one = item(a, "Default browser").boundsInWindow; val two = item(a, "Notification access").boundsInWindow; val three = item(a, "Notifications").boundsInWindow
        assertEquals("beside each other", 24 * u, two.left - one.right, 1.5f)
        assertEquals("below each other", 12 * u, three.top - one.bottom, 1.5f)
    }

    // ---- rc18 ----

    /** While a tour runs a finger reaches nothing behind it, beside the card or on what is lit; the card's buttons and its hint work. */
    private fun tourKeepsTheFinger(controller: Boolean) = inApp(controller) { a ->
        page(a)
        val tabs = a.browser.tabs.toList()
        fun still(where: String, card: String) {
            assertTrue("$where: the tour ended", a.touring); assertTrue("$where: another card", says(a, card))
            assertNull("$where opened a window", a.dialog); assertEquals("$where opened something", Overlay.NONE, a.overlay)
            assertEquals(where, tabs, a.browser.tabs.toList()); assertFalse(a.findOpen)
        }
        a.startTour(); letRun(300)
        for ((i, card) in cards.withIndex()) {
            assertTrue(card, says(a, card))
            // what is lit, in the header and in the bar, and everything else there
            for ((key, at) in a.tourRects.toMap()) {
                val title = nodes(a).last { card in words(it) && it.boundsInWindow.top > 0 }.boundsInWindow
                val go = item(a, if (i == cards.lastIndex) "Start browsing" else "Next").boundsInWindow
                // the page lies under the card too: there the finger comes down in its corner
                val spot = if (key == "page") Offset(at.left + 6f, at.bottom - 6f) else at.center
                if (spot.y in title.top - 60f..go.bottom + 30f && spot.x in title.left - 60f..go.right + 60f) continue
                tap(a, spot); still("$card: a tap on $key", card)
            }
            val w = a.window.decorView.width.toFloat(); val h = a.window.decorView.height.toFloat()
            for (spot in listOf(Offset(3f, h / 2), Offset(w - 3f, h / 2))) { tap(a, spot); still("$card: a tap beside it", card) }
            if (i == 1) {
                tap(a, items(a).last { words(it) == listOf("Back") && isInCard(a, it) }); assertTrue("Back works", says(a, cards[0]))
                tap(a, item(a, "Next")); letRun(100)
            }
            if (i < cards.lastIndex) { tap(a, item(a, "Next")); letRun(200) }
        }
        tap(a, item(a, "Start browsing")); letRun(200)
        assertFalse(a.touring)
        // the tour's own hint, or its button
        a.touched = !controller
        a.startTour(); letRun(300)
        tap(a, if (controller) nodes(a).last { "Start, Skip tour" in words(it) } else item(a, "Skip tour")); letRun(200)
        assertFalse("Skip tour by finger", a.touring); assertEquals(Overlay.NONE, a.overlay)
    }
    @Test @Config(qualifiers = WIDE) fun tourKeepsTheFingerSideways() = tourKeepsTheFinger(true)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun tourKeepsTheFingerOnFourToThree() = tourKeepsTheFinger(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun tourKeepsTheFingerOnASquare() = tourKeepsTheFinger(true)
    @Test @Config(qualifiers = UPRIGHT) fun tourKeepsTheFingerUpright() = tourKeepsTheFinger(false)

    /** The key of a card is lit in the page's hint bar, never the one on the card itself. */
    @Test fun tourLightsTheBar() = inApp(true) { a ->
        page(a)
        val bar = a.tourRects.getValue("hint-Start")
        a.startTour(); letRun(300)
        for (card in cards) {
            assertEquals(card, bar, a.tourRects["hint-Start"])
            a.key(A); letRun(200)
        }
    }

    /** High windows end below the time, whatever the shape; the window of a list reaches the foot of its room, so it is a high one. */
    private fun belowTheTime() = inApp(true) { a ->
        a.prefs.bookmarks = List(30) { Bookmark("Page $it", "https://example.org/$it") }
        page(a)
        val time = nodes(a).filter { n -> words(n).any { Regex("\\d{1,2}:\\d{2}.*").matches(it) } }.maxOf { it.boundsInWindow.bottom }
        // a long list of bookmarks begins over the time (listsOverTheTime)
        for (open in listOf<() -> Unit>({ a.dialog = Dlg.Pick("Text size", textSizes.map { "$it%" }, 4) {} })) {
            open(); letRun(500)
            val title = nodes(a).last { w -> words(w).any { it == "Text size" } }.boundsInWindow
            val u = a.window.decorView.let { minOf(it.width, it.height) } / 420f
            assertTrue("the window starts at ${title.top - 22 * u}, the time ends at $time", title.top - 22 * u >= time - 1)
            a.closeDialog(); letRun(300)
        }
    }
    @Test @Config(qualifiers = WIDE) fun belowTheTimeSideways() = belowTheTime()
    @Test @Config(qualifiers = FOUR_TO_THREE) fun belowTheTimeOnFourToThree() = belowTheTime()
    @Test @Config(qualifiers = SQUARE_SCREEN) fun belowTheTimeOnASquare() = belowTheTime()
    @Test @Config(qualifiers = UPRIGHT) fun belowTheTimeUpright() = belowTheTime()

    /** The window for a value: A on the bar is Done; B, Cancel and a tap beside it bring the old value back; a finger moves it. */
    @Test fun volumeWindow() = inApp(true) { a ->
        page(a)
        val heard = mutableListOf<Int?>()
        var saved: Int? = null
        fun open() { heard.clear(); saved = null; a.dialog = Dlg.Slider("Sound volume", 60, { heard += it }) { saved = it }; letRun(300) }
        open(); a.key(KeyEvent.KEYCODE_DPAD_RIGHT); a.key(KeyEvent.KEYCODE_DPAD_RIGHT); a.key(A); letRun(200)
        assertEquals(70, saved); assertNull(a.dialog); assertEquals(listOf<Int?>(65, 70, null), heard)
        open(); a.key(KeyEvent.KEYCODE_DPAD_LEFT); a.key(B); letRun(200)
        assertNull("B", saved); assertNull(a.dialog); assertEquals(listOf<Int?>(55, null), heard)
        open(); a.key(KeyEvent.KEYCODE_DPAD_LEFT); tap(a, item(a, "Cancel")); letRun(200)
        assertNull("Cancel", saved); assertNull(a.dialog); assertNull(heard.last())
        open(); tap(a, Offset(4f, a.window.decorView.height / 2f)); letRun(200)
        assertNull("beside it", saved); assertNull(a.dialog)
        open()
        val bar = nodes(a).last { "Sound volume" in words(it) && SemanticsProperties.ProgressBarRangeInfo in it.config }.boundsInWindow
        tap(a, Offset(bar.left + bar.width * 0.3f, bar.center.y)); letRun(200)
        assertNotNull("a finger leaves it open", a.dialog); assertEquals(1, heard.size); assertTrue("${heard[0]}", heard[0]!! in 15..40)
        tap(a, item(a, "Done")); letRun(200)
        assertEquals(heard[0], saved)
    }

    /** "Press the button you use to confirm": Cancel works by touch, and Start is the way out with a controller. */
    @Test fun wayOutOfLearning() = inApp(true) { a ->
        page(a)
        a.dialog = Dlg.LearnConfirm; letRun(300)
        a.key(KeyEvent.KEYCODE_DPAD_DOWN); assertNotNull(a.dialog)
        a.key(START); letRun(200); assertNull(a.dialog); assertEquals(Overlay.NONE, a.overlay)
        a.dialog = Dlg.LearnConfirm; letRun(300)
        tap(a, item(a, "Cancel")); letRun(200); assertNull(a.dialog)
    }

    /** The text of a field is selected at first: what is typed takes its place. */
    @Test fun typingReplacesTheText() = inApp(true) { a ->
        page(a)
        a.dialog = Dlg.TextEntry("Rename Games", "Games", "Rename") {}; letRun(500)
        val field = nodes(a).last { SemanticsActions.SetText in it.config }
        assertEquals("Games", field.config[SemanticsProperties.EditableText].text)
        assertEquals(androidx.compose.ui.text.TextRange(0, 5), nodes(a).last { SemanticsActions.SetText in it.config }.config[SemanticsProperties.TextSelectionRange])
    }

    // ---- what Android has to allow ----

    private class Answer : org.mozilla.geckoview.GeckoSession.PermissionDelegate.Callback { var said: Boolean? = null; override fun grant() { said = true }; override fun reject() { said = false } }
    private val camera = arrayOf(android.Manifest.permission.CAMERA)

    /** A website wants the camera: Wildfire's window first, "Not now" says no, "Continue" lets Android ask; what is allowed already asks nobody. */
    @Test fun cameraForAWebsite() = inApp(true) { a ->
        page(a)
        val no = Answer()
        a.onAndroidPermissions(camera, no); letRun(300)
        assertEquals("Allow the camera?", (a.dialog as Dlg.Confirm).title)
        assertEquals("the way out has the focus: a website asked", listOf("Not now"), onFocus(a))
        assertNull(no.said); assertTrue("Android was not asked", a.prefs.asked.isEmpty())
        a.key(A); letRun(200); assertEquals(false, no.said); assertNull(a.dialog)
        a.onAndroidPermissions(camera, Answer()); letRun(300)
        tap(a, item(a, "Continue")); letRun(200)
        assertNull(a.dialog); assertEquals(setOf("camera"), a.prefs.asked); assertTrue(a.refused(Ask.CAMERA))
        shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).grantPermissions(*camera)
        assertTrue(a.allowed(Ask.CAMERA))
        val yes = Answer()
        a.onAndroidPermissions(camera, yes); letRun(100)
        assertEquals(true, yes.said); assertNull(a.dialog)
    }

    /** After a no Android is silent: the window leads to its settings, and the rows of "Access" say so. */
    @Test fun afterANo() = inApp(true) { a ->
        page(a)
        a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(300)
        fun row(name: String) = items(a).lastOrNull { words(it).firstOrNull() == name }?.let { words(it) }
        assertNull("nobody asked yet", row("Camera")); assertEquals(listOf("Default browser", "Opens links from other apps"), row("Default browser")?.take(2))
        a.prefs.asked = setOf("camera", "browser", "quiet"); a.settingsVersion++; letRun(300)
        for (name in listOf("Camera", "Default browser", "Do not disturb", "Notification access")) {
            // the default browser is a choice, no permission
            assertEquals(name, "Allow in Android settings", row(name)?.get(1)); assertTrue("$name: ${row(name)}", (if (name == "Default browser") "Off" else "Not allowed") in row(name).orEmpty())
        }
        a.settingsBack(); a.settingsBack(); letRun(300)
        val no = Answer()
        a.onAndroidPermissions(camera, no); letRun(300)
        assertEquals("Wildfire may not use the camera", (a.dialog as Dlg.Confirm).title); assertEquals(false, no.said)
        while (shadowOf(a).nextStartedActivity != null) { }
        tap(a, item(a, "Open settings")); letRun(200)
        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(a).nextStartedActivity?.action)
    }

    /** From Settings a window says first what it is for; in the setup the step does. Next no longer makes Android ask. */
    @Test fun askedInTheSetup() = inApp(true, set = { it.setupDone = false; it.setupStep = 1 }) { a ->
        tap(a, item(a, "Next")); letRun(300)
        assertEquals(2, a.prefs.setupStep); assertTrue("nobody was asked", a.prefs.asked.isEmpty()); assertNull(a.dialog)
        putFocus(item(a, "Notifications")); a.key(A); letRun(200)
        assertNull("the step says it", a.dialog); assertEquals(setOf("notes"), a.prefs.asked)
        putFocus(item(a, "Notification access")); a.key(A); letRun(300)
        assertTrue("its window with the steps", a.dialog is Dlg.Access)
        a.closeDialog(); letRun(200)
        a.askFor(Ask.QUIET); letRun(200)
        assertEquals("Continue", (a.dialog as Dlg.Confirm).yes); assertEquals(listOf("Continue"), onFocus(a))
    }

    /** The last step: what is missing first, each row with an ember or a coal; one alone is a card above them. */
    @Test fun lastStep() = inApp(true, set = { it.setupDone = false; it.setupStep = 4 }) { a ->
        fun top(name: String) = items(a).last { words(it).firstOrNull() == name }.positionInWindow.y
        val order = listOf("Default browser", "Notification access", "Notifications", "Buttons", "Search")
        assertEquals(order, order.sortedBy { top(it) })
        assertEquals(listOf("Start browsing"), onFocus(a))
    }

    // ---- Hearth ----

    /** A finger on a row that Hearth sets gets an answer; A does nothing there. */
    @Test fun hearthSetsThis() = inApp(true) { a ->
        HearthTheme.status = HearthTheme.Status.FOUND; HearthTheme.installed = true
        try {
            a.prefs.matchHearth = true
            a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(300)
            // there is no Hearth in the test, and the app finds that out on a thread of its own
            repeat(40) { Thread.sleep(20); letRun(20) }
            HearthTheme.status = HearthTheme.Status.FOUND; a.settingsVersion++; letRun(200)
            assertTrue("${words(item(a, "AMOLED"))}", "Set in Hearth" in words(item(a, "AMOLED")))
            putFocus(item(a, "AMOLED")); letRun(500)
            hears("A on a locked row") { a.key(A) }
            assertNull("A", a.message); assertFalse("no hint for A", says(a, "A, Select")); assertTrue(says(a, "B, Back"))
            val theme = a.prefs.themeIndex
            tap(a, item(a, "AMOLED")); letRun(100)
            assertEquals("Hearth sets this. See Settings, Hearth", a.message?.text); assertNull(a.message?.ok)
            assertEquals(theme, a.prefs.themeIndex)
        } finally { HearthTheme.status = HearthTheme.Status.UNKNOWN; HearthTheme.installed = false }
    }

    // ---- updates and backups ----

    private fun withAnUpdate(progress: Int, test: () -> Unit) {
        Updater.available = "0.3.1"; Updater.progress = progress; Updater.sizeKnown = progress >= 0
        try { test() } finally { Updater.available = null; Updater.progress = -1; Updater.sizeKnown = false; Updater.apkUrl = null }
    }

    /** While the update loads a press on its row only says how far it is: no window, no second download. */
    @Test fun updateThatLoads() = inApp(true) { a ->
        withAnUpdate(52) {
            a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(300)
            val row = item(a, "Version 0.3.1 is available")
            putFocus(row); a.key(A); letRun(200)
            assertNull(a.dialog); assertEquals("Still downloading, 52%", a.message?.text)
            letRun(6000); assertNull(a.message)
            tap(a, item(a, "Version 0.3.1 is available")); letRun(200)
            assertNull(a.dialog); assertEquals("Still downloading, 52%", a.message?.text)
            var said = ""
            Updater.apkUrl = "http://127.0.0.1:1/none.apk"
            Updater.install(a, { t, _, _ -> said = t })
            assertEquals("Still downloading, 52%", said); assertEquals("no second one", 52, Updater.progress)
        }
    }

    /** Android has to allow installing first: Wildfire's window says so, and after a yes the update goes on by itself. */
    @Test fun updateGoesOn() = inApp(true) { a ->
        withAnUpdate(-1) {
            val pm = shadowOf(a.packageManager)
            pm.setCanRequestPackageInstalls(false)
            Updater.apkUrl = "http://127.0.0.1:1/none.apk"
            a.dialog = Dlg.Update; letRun(300)
            while (shadowOf(a).nextStartedActivity != null) { }
            tap(a, item(a, "Update")); letRun(300)
            assertEquals("Let Wildfire install updates?", (a.dialog as Dlg.Confirm).title)
            assertNull("Android's screen waits for the yes", shadowOf(a).nextStartedActivity)
            tap(a, item(a, "Continue")); letRun(100)
            assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(a).nextStartedActivity?.action)
            assertEquals(-1, Updater.progress)
            // back without a yes: nothing happens
            pm.setCanRequestPackageInstalls(true)
            var said = ""
            Updater.allowed(a, { t, _, _ -> if (said.isEmpty()) said = t })
            assertEquals("it loads by itself", "Downloading the update\u2026", said)
            // only once: coming back again starts nothing
            said = ""; Updater.allowed(a, { t, _, _ -> said = t }); assertEquals("", said)
        }
    }

    /** With "Weekly backup" off an update still makes one, in the same place. */
    @Test fun backupBeforeAnUpdate() = inApp(true) { a ->
        val kept = mutableListOf<String>()
        val real = Backup.shelf
        Backup.shelf = { object : Backup.Shelf {
            override fun all() = emptyList<Backup.Saved>()
            override fun read(it: Backup.Saved) = ""
            override fun write(name: String, bytes: ByteArray): Backup.Saved { kept += name; return Backup.Saved(name, Uri.parse("test://$name")) }
            override fun delete(it: Backup.Saved) {}
        } }
        try {
            a.prefs.weeklyBackup = false
            assertTrue(Backup.beforeUpdate(a, a.prefs)); assertEquals(1, kept.size); assertEquals("Documents/Hearth/Wildfire", Backup.FOLDER)
        } finally { Backup.shelf = real }
    }

    /** Nothing is restored before the question is answered; "Cancel" has the focus and changes nothing. */
    @Test fun restoringAsks() = inApp(true) { a ->
        page(a)
        a.askRestore("no backup"); letRun(100)
        assertNull(a.dialog); assertEquals(false, a.message?.ok)
        a.prefs.accent = 2; a.prefs.bookmarks = listOf(Bookmark("Mine", "https://example.org/mine"))
        val text = Backup.json(a, a.prefs)
        a.prefs.accent = 3; a.prefs.bookmarks = listOf(Bookmark("New", "https://example.org/new"))
        a.askRestore(text); letRun(300)
        assertEquals("Restore this backup?", (a.dialog as Dlg.Confirm).title); assertEquals(listOf("Cancel"), onFocus(a))
        a.key(A); letRun(200)
        assertEquals(3, a.prefs.accent); assertEquals(listOf("New"), a.prefs.bookmarks.map { it.title })
        a.askRestore(text); letRun(300)
        tap(a, item(a, "Restore")); letRun(300)
        assertEquals(2, a.prefs.accent); assertEquals(setOf("New", "Mine"), a.prefs.bookmarks.map { it.title }.toSet())
    }

    // ---- holding a link, the empty start page, the header ----

    /** The small menu: beside the finger and whole on the screen, the focus on its first row, B closes it, and a file the page made has no download. */
    private fun linkMenu(narrow: Boolean) = inApp(true) { a ->
        page(a)
        val t = a.browser.tab!!
        fun rows(link: String?, src: String? = null, what: String? = null) = a.heldItems(t, link, src, what, null).map { it.label }
        assertTrue("Download link" in rows("https://example.org/a.zip")); assertFalse("Download link" in rows("blob:https://example.org/1"))
        assertFalse("Save picture" in rows(null, "data:image/png;base64,AA", "picture")); assertTrue("Save picture" in rows(null, "https://example.org/a.png", "picture"))
        val w = a.window.decorView.width.toFloat(); val h = a.window.decorView.height.toFloat()
        for (at in listOf(Offset(w * 0.1f, h * 0.3f), Offset(w * 0.9f, h * 0.9f), null)) {
            a.dialog = Dlg.Menu("Samus Aran", a.heldItems(t, "https://example.org/", null, null, "Samus Aran"), at); letRun(400)
            assertEquals(listOf("Open in new tab"), onFocus(a))
            val title = nodes(a).last { "Samus Aran" in words(it) }.boundsInWindow
            val last = items(a).last { words(it) == listOf("Save to bookmarks") }.boundsInWindow
            assertTrue("$at: $title $last", title.left >= 0 && last.right <= w && title.top >= 0)
            val middle = last.center.x
            if (narrow || at == null) assertEquals("in the middle", w / 2, middle, 3f) else assertTrue("$at: beside it, at $middle", if (at.x < w / 2) last.left > at.x else last.right < at.x)
            a.key(B); letRun(200); assertNull(a.dialog)
        }
        a.dialog = Dlg.Menu("Samus Aran", a.heldItems(t, "https://example.org/new", null, null, "Samus Aran"), null); letRun(400)
        while (onFocus(a) != listOf("Save to bookmarks")) a.key(KeyEvent.KEYCODE_DPAD_DOWN)
        a.key(A); letRun(200)
        assertNull(a.dialog); assertTrue(a.prefs.bookmarks.any { it.url == "https://example.org/new" })
    }
    @Test @Config(qualifiers = WIDE) fun linkMenuSideways() = linkMenu(false)
    @Test @Config(qualifiers = FOUR_TO_THREE) fun linkMenuOnFourToThree() = linkMenu(true)
    @Test @Config(qualifiers = SQUARE_SCREEN) fun linkMenuOnASquare() = linkMenu(true)
    @Test @Config(qualifiers = UPRIGHT) fun linkMenuUpright() = linkMenu(true)

    /** Without a bookmark the start page's button has the focus, and A puts it into the address bar. */
    @Test fun startPageWithoutBookmarks() = inApp(true) { a ->
        a.prefs.bookmarks = emptyList(); a.browser.tab!!.url = ""; a.settingsVersion++; letRun(500)
        assertTrue(says(a, "No bookmarks yet")); assertEquals(listOf("Type an address"), onFocus(a))
        a.key(A); letRun(300)
        assertTrue(a.dialog is Dlg.Address)
    }

    /** A message stands 12 above the bar that is there. */
    @Test fun messageAboveTheBar() = inApp(true) { a ->
        page(a)
        val u = a.window.decorView.height / 420f
        a.toast("Saved to bookmarks", ok = true); letRun(200)
        val at = nodes(a).last { "Saved to bookmarks" in words(it) }.boundsInWindow
        assertTrue("$at", a.window.decorView.height - 56 * u - at.bottom in 8 * u..30 * u)
    }

    /** The tab view has only its own hints. */
    @Test fun tabViewHasItsOwnHints() = inApp(true) { a ->
        page(a)
        assertTrue(says(a, "Y, Bookmarks"))
        a.openTabs(); letRun(400)
        assertFalse(nodes(a).any { "Y, Bookmarks" in words(it) || "Select, Menu" in words(it) }); assertTrue(nodes(a).any { "B, Hide" in words(it) })
        a.key(B); letRun(300)
        assertTrue(nodes(a).any { "Y, Bookmarks" in words(it) })
    }

    // ---- the chime ----

    /** The sounds of [act], without those of a moving focus. */
    private fun hears(what: String, vararg want: FireSound, act: () -> Unit) {
        val got = mutableListOf<FireSound>()
        Sounds.heard = { if (it != FireSound.Move) got += it }
        try { act(); letRun(200) } finally { Sounds.heard = null }
        assertEquals(what, want.toList(), got)
    }

    /** News has the chime, and only it: what was found, is finished or did not work, and what opens by itself. */
    @Test fun chimeForNews() = inApp(true) { a ->
        page(a); letRun(4000)
        try {
            hears("a new version, by itself", FireSound.Notify) { Updater.available = "0.9.1" }
            assertEquals("Wildfire 0.9.1 is available. See Settings, System", a.message?.text); assertNull(a.message?.ok)
            Updater.forget(a.prefs); letRun(6000)
            a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(800)
            putFocus(item(a, "Check for updates")); letRun(500)
            hears("the answer, in place of the press", FireSound.Notify) { a.key(A) }
            hears("no connection", FireSound.Notify) { Updater.answered(a.prefs, null, true) }
            assertEquals(FireUpdateAnswer.Unreachable, Updater.answer)
            hears("up to date", FireSound.Notify) { Updater.answered(a.prefs, "[]".toByteArray(), true) }
            assertEquals(FireUpdateAnswer.UpToDate, Updater.answer)
            val newer = """[{"tag_name":"v99.0.0","assets":[{"name":"Wildfire-99.0.0.apk","browser_download_url":"https://example.org/a.apk"}]}]""".toByteArray()
            hears("found after a press: once, and no message on top", FireSound.Notify) { Updater.answered(a.prefs, newer, true) }
            assertEquals("99.0.0", Updater.available); assertNull(a.message)
            hears("nobody asked") { Updater.answered(a.prefs, null, false) }
        } finally { Updater.forget(a.prefs); a.prefs.updateTold = "" }
        a.dialog = null; a.overlay = Overlay.NONE; page(a); letRun(500)
        hears("a question that opens by itself", FireSound.Notify) { a.afterBackup(false) {} }
        assertEquals("Update without a backup?", (a.dialog as Dlg.Confirm).title); a.dialog = null; letRun(300)
        hears("a download is finished", FireSound.Notify) { Downloads.onDone!!() }
        assertEquals("Download finished", a.message?.text); letRun(4000)
        hears("one didn't work", FireSound.Notify) { Downloads.onFailed!!() }
        assertNull(a.message)
        hears("one finished, one not", FireSound.Notify) { Downloads.onDone!!(); Downloads.onFailed!!() }; letRun(4000)
        hears("it didn't work", FireSound.Notify) { a.toast("The update could not be downloaded. Try again later", false, false) }
        hears("a search that found nothing", FireSound.Notify) { a.toast("uBlock Origin 1.0 is the newest", null, later = true) }
    }

    /** What only explains a press is silent: the press made its own sound already. With an ember the chime takes that sound's place. */
    @Test fun silentAfterAPress() = inApp(true) { a ->
        page(a); letRun(4000)
        hears("Press B again") { a.key(B) }
        assertNotNull(a.closing); letRun(4000)
        fun save() {
            a.dialog = Dlg.Menu("Zebes", a.heldItems(a.browser.tab!!, "https://example.org/chime", null, null, "Zebes"), null); letRun(500)
            while (onFocus(a) != listOf("Save to bookmarks")) a.key(KeyEvent.KEYCODE_DPAD_DOWN)
            letRun(500)
        }
        save(); hears("with an ember: the chime and nothing else", FireSound.Notify) { a.key(A) }
        assertEquals("Saved to bookmarks", a.message?.text)
        save(); hears("without one: the press", FireSound.Select) { a.key(A) }
        assertEquals("Already in bookmarks", a.message?.text)
        hears("a download starts", FireSound.Select) { Sounds.press { a.toast("Download started") } }
        withAnUpdate(52) {
            a.openSettings(); a.openSettingsPage(SettingsPages.SYSTEM); letRun(6000)
            putFocus(item(a, "Version 0.3.1 is available")); letRun(500)
            hears("still downloading", FireSound.Select) { a.key(A) }
            assertEquals("Still downloading, 52%", a.message?.text)
        }
        hears("Hearth sets this") { HEARTH_SETS() }
    }

    /** Away from Wildfire nothing chimes; a message waits and comes with its chime, once, when the player is back. */
    @Test fun silentWhileAway() = inApp(true) { a ->
        page(a); letRun(4000)
        fun away(on: Boolean) = org.robolectric.util.ReflectionHelpers.setField(a, "away", on)
        away(true)
        hears("away") { a.chime(); a.toast("Backup saved", ok = true); assertNull(a.message) }
        hears("back", FireSound.Notify) { away(false) }
        assertEquals("Backup saved", a.message?.text)
    }

    /** An update that has finished loading chimes once; Android's window follows. */
    @Test fun chimeWhenTheUpdateIsLoaded() = inApp(true) { a ->
        page(a); letRun(4000)
        shadowOf(a.packageManager).setCanRequestPackageInstalls(true)
        val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        val served = Thread { runCatching { server.accept().use { s ->
            s.getInputStream().bufferedReader().let { r -> while (!r.readLine().isNullOrEmpty()) { } }
            s.getOutputStream().apply { write("HTTP/1.1 200 OK\r\nContent-Length: 4\r\nConnection: close\r\n\r\nabcd".toByteArray()); flush() }
        } } }.apply { start() }
        try {
            Updater.apkUrl = "http://127.0.0.1:${server.localPort}/a.apk"
            var ready = false
            hears("once", FireSound.Notify) {
                Updater.install(a, a::toast, before = { ready = true })
                repeat(200) { if (!ready) { Thread.sleep(20); letRun(20) } }
            }
            assertTrue("it is there", ready); assertEquals("Downloading the update\u2026", a.message?.text)
        } finally { server.close(); served.join(2000); Updater.apkUrl = null }
    }

    // ---- large letters ----

    /** Wildfire draws in its own units: Android's largest letters move nothing and cut nothing. */
    @Test fun largeLettersChangeNothing() {
        fun seen(scale: Float): List<String> {
            val all = mutableListOf<String>()
            org.robolectric.RuntimeEnvironment.setFontScale(scale)
            fixedClock = "16:48" to 82
            try {
                inApp(true) { a ->
                    page(a)
                    for (p in SettingsPages.cards.indices) { a.openSettings(); a.openSettingsPage(p); letRun(300); nodes(a).forEach { all += "$p ${words(it)} ${it.boundsInWindow}" } }
                }
            } finally { fixedClock = null; org.robolectric.RuntimeEnvironment.setFontScale(1f) }
            return all
        }
        val normal = seen(1f)
        assertTrue("${normal.size}", normal.size > 200)
        // what the app finds out on a thread of its own may have arrived in between: only what stands in both is compared
        val large = seen(2f)
        assertEquals(normal.filterNot { "Hearth" in it }, large.filterNot { "Hearth" in it })
    }

    // ---- a press that begins or ends in another app ----

    /** Wildfire goes to the back and comes again, as when another app opens over it. */
    private fun away(a: MainActivity, meanwhile: () -> Unit = {}) {
        org.robolectric.util.ReflectionHelpers.callInstanceMethod<Any?>(a, "onStop"); letRun(700); meanwhile()
        org.robolectric.util.ReflectionHelpers.callInstanceMethod<Any?>(a, "onStart"); letRun(200)
    }

    @Test fun pressesAcrossApps() = inApp(true) { a ->
        a.browser.tab!!.url = ""; letRun(300)
        // B let go here that went down elsewhere
        event(a, KeyEvent.ACTION_UP, B); letRun(100)
        assertNull("up without a down", a.closing); assertEquals(0, MainActivity.leaves)
        // the second B goes down here and up elsewhere
        a.key(B); assertNotNull(a.closing)
        event(a, KeyEvent.ACTION_DOWN, B); away(a)
        event(a, KeyEvent.ACTION_UP, B); letRun(100)
        assertEquals("down here, up elsewhere", 0, MainActivity.leaves); assertNull(a.closing)
        // Android takes the press away
        a.key(B); event(a, KeyEvent.ACTION_DOWN, B)
        a.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, B, 0, 0, 0, 0, KeyEvent.FLAG_CANCELED)); letRun(100)
        assertEquals("canceled", 0, MainActivity.leaves)
        // the same for A, which acts when it is let go
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(600)
        putFocus(item(a, "Animations"))
        val was = a.prefs.animations
        event(a, KeyEvent.ACTION_UP, A); letRun(100)
        assertEquals("A up without a down", was, a.prefs.animations)
        event(a, KeyEvent.ACTION_DOWN, A); away(a); event(a, KeyEvent.ACTION_UP, A); letRun(100)
        assertEquals("A down here, up elsewhere", was, a.prefs.animations)
        event(a, KeyEvent.ACTION_DOWN, A); a.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, A, 0, 0, 0, 0, KeyEvent.FLAG_CANCELED)); letRun(700)
        assertEquals("A canceled", was, a.prefs.animations)
        putFocus(item(a, "Animations")); a.key(A); letRun(100)
        assertEquals("and a real press counts", !was, a.prefs.animations)
    }

    // ---- see-through menus ----

    /** One still for everything that follows each other: a list, a solid window from it, back to the list. Off and on AMOLED none is taken. */
    @Test @Config(shadows = [NoPixelCopy::class]) fun oneStillForAll() = inApp(true) { a ->
        FireStill.test = null
        fun taken() = app.hearth.wildfire.firelight.FireStills.taken
        fun list() = Dlg.Pick("Text size", listOf("100%", "110%"), 0) {}
        fun round(want: Int, what: String) {
            val before = taken()
            a.dialog = list(); letRun(300)
            a.dialog = Dlg.Confirm("Clear?", "", "Clear") {}; letRun(400)
            a.dialog = list(); letRun(300)
            assertEquals(what, want, taken() - before)
            a.dialog = null; letRun(600)
        }
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(600)
        round(0, "off")
        putFocus(item(a, "See-through menus")); a.key(A); letRun(300)
        assertTrue(a.prefs.seeThrough)
        round(1, "on"); round(1, "a new one the next time")
        a.prefs.themeIndex = 2; a.updateLook(); letRun(300)
        round(0, "AMOLED")
    }

    /** While Wildfire matches Hearth, Hearth's "See-through menus" counts at once, also in the quick menu, and the row does nothing. */
    @Test @Config(shadows = [NoPixelCopy::class]) fun hearthsGlass() = inApp(true) { a ->
        FireStill.test = null
        fun taken() = app.hearth.wildfire.firelight.FireStills.taken
        fun asked(want: Int, what: String, open: () -> Unit = { a.dialog = Dlg.Pick("Text size", listOf("100%", "110%"), 0) {} }) {
            val before = taken(); open(); letRun(500)
            assertEquals(what, want, taken() - before)
            a.dialog = null; if (a.menuUp) a.close(); letRun(900)
        }
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(600)
        a.prefs.matchHearth = true
        asked(0, "an older Hearth, the own one off")
        a.prefs.seeThrough = true; letRun(100); asked(1, "an older Hearth, the own one on")
        a.prefs.hearthSeeThrough = 0; a.updateLook(); letRun(300); asked(0, "Hearth: off")
        fun row() = nodes(a).filter { n -> words(n).any { "Set in Hearth" in it && ("On" in it || "Off" in it) } }.flatMap { words(it) }.toString()
        assertTrue(row(), "Off \u00B7 Set in Hearth" in row())
        a.prefs.hearthSeeThrough = 1; letRun(300); asked(1, "Hearth: on, while the app is open")
        assertTrue(row(), "On \u00B7 Set in Hearth" in row())
        putFocus(item(a, "See-through menus")); a.key(A); letRun(300)
        assertTrue("A does nothing", a.prefs.seeThrough && a.prefs.glass)
        a.prefs.seeThrough = false; letRun(300)
        a.key(B); letRun(300); a.key(B); letRun(600)
        page(a); asked(1, "the quick menu") { a.overlay = Overlay.MENU }
        a.prefs.matchHearth = false; letRun(300); asked(0, "matching ended")
    }

    // ---- hints with the cursor, and what is open over a page ----

    /** With "With the cursor" a page with anything open over it looks exactly as with "Always", and the page's view keeps its size. */
    private fun asAlways() = inApp(true) { a ->
        page(a)
        val t = a.browser.tab!!
        fun picture(): java.awt.image.BufferedImage { val f = java.io.File("build/cursor.png"); a.window.decorView.captureRoboImage(f.path); return javax.imageio.ImageIO.read(f) }
        val w = a.window.decorView.width; val h = a.window.decorView.height
        val d = a.resources.displayMetrics.density
        val u = d * (minOf(w, h) / d / ScaleSpec.REF_SHORT_DP).coerceIn(ScaleSpec.RATIO_MIN, ScaleSpec.RATIO_MAX) * ScaleSpec.FACTOR
        /** Where two pictures differ, without the soft edge of the page's two round corners: with "Always" the page is cut there, here the frame is drawn over it. */
        fun differ(x: java.awt.image.BufferedImage, y: java.awt.image.BufferedImage): List<String> {
            val where = ArrayList<String>()
            val end = h - 56 * u
            // not the header: its time may go on between two pictures
            for (v in h / 4 until h) for (o in 0 until w) if (x.getRGB(o, v) != y.getRGB(o, v)) {
                val side = minOf(o, w - 1 - o)
                if (v < end - 21 * u || v > end + u || side < 11 * u || side > 33 * u) where += "$o,$v: ${Integer.toHexString(x.getRGB(o, v))} ${Integer.toHexString(y.getRGB(o, v))}"
            }
            return where
        }
        fun mode(m: Int) { a.prefs.hintMode = m; a.updateLook(); letRun(500) }
        for ((what, open) in listOf<Pair<String, () -> Unit>>(
            "a question" to { a.dialog = Dlg.Confirm("Clear?", "", "Clear") {} },
            "a list" to { a.dialog = Dlg.Pick("Text size", listOf("100%", "110%"), 0) {} },
            "a held link" to { a.dialog = Dlg.Menu("Samus Aran", a.heldItems(t, "https://example.org/", null, null, "Samus Aran"), null) },
            "the address bar" to { a.dialog = Dlg.Address },
            "the quick menu" to { a.overlay = Overlay.MENU },
        )) {
            mode(HINTS_CURSOR)
            val high = a.geckoView!!.height
            assertEquals("$what: nothing over the page", 0f, a.hintsOver)
            open(); letRun(700)
            assertTrue("$what: the ground", a.hintsOver > 0f)
            // while an address is typed the page stands below the header, also with "Always"
            if (a.dialog !is Dlg.Address) assertEquals("$what: the page keeps its size", high, a.geckoView!!.height)
            val seen = a.pageSeen()!!.bottom
            val cursor = picture()
            mode(0)
            val other = differ(picture(), cursor); assertEquals("$what: as with Always, $w x $h, bar at ${h - 56 * u}: ${other.take(12)}", 0, other.size)
            assertEquals("$what: what the glass shows of the page", a.pageSeen()!!.bottom.toFloat(), seen.toFloat(), 2f)
            mode(HINTS_CURSOR)
            a.dialog = null; if (a.menuUp) a.close(); letRun(900)
            assertEquals("$what: it goes back", 0f, a.hintsOver)
            assertEquals("$what: and its size is the same", high, a.geckoView!!.height)
        }
    }
    @Test @Config(qualifiers = WIDE) fun asAlwaysWide() = asAlways()
    @Test @Config(qualifiers = FOUR_TO_THREE) fun asAlwaysOnFourToThree() = asAlways()
    @Test @Config(qualifiers = SQUARE_SCREEN) fun asAlwaysOnSquare() = asAlways()
    @Test @Config(qualifiers = UPRIGHT) fun asAlwaysUpright() = asAlways()
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun asAlwaysSideways() = asAlways()

    // ---- Share ----

    /** [names] on the device, each an app that takes text. Their icons and names are read at once. */
    private fun withApps(names: List<String>, test: () -> Unit) {
        val pm = shadowOf(org.robolectric.RuntimeEnvironment.getApplication().packageManager)
        names.forEachIndexed { i, n ->
            val own = "com.example.share$i"
            pm.addOrUpdateActivity(android.content.pm.ActivityInfo().also {
                it.packageName = own; it.name = "$own.Send"; it.exported = true; it.nonLocalizedLabel = n
                it.applicationInfo = android.content.pm.ApplicationInfo().also { app -> app.packageName = own; app.nonLocalizedLabel = n }
            })
            pm.addIntentFilterForActivity(ComponentName(own, "$own.Send"), IntentFilter(Intent.ACTION_SEND).also { it.addCategory(Intent.CATEGORY_DEFAULT); it.addDataType("text/plain") })
        }
        val real = Shares.io
        Shares.io = java.util.concurrent.Executor { it.run() }
        try { test() } finally { Shares.io = real }
    }
    private fun tiles(a: MainActivity) = items(a).sortedWith(compareBy({ it.positionInWindow.y }, { it.positionInWindow.x })).map { words(it) }.filter { it.size == 1 }.map { it[0] }
    private fun lastStarted(a: MainActivity): Intent? { var last: Intent? = null; while (true) last = shadowOf(a).nextStartedActivity ?: return last }
    private val last = app.hearth.wildfire.firelight.FireShareWords.ANDROID

    /** The names in their order, the focus, what is opened, and the one used last. */
    @Test fun sharesAPage() = withApps(listOf("Signal", "Gmail", "notes")) { inApp(true) { a ->
        page(a); lastStarted(a)
        fun order() = tiles(a).filter { it in listOf("Signal", "Gmail", "notes", last) }
        a.share(); letRun(600)
        assertEquals(listOf("Gmail", "notes", "Signal", last), order())
        assertEquals(listOf("Gmail"), onFocus(a))
        a.key(KeyEvent.KEYCODE_DPAD_RIGHT); a.key(KeyEvent.KEYCODE_DPAD_RIGHT); letRun(200); assertEquals(listOf("Signal"), onFocus(a))
        a.key(A); letRun(300)
        val went = lastStarted(a)!!
        assertEquals(Intent.ACTION_SEND, went.action); assertEquals("https://example.org/", went.getStringExtra(Intent.EXTRA_TEXT)); assertEquals("com.example.share0", went.component?.packageName)
        assertNull("choosing closes it", a.dialog)
        a.share(); letRun(600)
        assertEquals("the one used last comes first", listOf("Signal", "Gmail", "notes", last), order()); assertEquals(listOf("Signal"), onFocus(a))
        // B closes it, and nothing opens
        a.key(B); letRun(300); assertNull(a.dialog); assertNull(lastStarted(a))
        // a private tab doesn't say which one was used
        a.shareAddress("https://example.org/b", "B", private = true); letRun(600)
        a.key(KeyEvent.KEYCODE_DPAD_RIGHT); a.key(A); letRun(300)
        assertEquals("com.example.share1", lastStarted(a)!!.component?.packageName)
        a.share(); letRun(600); assertEquals("Signal", order().first())
        // the last one is Android's own
        repeat(3) { a.key(KeyEvent.KEYCODE_DPAD_RIGHT) }; assertEquals(listOf(last), onFocus(a))
        a.key(A); letRun(300)
        assertEquals(Intent.ACTION_CHOOSER, lastStarted(a)!!.action); assertNull(a.dialog)
    } }

    /** From the quick menu the window lies over it, and back is the row it came from. From a held link the menu is gone. */
    @Test fun shareComesBack() = withApps(listOf("Signal", "Gmail")) { inApp(true) { a ->
        page(a)
        a.overlay = Overlay.MENU; a.qamTab = QamTab.PAGE; letRun(900)
        putFocus(item(a, "Share")); a.key(A); letRun(700)
        assertTrue(a.dialog is Dlg.Share); assertEquals(listOf("Gmail"), onFocus(a))
        a.key(B); letRun(700)
        assertNull(a.dialog); assertTrue(a.menuUp); assertEquals(listOf("Share"), onFocus(a))
        a.close(); letRun(900)
        val t = a.browser.tab!!
        a.dialog = Dlg.Menu("Samus Aran", a.heldItems(t, "https://example.org/new", null, null, "Samus Aran"), null); letRun(400)
        while (onFocus(a) != listOf("Share link")) a.key(KeyEvent.KEYCODE_DPAD_DOWN)
        a.key(A); letRun(600)
        val d = a.dialog as Dlg.Share
        assertEquals("https://example.org/new", d.text); assertEquals("Samus Aran", d.name); assertEquals("example.org/new", d.detail)
    } }

    @Test fun shareWithoutAnyApp() = withApps(emptyList()) { inApp(true) { a ->
        page(a); a.share(); letRun(500)
        assertNull("no window", a.dialog); assertEquals(SHARE_NONE, a.message?.text)
    } }

    /** An app that is removed while the window is open: a message, the window stays, and the app is gone from it. */
    @Test fun shareWithAnAppThatIsGone() = withApps(listOf("Gmail", "Signal")) { inApp(true) { a ->
        page(a); a.share(); letRun(600)
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).deletePackage("com.example.share0")
        shadowOf(app).checkActivities(true)
        a.key(A); letRun(300)
        assertEquals(SHARE_GONE, a.message?.text)
        assertEquals(listOf("Signal"), (a.dialog as Dlg.Share).apps!!.map { it.name }); assertEquals(listOf("Signal"), onFocus(a))
        a.key(A); letRun(300); assertNull(a.dialog)
    } }

    /** The D-pad gets to every one of [n] apps and back, each one is whole in view with the focus, and a row has [across] tiles. */
    private fun shareWays(across: Int, n: Int) = withApps(List(n) { "App ${it + 100}" } ) { inApp(true) { a ->
        page(a); a.share(); letRun(700)
        val want = (a.dialog as Dlg.Share).apps!!.map { it.name } + last
        // where more follow, the lower edge goes through a row, between the middle of its icons and the first line of its names
        val list = items(a).filter { words(it).singleOrNull() in want }
        if (list.any { it.boundsInWindow.height < it.size.height - 1 }) {
            val cut = list.filter { it.boundsInWindow.height > 0 && it.boundsInWindow.height < it.size.height - 1 }
            assertTrue("nothing shows that more follow: ${cut.map { it.boundsInWindow.height / it.size.height }}", cut.isNotEmpty() && cut.all { it.boundsInWindow.height in it.size.height * 0.3f..it.size.height * 0.73f })
        }
        val card = nodes(a).last { it.config.getOrNull(SemanticsProperties.PaneTitle) == "Share" }.boundsInWindow
        fun here(i: Int, how: String) {
            letRun(60)
            assertEquals("$how to $i of ${want.size}", listOf(want[i]), onFocus(a))
            val f = focused(a)!!
            assertEquals("$how: ${want[i]} is whole in view", f.size.height.toFloat(), f.boundsInWindow.height, 1.5f)
            assertTrue("$how: ${want[i]} in $card", f.boundsInWindow.bottom <= card.bottom && f.boundsInWindow.top >= card.top)
        }
        val rows = want.indices.chunked(across)
        here(0, "first")
        for ((r, row) in rows.withIndex()) {
            for (i in row.drop(1)) { a.key(KeyEvent.KEYCODE_DPAD_RIGHT); here(i, "right") }
            for (i in row.reversed().drop(1)) { a.key(KeyEvent.KEYCODE_DPAD_LEFT); here(i, "left") }
            if (r < rows.lastIndex) { a.key(KeyEvent.KEYCODE_DPAD_DOWN); here(rows[r + 1][0], "down") }
        }
        // and up again, to the first row
        for (r in rows.lastIndex - 1 downTo 0) { a.key(KeyEvent.KEYCODE_DPAD_UP); here(rows[r][0], "up") }
        assertEquals("tiles side by side", across, items(a).filter { words(it).singleOrNull() in want }.map { it.positionInWindow.x }.distinct().size)
    } }
    @Test @Config(qualifiers = WIDE) fun shareWaysWide() { shareWays(5, 12) }
    @Test @Config(qualifiers = WIDE) fun shareWaysForty() { shareWays(5, 40) }
    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi") fun shareWaysLarge() { shareWays(5, 12) }
    @Test @Config(qualifiers = FOUR_TO_THREE) fun shareWaysOnFourToThree() { shareWays(4, 12) }
    /** A large 4:3 screen: the kit would count five by Android's size of it. */
    @Test @Config(qualifiers = "w1024dp-h768dp-land-mdpi") fun shareWaysOnLargeFourToThree() { shareWays(4, 12) }
    @Test @Config(qualifiers = SQUARE_SCREEN) fun shareWaysOnSquare() { shareWays(4, 12) }
    @Test @Config(qualifiers = "w720dp-h720dp-hdpi") fun shareWaysOnLargeSquare() { shareWays(4, 12) }
    @Test @Config(qualifiers = UPRIGHT) fun shareWaysUpright() { shareWays(3, 12) }
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun shareWaysSideways() { shareWays(5, 12) }

    /** Behind an open window the page's hints, the settings' and the quick menu's are gone: only the window's own stand there. */
    @Test fun hintsOfTheWindowAlone() = inApp(true) { a ->
        // a bar of hints is one text
        fun said() = nodes(a).flatMap { words(it) }.flatMap { it.split(", ") }
        fun none(vararg old: String) = old.forEach { o -> assertFalse("$o: ${said()}", said().any { it == o }) }
        page(a)
        assertTrue("${said()}", "Address" in said())
        for (w in listOf(Dlg.Pick("Size", listOf("100%", "110%"), 0) {}, Dlg.Confirm("Clear?", "", "Clear") {}, Dlg.Downloads)) {
            a.dialog = w; letRun(300)
            none("Address", "Tabs"); if (w !is Dlg.Downloads) assertEquals("${said()}", 1, said().count { it == "Select" })
            a.dialog = null; letRun(300)
            assertTrue("back again", "Address" in said())
        }
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(600)
        assertTrue("${said()}", "Page" in said())
        a.dialog = Dlg.Pick("Size", listOf("100%", "110%"), 0) {}; letRun(300)
        none("Page"); assertEquals("${said()}", 1, said().count { it == "Select" })
    }

    /** In the real app, on a page and in the settings: the time goes while a long list covers it, comes back when the list closes or a question takes its place, and stays where the list doesn't touch it. */
    private fun timeUnderAList() = inApp(true) { a ->
        a.prefs.bookmarks = List(30) { Bookmark("Page $it", "https://example.org/$it") }
        fun time() = nodes(a).filter { n -> words(n).any { Regex("\\d{1,2}:\\d{2}.*").matches(it) } }.minBy { it.boundsInWindow.width }.boundsInWindow
        fun picture(): java.awt.image.BufferedImage { val f = java.io.File("build/time.png"); a.window.decorView.captureRoboImage(f.path); return javax.imageio.ImageIO.read(f) }
        fun there(what: String) = assertEquals(what, true, drawnAt(picture(), time(), null))
        fun round(where: String) {
            there(where)
            val was = time()
            a.dialog = Dlg.Bookmarks; letRun(500)
            val card = nodes(a).last { it.config.getOrNull(SemanticsProperties.PaneTitle) == "Bookmarks" }.boundsInWindow
            drawnAt(picture(), time(), card)?.let { assertEquals("$where: time ${time()}, card $card", !time().overlaps(card), it) }
            assertEquals("$where: it moved", was, time())
            a.dialog = Dlg.Confirm("Clear?", "", "Clear") {}; letRun(300); there("$where, a question")
            a.dialog = Dlg.Bookmarks; letRun(300); a.closeDialog(); letRun(300); there("$where, closed")
        }
        page(a); round("page")
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); letRun(600); round("settings")
    }
    @Test @Config(qualifiers = WIDE) fun timeUnderAListWide() = timeUnderAList()
    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi") fun timeUnderAListLarge() = timeUnderAList()
    @Test @Config(qualifiers = FOUR_TO_THREE) fun timeUnderAListFourToThree() = timeUnderAList()
    @Test @Config(qualifiers = SQUARE_SCREEN) fun timeUnderAListSquare() = timeUnderAList()
    @Test @Config(qualifiers = UPRIGHT) fun timeUnderAListUpright() = timeUnderAList()
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun timeUnderAListSideways() = timeUnderAList()

    /** What is see-through and what is not, by its window. */
    @Test fun solidLists() = inApp(true) { a ->
        val b = Bookmark("Zebes", "https://example.org/")
        a.prefs.bookmarks = listOf(b)
        moveBookmark(a, b); assertFalse("moving", (a.dialog as Dlg.Pick).glass)
        a.askLetter(); assertFalse("the letter", (a.dialog as Dlg.Pick).glass)
        a.openSettings(); a.openSettingsPage(SettingsPages.LOOK); a.dialog = null; letRun(500)
        putFocus(item(a, "Button hints")); a.key(A); letRun(100)
        assertTrue("a list of a setting", (a.dialog as Dlg.Pick).glass)
    }
}
