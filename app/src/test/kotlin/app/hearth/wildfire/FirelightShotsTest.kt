package app.hearth.wildfire

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.*

/** An upright phone, in Wildfire's own units: a phone 411 wide has 466 of them (ScaleSpec). */
private const val PHONE = "w466dp-h1010dp-port-hdpi"

/** The Retroid Pocket G2 in Wildfire's own units, and what Ember leaves above itself there. */
private const val G2 = "w830dp-h467dp-land-xhdpi"

/** A 4:3 handheld in the app's own units: as high as the G2, so narrow enough for the compact layout, but with a controller. */
private const val SQUARE = "w622dp-h467dp-land-xhdpi"

/** A square handheld and a phone held sideways, in the app's own units. */
private const val ONE_TO_ONE = "w467dp-h467dp-xhdpi"
/** A phone as Android names it, for the real app, which makes its own units. */
private const val CAMERA_PHONE = "w411dp-h891dp-port-xhdpi"
private const val SIDEWAYS = "w1010dp-h466dp-land-hdpi"
private val G2_ROOM = 240.dp

/** The accent of the real pictures: the same one Hearth's are drawn with, so the two apps can be compared. */
private val ORANGE = accentNames.indexOf("Orange")

/** The one accent with grey surfaces (Firelight kit 30). */
private val FLARE = accentNames.indexOf("Flare")

/** Draws Wildfire's Firelight screens with the canvas's sample data at 1280 by 720, to compare with the canvas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-mdpi", application = android.app.Application::class)
class FirelightShotsTest {
    @get:Rule(order = -1)
    val quick = QuickClock()

    @get:Rule(order = -1)
    val frames = FreshFrames()

    @get:Rule(order = 0)
    val register =
        object : org.junit.rules.TestWatcher() {
            override fun starting(description: org.junit.runner.Description) {
                val app = org.robolectric.RuntimeEnvironment.getApplication()
                org.robolectric.Shadows.shadowOf(app.packageManager).addActivityIfNotPresent(
                    android.content.ComponentName(app, androidx.activity.ComponentActivity::class.java),
                )
                FireStill.test = FireTestStill(null)
            }

            // "See-through menus" is off at first; where a test turns it on, its menus don't depend on when a still is taken
            override fun finished(description: org.junit.runner.Description) { FireStill.test = null }
        }

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private fun board(name: String, content: @Composable (FirePal) -> Unit) {
        val pal = firePal(FireMode.Dark)
        rule.setContent { WildfireFireType { FireBackdrop(pal) { content(pal) } } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Composable
    private fun Browse(pal: FirePal, isPrivate: Boolean = false) {
        Column(Modifier.fillMaxSize().background(pal.bg)) {
            if (isPrivate) FireWildfireHeader(pal, 4, "en.wikipedia.org", "/wiki/Super_Metroid", null, false, "16:48", 82, isPrivate = true)
            else FireWildfireHeader(pal, 4, "en.wikipedia.org", "/wiki/Super_Metroid", 23, true, "16:48", 82, work = FireWork.Working, animate = false)
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
            FireBottomBar(pal, band = false, left = { FireBarButton("Downloads", FireIcons.download, pal, false, short = true) }, hints = fireInOrder(listOf(FireHint("A", "Click"), FireHint("B", "Back"), FireHint("X", "Address"), FireHint("Y", "Bookmarks"), FireHint("Select", "Menu"), FireHint("Start", "Tabs"))))
        }
    }

    /** The canvas's stand-in web page: a Wikipedia article with its contents at the left. */
    @Composable
    private fun WikiPage() {
        val ink = Color(0xFF2A1D16)
        if (LocalCompact.current) {
            Column(Modifier.fillMaxSize().background(Color(0xFFF6F1EA)).padding(20.dp)) {
                BasicText("Super Metroid", style = TextStyle(color = ink, fontSize = 30.sp, fontFamily = WildfireFraunces))
                BasicText("Super Metroid is a 1994 action-adventure game developed by Nintendo and Intelligent Systems for the Super Nintendo Entertainment System. It is the third game in the Metroid series.", Modifier.padding(top = 14.dp), style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 26.sp))
            }
            return
        }
        Row(Modifier.fillMaxSize().background(Color(0xFFF6F1EA)).padding(start = 22.dp, top = 28.dp, end = 120.dp)) {
            Column(Modifier.width(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText("Contents", style = TextStyle(color = ink, fontSize = 12.sp))
                listOf("Gameplay", "Development", "Release", "Reception", "Legacy").forEach { BasicText(it, style = TextStyle(color = Color(0xFFB4532A), fontSize = 13.sp)) }
            }
            Column {
                BasicText("Super Metroid", style = TextStyle(color = ink, fontSize = 34.sp, fontFamily = WildfireFraunces))
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(Color(0x332A1D16)))
                BasicText("Super Metroid is a 1994 action-adventure game developed by Nintendo and Intelligent Systems for the Super Nintendo Entertainment System. It is the third game in the Metroid series.", Modifier.padding(top = 16.dp), style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 26.sp))
                BasicText("The player controls the bounty hunter Samus Aran, who travels to the planet Zebes to retrieve an infant Metroid stolen by the Space Pirate leader Ridley.", Modifier.padding(top = 14.dp), style = TextStyle(color = ink, fontSize = 16.sp, lineHeight = 26.sp))
            }
        }
    }

    @Test fun browse() = board("wildfire_browse") { Browse(it) }

    @Test fun settings() = board("settings_wildfire") { pal ->
        FireSettingsHome(FireApp.Wildfire, "Wildfire", WildfireSettingsCards, pal, 0, barLeft = { FireButton("Search settings", pal, false, height = 42.dp) })
    }

    @Test fun setPrivacy() = board("set_privacy") { pal ->
        FireSettingsPage(
            FireApp.Wildfire, "Wildfire", "Privacy", fireSettingsTabs(WildfireSettingsCards), fireSettingsTabIndex(0), pal,
            headerRight = { FireIconButton(FireIcons.search, "Search", pal, false); FireStatus("16:48", 82, pal) },
            barLeft = { FireButton("Search settings", pal, false, height = 42.dp) },
            about = { FireAboutPanel("Search engine", "Used for the address bar and for “Search” in Hearth. Wildfire sends nothing to Rob’s Retro Room.", pal) },
        ) {
            FireSettingGroup("Search", pal)
            FireSettingRow("Search engine", pal, true) { FireSettingValue("DuckDuckGo", pal, true) }
            FireSettingRow("Suggestions while typing", pal, false, sub = "Sent to the search engine") { FireSwitch(true, pal) }
            FireSettingGroup("Privacy", pal)
            FireSettingRow("uBlock Origin", pal, false, sub = "23 blocked on this page", ember = true) { FireSettingValue("Open", pal, false) }
            FireSettingRow("Tracking protection", pal, false) { FireSettingValue("Strict", pal, false) }
            FireSettingRow("Clear data when closing", pal, false, sub = "History, cookies and cache") { FireSwitch(false, pal) }
        }
    }

    @Test fun splash() = board("splash_wildfire") { pal -> FireSplashFrame("Wildfire", pal, 75f) { FireMark(FireApp.Wildfire, pal, FireSplashSpec.LOGO) } }

    @Test fun suggest() = board("wildfire_suggest") { pal ->
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(pal.bg)) {
                FireWildfireHeader(pal, 4, "super met", "", null, false, "16:48", 82, editing = true)
                FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
                FireBottomBar(pal, band = false, hints = listOf(FireHint("A", "Go"), FireHint("▲▼", "Suggestions"), FireHint("B", "Cancel")))
            }
            Box(Modifier.fillMaxSize().padding(top = 56.dp).background(Color(0x800A0503)))
            FireWildfireSuggestions(
                listOf(WildfireSuggestion("super metroid speedrun", "Search"), WildfireSuggestion("super metroid map", "Search"), WildfireSuggestion("Super Metroid – Wikipedia", "History"), WildfireSuggestion("supermetroid.run", "Bookmark")),
                0, pal, Modifier.padding(start = 112.dp, top = 62.dp).width(1028.dp),
            )
        }
    }

    @Test fun privateTab() = board("wildfire_private") { Browse(it, isPrivate = true) }

    /**
     * The real app, started as on a device with no data of its own yet, and drawn as it is. As screens move to Firelight,
     * these pictures show the real thing next to the boards. A screen that needs saved data or a device feature may draw
     * its first-run or empty state.
     */
    private fun real(name: String, activity: Class<out android.app.Activity>) {
        Prefs(org.robolectric.RuntimeEnvironment.getApplication()).accent = ORANGE
        started(activity) { a ->
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(6))
            a.window.decorView.captureRoboImage("build/screens/$name.png")
        }
    }

    /** Starts the real [activity] for [test] and ends it again: left alone, it would go on drawing frames into the tests after this one. */
    private fun <A : android.app.Activity> started(activity: Class<A>, test: (A) -> Unit) {
        MainActivity.ownClock = false
        val c = org.robolectric.Robolectric.buildActivity(activity).setup()
        try { test(c.get()) } finally { c.pause().stop().destroy(); MainActivity.ownClock = true }
    }

    /** Lets the real app go on for so long: the frames come from the test's clock, and the app never stands still by itself. */
    private fun letRun(ms: Long) {
        rule.mainClock.autoAdvance = false
        repeat((ms / 16).toInt() + 1) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16)); rule.mainClock.advanceTimeBy(16) }
    }

    @Test fun realStart() = real("real_start", app.hearth.wildfire.MainActivity::class.java)

    /** A controller is in use: in touch mode, the tests' default, nothing but a text field takes the focus. */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private val buttons = object : InputModeManager {
        override val inputMode = InputMode.Keyboard
        override fun requestInputMode(inputMode: InputMode) = true
    }

    /**
     * A real screen of Wildfire, drawn by Wildfire's own code (not the kit's board layouts) with sample data, in the app's
     * default look (Dark, animations off) with the accent Orange, as in Hearth's pictures (the app starts with Amber), at the boards' size. What needs the device (the web page) is the boards' stand-in.
     * [mode] is the theme; [phone] an upright phone used by touch (the test needs @Config(qualifiers = PHONE) too).
     * [focus] gives an item the real focus before the picture is taken.
     */
    private fun realScreen(name: String, mode: ThemeMode = ThemeMode.DARK, phone: Boolean = false, square: Boolean = false, accent: Int = ORANGE, focus: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.setContent {
            val look = Look(palette(mode, accent), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons,
                LocalCompact provides (phone || square), LocalController provides !phone, LocalTouched provides phone,
                // the strip as [Top] draws it
                LocalStrip provides if (square) 32.dp else 0.dp,
            ) {
                ProvideFire { FireBackdrop(LocalFire.current) { content() } }
            }
        }
        rule.waitForIdle()
        focus()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private val pageHints = listOf("A" to "Click", "B" to "Back", "X" to "Address", "Y" to "Bookmarks", "Select" to "Menu", "Start" to "Tabs")

    /** Wildfire's header; on a phone the strip beside the camera first, as in BrowserScreen. */
    @Composable
    private fun Top(start: Boolean = false, private: Boolean = false, loading: Boolean = false, ownField: Boolean? = null, onAddressAt: (LayoutCoordinates) -> Unit = {}) {
        if (LocalCompact.current) FireCameraStrip("16:48", 82, LocalFire.current, Modifier.underWindow(strip = true), camera = null, height = 32.dp)
        BrowseTop(
            tabs = 4, url = if (start) null else "https://en.wikipedia.org/wiki/Super_Metroid", isStart = start, private = private, blocked = if (start) null else 23,
            loading = loading, work = if (loading) FireWork.Working else null, onTabs = {}, onAddress = {}, onMenu = {}, onReload = {}, time = "16:48", battery = 82,
            ownField = ownField, onAddressAt = onAddressAt,
        )
    }

    private val downloadsButton: @Composable () -> Unit = { DownloadsButton(null, null) {} }

    /** The bar at the bottom, chosen as in BrowserScreen: the touch bar on a narrow screen used by touch, else the hints (a 4:3 handheld too). */
    @Composable
    private fun Bottom(hints: List<Pair<String, String>>, loading: Boolean = false, page: Boolean = true, downloads: Boolean = true) {
        if (LocalCompact.current && !LocalController.current) TouchBarView(loading, canBack = page, canForward = false, page = page, onBack = {}, onForward = {}, onReload = {}, onBookmarks = {})
        else BrowseBar(hints, if (downloads && !LocalCompact.current) downloadsButton else null)
    }

    /** Browsing: Wildfire's header (BrowseTop) and hint bar (BrowseBar) round the page's sheet, a page loading. */
    @Test fun realBrowse() = realScreen("real_browse") { Browsing() }

    @Composable
    private fun Browsing() {
        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            Top(loading = true)
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { Box(Modifier.fillMaxSize().tourTarget("page")) { WikiPage() } }
            Bottom(listOf("A" to "Click", "B" to "Back", "X" to "Address", "Y" to "Bookmarks", "Select" to "Menu", "Start" to "Tabs"), loading = true)
        }
    }

    /** Private tab: the same header with the Private pill; the bar is the same as in a normal tab. */
    @Test fun realPrivate() = realScreen("real_private") { PrivateTab() }

    @Composable
    private fun PrivateTab() {
        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            Top(private = true)
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
            Bottom(pageHints)
        }
    }

    @Test @Config(qualifiers = G2) fun realPrivateG2() = realScreen("real_private_g2") { PrivateTab() }

    /** While files load: the ember and the percent of all together, in place of the icon. */
    private fun saving(name: String, mode: ThemeMode = ThemeMode.DARK, progress: Float? = 0.4f) = realScreen(name, mode) {
        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            Top()
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
            BrowseBar(pageHints, own = { DownloadsButton(FireWork.Working, progress) {} })
        }
    }
    @Test @Config(qualifiers = G2) fun realSaving() = saving("real_saving")
    @Test @Config(qualifiers = G2) fun realSavingLight() = saving("real_saving_light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun realSavingAmoled() = saving("real_saving_amoled", ThemeMode.AMOLED)
    /** The size of a file is not known: only the ember. */
    @Test @Config(qualifiers = G2) fun realSavingUnknown() = saving("real_saving_unknown", progress = null)

    /** Every bar has its hints in one order, by the role of the button, whatever is printed on it. */
    @Test fun hintsInOrder() {
        val order = mutableListOf<List<String>>()
        val letters = mutableListOf<List<String>>()
        val looks = listOf(Look(palette(ThemeMode.DARK, 0), false), Look(palette(ThemeMode.DARK, 0), true), Look(palette(ThemeMode.DARK, 0), true, swapped = true))
        rule.setContent {
            looks.forEach { look ->
                androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look) {
                    val h = fireHints(listOf("Start" to "Tabs", "B" to "Back", "Y" to "Bookmarks", "A" to "Click", "Select" to "Menu", "X" to "Address", "L1/R1" to "Page"))
                    order += h.map { (it.onClick as HintButton).role }
                    letters += h.map { it.key }
                }
            }
        }
        rule.waitForIdle()
        org.junit.Assert.assertTrue(order.size >= 3)
        for (o in order) org.junit.Assert.assertEquals(listOf("R1", "A", "X", "Y", "B", "Select", "Start"), o)
        org.junit.Assert.assertTrue("$letters", letters.any { it[1] == "A" } && letters.any { it[1] == "B" })
    }

    /** On the start page the D-pad reaches the button of the downloads, and gets back up. */
    @Test @Config(qualifiers = G2) fun downloadsByDpad() {
        var focus: androidx.compose.ui.focus.FocusManager? = null
        var opened = 0
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons, LocalController provides true) {
                focus = androidx.compose.ui.platform.LocalFocusManager.current
                ProvideFire {
                    val first = remember { androidx.compose.ui.focus.FocusRequester() }
                    Column(Modifier.fillMaxSize()) {
                        Top(start = true)
                        Box(Modifier.weight(1f).fillMaxWidth()) { StartPageView(marks, private = false, compact = false, first = first, open = {}, hold = {}) }
                        BrowseBar(startHints(true), own = { DownloadsButton(null, null) { opened++ } })
                    }
                }
            }
        }
        rule.waitForIdle()
        fun here(): Boolean { rule.waitForIdle(); return rule.onNode(hasContentDescription("Downloads")).fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused) == true }
        fun move(d: androidx.compose.ui.focus.FocusDirection) = rule.runOnIdle { focus!!.moveFocus(d) }
        rule.onNode(hasText("Wikipedia") and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        var steps = 0
        while (!here()) { org.junit.Assert.assertTrue("down never reaches it", steps++ < 6); move(androidx.compose.ui.focus.FocusDirection.Down) }
        rule.onNode(hasContentDescription("Downloads")).performClick()
        org.junit.Assert.assertEquals(1, opened)
        move(androidx.compose.ui.focus.FocusDirection.Up)
        org.junit.Assert.assertFalse("up stays on it", here())
    }

    /** The real app: the button is there on a wide screen and opens the downloads; on 4:3 and on a phone there is none. */
    private fun downloadsButtonThere(there: Boolean) = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false; a.touring = false; a.dialog = null
        a.prefs.hintMode = 0
        a.settingsVersion++
        letRun(400)
        val node = rule.onAllNodes(hasContentDescription("Downloads"))
        org.junit.Assert.assertEquals(if (there) 1 else 0, node.fetchSemanticsNodes().size)
        if (there) {
            node[0].performSemanticsAction(SemanticsActions.OnClick)
            letRun(100)
            org.junit.Assert.assertTrue("${a.dialog}", a.dialog is Dlg.Downloads)
            letRun(200)
            org.junit.Assert.assertEquals("a window has no such button", 0, rule.onAllNodes(hasContentDescription("Downloads") and hasClickAction()).fetchSemanticsNodes().size)
        }
    }
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi") fun downloadsButtonWide() = downloadsButtonThere(true)
    @Test @Config(qualifiers = SQUARE) fun downloadsButtonSquare() = downloadsButtonThere(false)
    @Test @Config(qualifiers = PHONE) fun downloadsButtonPhone() = downloadsButtonThere(false)

    /** The ember in the address bar is for pages: one that turns out to be a file leaves nothing, neither lit nor out. */
    @Test fun fileIsNoPage() {
        val tab = Tab(org.mozilla.geckoview.GeckoSession(), false).apply { url = "https://example.org/" }
        var work: FireWork? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { work = pageWork(tab) }
        fun go(ms: Long) { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(ms) }
        go(100); org.junit.Assert.assertNull(work)
        tab.progress = 20; go(600); org.junit.Assert.assertEquals(FireWork.Working, work)
        tab.progress = 100; go(100); org.junit.Assert.assertEquals("a page", FireWork.Done, work)
        go(1500); org.junit.Assert.assertNull(work)
        // a file, before or after the engine says that the page ended
        for (first in listOf(true, false)) {
            tab.failed = false; tab.progress = 20; go(600); org.junit.Assert.assertEquals(FireWork.Working, work)
            if (first) tab.files++
            tab.failed = true; tab.progress = 100
            if (!first) tab.files++
            repeat(20) { go(50); org.junit.Assert.assertNull("a file", work) }
        }
    }

    private val marks = listOf(
        Bookmark("Wikipedia", "https://wikipedia.org"), Bookmark("SteamGridDB", "https://steamgriddb.com"), Bookmark("GitHub", "https://github.com"),
        Bookmark("Reddit", "https://reddit.com"), Bookmark("YouTube", "https://youtube.com"), Bookmark("Speedrun", "https://speedrun.com"),
    )

    /** New tab: Wildfire's start page (StartPageView) under the header with "Search or type an address". */
    @Test fun realNewTab() = realScreen("real_newtab") { NewTab() }

    /** The same without a bookmark: the empty page with its button, which has the focus in the app. */
    private val typeAnAddress = { focusOn("Type an address") }
    @Test @Config(qualifiers = G2) fun realNewTabEmpty() = realScreen("real_newtab_empty", focus = typeAnAddress) { NewTab(emptyList()) }
    @Test @Config(qualifiers = SQUARE) fun realNewTabEmptySquare() = realScreen("real_newtab_empty_43", square = true, focus = typeAnAddress) { NewTab(emptyList()) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realNewTabEmptyOneToOne() = realScreen("real_newtab_empty_11", square = true, focus = typeAnAddress) { NewTab(emptyList()) }
    @Test @Config(qualifiers = PHONE) fun realNewTabEmptyPhone() = realScreen("real_newtab_empty_phone", phone = true) { NewTab(emptyList()) }
    @Test @Config(qualifiers = G2) fun realNewTabEmptyPrivate() = realScreen("real_newtab_empty_private", focus = typeAnAddress) { NewTab(emptyList(), private = true) }

    @Composable
    private fun NewTab(marks: List<Bookmark> = this.marks, private: Boolean = false) {
        Column(Modifier.fillMaxSize()) {
            Top(start = true, private = private)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                StartPageView(marks, private = private, compact = LocalCompact.current, first = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }, open = {}, hold = {})
            }
            Bottom(startHints(marks.isNotEmpty()), page = false)
        }
    }

    /** Tabs on a handheld: Wildfire's own tab view (TabsFrame, Segment, NewTabCard, TabCard) over the page, a start tab first. */
    @Test fun realTabs() = realScreen("real_tabs") { Tabs() }

    @Composable
    private fun Tabs(privateStart: Boolean = false) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                Top()
                FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
                // the page's hints are gone while the tabs are open
                Bottom(emptyList())
            }
            val compact = LocalCompact.current
            val faces = listOf(
                TabFace(if (privateStart) "Private tab" else "New tab", "Start page", null, isStart = true, private = privateStart),
                TabFace("Super Metroid – Wikipedia", "en.wikipedia.org", null, isStart = false, private = false, url = "https://en.wikipedia.org/wiki/Super_Metroid"),
                TabFace("Releases · hearth_frontend", "github.com", null, isStart = false, private = false, url = "https://github.com/robsretroroom/hearth_frontend/releases"),
                TabFace("Retroid Pocket G2 setup", "reddit.com", null, isStart = false, private = false, url = "https://reddit.com/r/SBCGaming"),
            )
            TabsFrame(
                compact = compact, count = "4 open, 0 private", trap = Modifier, close = {},
                segments = { Segment("Normal · 4", true) {}; Segment("Private · 0", false) {} },
            ) {
                val new: @Composable (Modifier) -> Unit = { m -> NewTabCard("New tab", m, remember { androidx.compose.ui.focus.FocusRequester() }, compact, onFocus = {}) {} }
                val card: @Composable (Int, Modifier) -> Unit = { i, m ->
                    TabCard(
                        faces[i], i, i == 1, remember { androidx.compose.ui.focus.FocusRequester() }, m,
                        below = !compact, prev = null, next = null, onX = {}, onCardFocus = {}, onSwitch = {},
                    ) {}
                }
                val down = rememberScrollState()
                // a handheld: one row; a phone: two columns, New tab first (as TabsPanel lays them out)
                if (!compact) Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                    new(Modifier.width(TAB_NEW_W))
                    faces.indices.forEach { card(it, Modifier.width(TAB_CARD_W)) }
                } else Column(Modifier.weight(1f, fill = false).fireListFade(down).verticalScroll(down).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                    (-1..faces.lastIndex).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                            row.forEach { if (it < 0) new(Modifier.weight(1f)) else card(it, Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                HintBar(listOf("A" to "Switch", "X" to "Close tab", "Y" to "New tab", "R1" to "Private tabs", "B" to "Hide"), side = 0.dp)
                if (compact && !LocalController.current) Spacer(Modifier.height(12.dp))
            }
        }
    }

    /** Find bar: Wildfire's own bar (FindBarView) at the top of the page, "hearth" found 3 of 12 times. */
    @Test fun realFind() = realScreen("real_find") { Find() }

    @Composable
    private fun Find() {
        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            Top()
            FindBarView("hearth", {}, "3 of 12", androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }, {}, {}, {}, {})
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
            Bottom(findHints)
        }
    }

    private val field = androidx.compose.ui.focus.FocusRequester()

    /** Typing an address: Wildfire's own field (AddressView) over the header's address bar, and its suggestions under it. */
    @Composable
    private fun Addressing(keyboard: Boolean = false) {
        var at by remember { mutableStateOf<Rect?>(null) }
        var onRow by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                Top(ownField = !onRow) { at = it.boundsInRoot() }
                FireWildfireSheet(Modifier.weight(1f).fillMaxWidth(), edge = keyboard) { WikiPage() }
                // the hint bar is away while the keyboard is open
                if (!keyboard) Bottom(emptyList(), downloads = false)
            }
            at?.let { bar ->
                AddressView(
                    bar = bar, barHeight = if (keyboard || LocalCompact.current && !LocalController.current) 0.dp else FireSpec.BAR, value = TextFieldValue("super met", TextRange(9)), onValue = {},
                    hint = "Search with DuckDuckGo or type an address",
                    items = listOf(
                        WildfireSuggestion("Super Metroid – Wikipedia", "History"), WildfireSuggestion("super metroid speedrun", "Search"),
                        WildfireSuggestion("super metroid map", "Search"), WildfireSuggestion("super metroid rom hacks", "Search"),
                    ),
                    field = field, trap = Modifier, onRow = { onRow = it }, onGo = {}, onOpen = {}, onClose = {},
                )
            }
            if (!keyboard && !(LocalCompact.current && !LocalController.current)) WindowHints(addressHints(onRow, "super met"))
        }
    }

    /** Address and suggestions, the focus on the field. */
    @Test fun realAddress() = realScreen("real_address", focus = { rule.runOnIdle { field.requestFocus() } }) { Addressing() }

    /** The same on the G2 with Ember open (the empty part below): full size, and the suggestions scroll in the room that is left. */
    @Test @Config(qualifiers = G2) fun realAddressKeyboard() = realScreen("real_address_keyboard", focus = { rule.runOnIdle { field.requestFocus() } }) {
        Box(Modifier.fillMaxWidth().height(G2_ROOM)) { Addressing(keyboard = true) }
    }

    /** Address and suggestions, the focus on a suggestion: the address bar is quiet, the hint says Open. */
    @Test fun realAddressRow() = realScreen("real_address_row", focus = { focusOn("super metroid speedrun") }) { Addressing() }

    /** New tab with the focus on a bookmark: its letter tile on the cream. */
    @Test fun realNewTabFocus() = realScreen("real_newtab_focus", focus = { focusOn("Wikipedia") }) { NewTab() }

    /** Tabs with the focus on the open tab's card: its title in the accent on the cream. */
    @Test fun realTabsFocus() = realScreen("real_tabs_focus", focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }

    @Test fun realTabsFocusLight() = realScreen("real_tabs_focus_light", ThemeMode.LIGHT, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }

    /** Tabs with the focus on a start tab and on a private start tab: the logo and the mask on the cream. */
    @Test fun realTabsFocusStart() = realScreen("real_tabs_focus_start", focus = { focusOn("Start page") }) { Tabs() }
    @Test fun realTabsFocusPrivate() = realScreen("real_tabs_focus_private", focus = { focusOn("Private tab") }) { Tabs(privateStart = true) }

    /** Only what opens, without what lies behind it: for the pictures with "See-through menus", which draw that themselves. */
    private var onlyTop = false
    /** As in the app, the hints behind a window go while it is open. */
    private var windowOpen by mutableStateOf(false)

    /** A window with a list over the dimmed page; it ends above the hint bar, which shows the window's hints, on 4:3 too. On a phone used by touch there is no hint bar. */
    @Composable
    private fun Window(view: @Composable (androidx.compose.ui.unit.Dp, (List<Pair<String, String>>) -> Unit) -> Unit) {
        var hints by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
        val bar = !(LocalCompact.current && !LocalController.current)
        Box(Modifier.fillMaxSize()) {
            if (!onlyTop) Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                Top()
                FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
                Bottom(emptyList(), downloads = false)
            }
            if (onlyTop) androidx.compose.runtime.SideEffect { windowOpen = true }
            view(if (bar) FireSpec.BAR else 0.dp) { hints = it }
            if (bar) WindowHints(hints)
        }
    }

    private val entries = listOf(Entry.Folder("Games", 4), Entry.Folder("Reading", 1)) + marks.map { Entry.Mark(it) }

    @Composable
    private fun BookmarkWindow(folder: String? = null, list: List<Entry> = entries) =
        Window { bar, hints -> BookmarksView(folder, list, canExport = true, bar = bar, trap = Modifier, act = BookmarkActions(), onHints = hints) {} }

    private val visits = listOf(
        Visit("https://en.wikipedia.org/wiki/Super_Metroid", "Super Metroid – Wikipedia", 1), Visit("https://github.com/robsretroroom/hearth_frontend/releases", "Releases · hearth_frontend", 2),
        Visit("https://reddit.com/r/SBCGaming", "Retroid Pocket G2 setup", 3), Visit("https://steamgriddb.com", "SteamGridDB", 4),
        Visit("https://youtube.com", "YouTube", 5), Visit("https://speedrun.com", "Speedrun", 6), Visit("https://wikipedia.org", "Wikipedia", 7),
        Visit("https://duckduckgo.com", "DuckDuckGo", 8), Visit("https://github.com", "GitHub", 9),
    )
    private val ages = listOf("8 min. ago", "1 hr. ago", "Yesterday", "Yesterday", "2 days ago", "2 days ago", "3 days ago", "3 days ago", "4 days ago")

    @Composable
    private fun HistoryWindow(list: List<Visit> = visits) =
        Window { bar, hints -> HistoryView(list, { ages[it.toInt() - 1] }, bar, Modifier, {}, {}, {}, hints) {} }

    /** Bookmarks: the window with folders first, the focus on the first row; a page's row with the focus; inside a folder; empty. */
    @Test fun realBookmarks() = realScreen("real_bookmarks") { BookmarkWindow() }
    @Test fun realBookmarksRow() = realScreen("real_bookmarks_row", focus = { focusOn("Wikipedia") }) { BookmarkWindow() }
    @Test fun realBookmarksFolder() = realScreen("real_bookmarks_folder") { BookmarkWindow("Games", entries.drop(2).take(3)) }
    @Test fun realBookmarksEmpty() = realScreen("real_bookmarks_empty") { BookmarkWindow(list = emptyList()) }
    @Test fun realBookmarksLight() = realScreen("real_bookmarks_light", ThemeMode.LIGHT) { BookmarkWindow() }
    @Test @Config(qualifiers = PHONE) fun realBookmarksPhone() = realScreen("real_bookmarks_phone", phone = true) { BookmarkWindow() }

    /** History: the same window with "Clear all"; on the G2 the list scrolls inside; the round X with the focus; empty. */
    @Test fun realHistory() = realScreen("real_history") { HistoryWindow() }
    @Test @Config(qualifiers = G2) fun realHistoryG2() = realScreen("real_history_g2") { HistoryWindow() }
    @Test fun realHistoryRemove() = realScreen("real_history_remove", focus = {
        rule.onAllNodes(hasContentDescription("Remove") and hasClickAction())[1].performSemanticsAction(SemanticsActions.RequestFocus)
    }) { HistoryWindow() }
    @Test fun realHistoryEmpty() = realScreen("real_history_empty") { HistoryWindow(emptyList()) }
    @Test fun realHistoryLight() = realScreen("real_history_light", ThemeMode.LIGHT) { HistoryWindow() }
    @Test @Config(qualifiers = PHONE) fun realHistoryPhone() = realScreen("real_history_phone", phone = true) { HistoryWindow() }

    /** Taking pages off the list one after the other: the row in the place of the removed one gets the focus, so X takes that one next. */
    @Test fun removeGoesOn() {
        val list = androidx.compose.runtime.mutableStateListOf(*visits.take(3).toTypedArray())
        var hints = emptyList<Pair<String, String>>()
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { HistoryView(list, { "" }, 0.dp, Modifier, {}, { list.remove(it) }, {}, { hints = it }) {} }
            }
        }
        rule.waitForIdle()
        focusOn(visits[1].title)
        rule.waitForIdle()
        rule.runOnIdle { MainActivity.removeFocused?.invoke() }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(listOf(visits[0], visits[2]), list.toList())
        rule.onNode(hasText(visits[2].title) and hasClickAction()).assertIsFocused()
        // the last row: the one before it gets the focus
        rule.runOnIdle { MainActivity.removeFocused?.invoke() }
        rule.waitForIdle()
        rule.onNode(hasText(visits[0].title) and hasClickAction()).assertIsFocused()
        org.junit.Assert.assertEquals(listOf("A" to "Open", "X" to "Remove", "B" to "Close"), hints)
        rule.runOnIdle { MainActivity.removeFocused?.invoke() }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("B" to "Close"), hints)
    }

    private val mb = 1024L * 1024
    /** One of each: complete, running with and without a known size, paused, waiting, cut off without a way to go on, and failed from the start. */
    private fun files() = listOf(
        Download("Cauldron-0.4.0.apk", "", 19_084_083).apply { state = DState.DONE },
        Download("chrono_trigger_manual.pdf", "", 32_505_856, "https://example.org/a").apply { done = 13_002_342; parts = true },
        Download("live_recording.mp3", "", -1, "https://example.org/b").apply { done = 4_404_019 },
        Download("bios_pack.zip", "", 12 * mb, "https://example.org/c").apply { done = 62 * mb / 10; parts = true; state = DState.PAUSED },
        Download("soundtrack.flac", "", 48 * mb, "https://example.org/d").apply { done = 31 * mb; parts = true; state = DState.WAITING },
        Download("wallpaper_hearth.png", "", 5 * mb, "https://example.org/e").apply { done = 2 * mb; state = DState.FAILED },
    )

    @Composable
    private fun DownloadWindow() {
        val list = remember { files() }
        Window { bar, hints -> DownloadsView(list, bar, Modifier, {}, { _, _ -> }, {}, hints) {} }
    }

    /** Downloads: one of each; then the focus on "Pause", on a paused one, on the one that failed, and the question of X. */
    @Test fun realDownloads() = realScreen("real_downloads") { DownloadWindow() }
    @Test fun realDownloadsPause() = realScreen("real_downloads_pause", focus = {
        rule.onAllNodes(hasText("Pause") and hasClickAction())[0].performSemanticsAction(SemanticsActions.RequestFocus)
    }) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun realDownloadsPaused() = realScreen("real_downloads_paused", focus = { focusOn("bios_pack.zip") }) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun realDownloadsRemove() = realScreen("real_downloads_remove") {
        Window { bar, hints -> ConfirmView("Remove bios_pack.zip?", "What is loaded so far is deleted.", "Remove", "Cancel", bar, Modifier, hints, {}) {} }
    }
    @Test fun realDownloadsFailed() = realScreen("real_downloads_failed", focus = { focusOn("wallpaper_hearth.png") }) { DownloadWindow() }
    @Test fun realDownloadsLight() = realScreen("real_downloads_light", ThemeMode.LIGHT) { DownloadWindow() }
    @Test @Config(qualifiers = PHONE) fun realDownloadsPhone() = realScreen("real_downloads_phone", phone = true) { DownloadWindow() }

    /** The words of a download, its hints, and where the focus goes when its button does: to its row. */
    @Test fun wordsOfDownloads() {
        val list = files()
        org.junit.Assert.assertEquals(listOf(null, "Pause", "Pause", "Continue", "Continue", "Start again"), list.map { it.word })
        org.junit.Assert.assertEquals("Paused \u00B7 6.2 MB of 12 MB", list[3].line)
        org.junit.Assert.assertEquals("Waiting \u00B7 31 MB of 48 MB", list[4].line)
        org.junit.Assert.assertEquals("Failed \u00B7 2 MB of 5 MB", list[5].line)
        var hints = emptyList<Pair<String, String>>()
        val asked = mutableListOf<String>()
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { DownloadsView(list, 0.dp, Modifier, { asked += "open ${it.name}" }, { i, d -> asked += "remove $i ${d.name}" }, {}, { hints = it }) {} }
            }
        }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("A" to "Open", "X" to "Remove", "B" to "Close"), hints)
        focusOn(list[3].name); rule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("A" to "Continue", "X" to "Remove", "B" to "Close"), hints)
        rule.runOnIdle { MainActivity.removeFocused?.invoke() }
        rule.onAllNodes(hasText("Pause") and hasClickAction())[0].performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        org.junit.Assert.assertEquals(listOf("A" to "Pause", "X" to "Remove", "B" to "Close"), hints)
        rule.onAllNodes(hasText("Pause") and hasClickAction())[0].performClick()
        org.junit.Assert.assertEquals(listOf("remove 3 bios_pack.zip", "open chrono_trigger_manual.pdf"), asked)
        rule.runOnIdle { list[1].state = DState.PAUSED }
        rule.waitForIdle()
        org.junit.Assert.assertEquals("the same button, another word", listOf("A" to "Continue", "X" to "Remove", "B" to "Close"), hints)
        rule.runOnIdle { list[1].state = DState.DONE }
        rule.waitForIdle()
        rule.onNode(hasText(list[1].name) and hasClickAction()).assertIsFocused()
        org.junit.Assert.assertEquals(listOf("A" to "Open", "X" to "Remove", "B" to "Close"), hints)
    }

    /** X on a file that is not complete asks first; Cancel leaves everything as it was. A complete one goes at once, and its file stays. */
    @Test fun removeAsksFirst() = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false
        val real = Downloads.items.toList()
        Downloads.items.clear()
        Downloads.items.addAll(files().filter { it.state != DState.RUNNING && it.state != DState.WAITING })
        try {
            a.dialog = Dlg.Downloads
            fun settle() = letRun(500)
            fun x(name: String) {
                settle()
                // its row is where the file is in the list
                rule.onAllNodes(hasContentDescription("Remove") and hasClickAction())[Downloads.items.indexOfFirst { it.name == name }].performSemanticsAction(SemanticsActions.OnClick)
                settle()
            }
            x("bios_pack.zip")
            val ask = a.dialog as Dlg.Confirm
            org.junit.Assert.assertEquals("What is loaded so far is deleted.", ask.message)
            org.junit.Assert.assertEquals(3, Downloads.items.size)
            a.closeDialog()
            org.junit.Assert.assertEquals(3, Downloads.items.size)
            org.junit.Assert.assertTrue(a.dialog is Dlg.Downloads)
            x("bios_pack.zip")
            val yes = a.dialog as Dlg.Confirm
            a.dialog = null; yes.onYes()
            org.junit.Assert.assertEquals(listOf("Cauldron-0.4.0.apk", "wallpaper_hearth.png"), Downloads.items.map { it.name })
            x("Cauldron-0.4.0.apk")
            org.junit.Assert.assertEquals(listOf("wallpaper_hearth.png"), Downloads.items.map { it.name })
        } finally { Downloads.items.clear(); Downloads.items.addAll(real) }
    }

    /** Hearth's sound volume only counts while Match Hearth is on and Hearth has sent one. */
    @Test fun whoseVolume() {
        val prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
        prefs.soundVolume = 70
        prefs.hearthVolume = 40
        prefs.matchHearth = false
        org.junit.Assert.assertEquals(null, Sounds.hearthVolume(prefs))
        Sounds.apply(prefs)
        org.junit.Assert.assertEquals(0.7f, Sounds.volume, 0.001f)
        prefs.matchHearth = true
        Sounds.apply(prefs)
        org.junit.Assert.assertEquals(0.4f, Sounds.volume, 0.001f)
        prefs.hearthVolume = -1 // Hearth is gone
        Sounds.apply(prefs)
        org.junit.Assert.assertEquals(0.7f, Sounds.volume, 0.001f)
    }

    /** Android's start screen: Firelight's own background in each theme. */
    @Test fun startScreenFollowsTheTheme() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        // the plain colours: the accent does not tint this window
        for ((mode, fire) in listOf(ThemeMode.DARK to FireMode.Dark, ThemeMode.AMOLED to FireMode.Amoled, ThemeMode.LIGHT to FireMode.Light)) {
            val theme = app.resources.newTheme().apply { applyStyle(startTheme(palette(mode, 0)), true) }
            val at = theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowSplashScreenBackground))
            org.junit.Assert.assertEquals("$mode", firePal(fire).bg.toArgb(), at.getColor(0, 1))
            at.recycle()
        }
    }

    /** GitHub's list with these releases in this order, each with its APK; [bare]: these have none. */
    private fun releases(vararg tags: String, bare: List<String> = emptyList()) = org.json.JSONArray(tags.map { tag ->
        val name = "Wildfire-" + tag.removePrefix("v")
        val files = if (tag in bare) listOf("$name.apk.sha256") else listOf("$name.apk", "$name.apk.sha256")
        org.json.JSONObject().put("tag_name", tag).put("prerelease", tag.contains('-')).put("assets", org.json.JSONArray(files.map { org.json.JSONObject().put("name", it) }))
    })

    /** GitHub lists the releases of one day as rc9, rc8, rc7, rc10: the highest version counts, not the first one. */
    @Test fun highestVersionCounts() {
        val day = arrayOf("v0.3.0-rc9", "v0.3.0-rc8", "v0.3.0-rc7", "v0.3.0-rc10", "v0.2.0")
        fun offer(list: org.json.JSONArray, current: String, pre: Boolean = true) = Updater.newest(list, current, pre)?.optString("tag_name")
        org.junit.Assert.assertEquals("v0.3.0-rc10", offer(releases(*day), "0.3.0-rc9"))
        org.junit.Assert.assertEquals("v0.3.0-rc10", offer(releases(*day), "0.2.0"))
        // an older one is never offered
        org.junit.Assert.assertNull(offer(releases(*day), "0.3.0-rc10"))
        org.junit.Assert.assertNull(offer(releases(*day), "0.3.0-rc11"))
        org.junit.Assert.assertNull(offer(releases(*day), "0.3.0"))
        org.junit.Assert.assertNull(offer(releases(*day), "0.3.0-rc9", pre = false))
        // a test version finds the full one, wherever it stands and with both settings
        for (pre in listOf(true, false)) for (list in listOf(releases("v0.3.0", *day), releases(*day, "v0.3.0"))) {
            org.junit.Assert.assertEquals("v0.3.0", offer(list, "0.3.0-rc10", pre))
            org.junit.Assert.assertNull(offer(list, "0.3.0", pre))
        }
        // one without an APK is passed over
        org.junit.Assert.assertEquals("v0.3.0-rc9", offer(releases(*day, bare = listOf("v0.3.0-rc10")), "0.3.0-rc8"))
        org.junit.Assert.assertNull(offer(releases(*day, bare = listOf("v0.3.0-rc10")), "0.3.0-rc9"))
    }

    /** "Include pre-releases" is on at first in a test version and off in a full one; once it was set, that counts in both. */
    @Test fun preReleasesAtFirst() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val kept = app.getSharedPreferences("wildfire", android.content.Context.MODE_PRIVATE)
        fun of(version: String) = Prefs(app, version).preReleases
        try {
            kept.edit().remove("preReleases").commit()
            org.junit.Assert.assertTrue(of("0.3.0-rc11"))
            org.junit.Assert.assertTrue(of("0.4.0-beta1"))
            org.junit.Assert.assertFalse(of("0.3.0"))
            org.junit.Assert.assertFalse(of("0.3.0-debug"))
            for (chosen in listOf(false, true)) {
                Prefs(app, "0.3.0-rc11").preReleases = chosen
                for (v in listOf("0.3.0-rc11", "0.3.0")) org.junit.Assert.assertEquals("$v, set to $chosen", chosen, of(v))
            }
        } finally { kept.edit().remove("preReleases").commit() }
    }

    /** On a 4:3 screen the first press on a controller brings the key in "Back" and nothing else, no hints either: the button with the focus keeps it, and stays where it is. */
    @Test @Config(qualifiers = SQUARE) fun setupButtonsStay() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); setup = true }
        var pad by mutableStateOf(false)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons, LocalCompact provides true, LocalController provides pad,
            ) { ProvideFire { SetupScreen(a, {}) } }
        }
        for (step in SetupStep.entries) {
            rule.runOnIdle { pad = false; a.prefs.setupStep = step.ordinal; a.settingsVersion++ }
            rule.waitForIdle()
            val word = when (step) { SetupStep.DONE -> "Start browsing"; SetupStep.EXTRAS -> "Skip"; else -> "Next" }
            fun next() = rule.onNode(hasText(word) and hasClickAction()).fetchSemanticsNode()
            fun focused() = next().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused) == true
            fun hints() = rule.onAllNodes(hasContentDescription("A, Select")).fetchSemanticsNodes().size
            rule.onNode(hasText(word) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
            rule.waitForIdle()
            org.junit.Assert.assertTrue("$step: focus", focused())
            val place = next().boundsInRoot
            val all = rule.onRoot().fetchSemanticsNode().size
            val u = rule.density.density
            org.junit.Assert.assertEquals("$step: 16 above the edge", all.height - 16 * u, place.bottom, 1.5f)
            org.junit.Assert.assertEquals("$step: 56 high", 56 * u, place.height, 1.5f)
            org.junit.Assert.assertEquals("$step: at the right, also alone", all.width - 24 * u, place.right, 1.5f)
            rule.runOnIdle { pad = true }
            rule.waitForIdle()
            org.junit.Assert.assertEquals("$step: no hints", 0, hints())
            org.junit.Assert.assertEquals("$step: it moved", place, next().boundsInRoot)
            org.junit.Assert.assertTrue("$step: it lost the focus", focused())
        }
    }

    /**
     * The setup on a phone held upright, [wide] units: in every step the buttons stand in one large row, 16 above the edge, no word is cut, the row stands clear
     * of Android's own bar and above an open keyboard, and neither that nor a controller's first press takes the focus or moves them.
     */
    private fun setupUpright(wide: Int) {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); setup = true }
        var pad by mutableStateOf(false)
        var view: android.view.View? = null
        rule.setContent {
            view = androidx.compose.ui.platform.LocalView.current
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons, LocalCompact provides true, LocalController provides pad,
            ) {
                ProvideFire {
                    Box(Modifier.fillMaxSize().imePadding()) {
                        SetupScreen(a, {})
                    }
                }
            }
        }
        val u = rule.density.density
        val screen = rule.onRoot().fetchSemanticsNode().size
        org.junit.Assert.assertEquals("the width", wide.toFloat(), screen.width / u, 1f)
        /** Android's own bar and the keyboard, as high as given. */
        fun insets(bar: Int, keyboard: Int) {
            val i = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars(), androidx.core.graphics.Insets.of(0, 0, 0, (bar * u).toInt()))
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, (keyboard * u).toInt())).build()
            rule.runOnUiThread { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(view!!, i) }
            rule.waitForIdle()
        }
        for (step in SetupStep.entries) {
            rule.runOnIdle { pad = false; a.prefs.setupStep = step.ordinal; a.settingsVersion++ }
            rule.waitForIdle()
            val word = when (step) { SetupStep.DONE -> "Start browsing"; SetupStep.EXTRAS -> "Skip"; else -> "Next" }
            val words = listOfNotNull(if (step.ordinal > 0) "Back" else null, word)
            fun button(w: String) = rule.onNode(hasText(w) and hasClickAction()).fetchSemanticsNode()
            /** Every button of the line is whole, and its lower edge stands within a bar's height over [free]. */
            fun whole(where: String, free: Int) {
                val end = screen.height - free * u
                for (w in words) {
                    val n = button(w)
                    val at = n.positionInRoot
                    val b = n.boundsInRoot
                    org.junit.Assert.assertTrue("$step, $where: $w is cut, $b of ${n.size}", kotlin.math.abs(b.width - n.size.width) <= 1f && kotlin.math.abs(b.height - n.size.height) <= 1f && at.x >= 0f && at.x + n.size.width <= screen.width)
                    org.junit.Assert.assertTrue("$step, $where: $w stands at $b, not over $end", b.bottom <= end - 15 * u && b.top >= end - 73 * u)
                    val r = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                    rule.onNode(hasText(w) and androidx.compose.ui.test.hasAnyAncestor(hasClickAction()), useUnmergedTree = true).fetchSemanticsNode()
                        .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(r)
                    org.junit.Assert.assertTrue("$step, $where: the word $w is cut", r[0].lineCount == 1 && !r[0].didOverflowHeight && !r[0].isLineEllipsized(0) && r[0].getLineRight(0) <= r[0].size.width + 1)
                }
                org.junit.Assert.assertTrue("$step, $where: it lost the focus", button(word).config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused) == true)
            }
            insets(0, 0)
            rule.onNode(hasText(word) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
            rule.waitForIdle()
            whole("by touch", 0)
            val place = button(word).boundsInRoot
            insets(48, 0); whole("over Android's bar", 48)
            insets(48, 330); whole("over the keyboard", 330)
            insets(0, 330); whole("over the keyboard alone", 330)
            insets(0, 0)
            rule.runOnIdle { pad = true }
            rule.waitForIdle()
            whole("with a controller", 0)
            org.junit.Assert.assertEquals("$step: it moved", place, button(word).boundsInRoot)
            insets(0, 330); whole("controller, over the keyboard", 330)
            insets(0, 0)
        }
    }
    /** 360 and 411 units, narrower than any phone has in Wildfire, and what phones of 360 and 411 dp have there (ScaleSpec). */
    @Test @Config(qualifiers = "w360dp-h780dp-port-hdpi") fun setupUpright360() = setupUpright(360)
    @Test @Config(qualifiers = "w411dp-h891dp-port-hdpi") fun setupUpright411() = setupUpright(411)
    @Test @Config(qualifiers = "w444dp-h963dp-port-hdpi") fun setupUprightPhone360() = setupUpright(444)
    @Test @Config(qualifiers = PHONE) fun setupUprightPhone411() = setupUpright(466)
    @Test @Config(qualifiers = "w360dp-h780dp-port-hdpi") fun realSetupExtras360() = realScreen("real_setup_extras_360", phone = true) { AppSetup(2) }
    @Test @Config(qualifiers = "w411dp-h891dp-port-hdpi") fun realSetupDone411() = realScreen("real_setup_done_411", phone = true) { AppSetup(4) }

    /** A new private tab: the line that says what it keeps. */
    @Test @Config(qualifiers = G2) fun realNewTabPrivate() = realScreen("real_newtab_private") { NewTab(private = true) }
    @Test @Config(qualifiers = PHONE) fun realNewTabPrivatePhone() = realScreen("real_newtab_private_phone", phone = true) { NewTab(private = true) }

    /** The update check: a test version is only offered with "Include pre-releases", and the rolling build never. */
    @Test fun preReleasesOnlyWhenAsked() {
        val list = releases("latest-debug", "v0.3.0-rc2", "v0.2.1")
        fun offer(current: String, pre: Boolean) = Updater.newest(list, current, pre)?.optString("tag_name")
        org.junit.Assert.assertEquals("v0.2.1", offer("0.2.0", false))
        org.junit.Assert.assertEquals("v0.3.0-rc2", offer("0.2.0", true))
        org.junit.Assert.assertEquals(null, offer("0.2.1", false))
        org.junit.Assert.assertEquals(null, offer("0.3.0-rc2", true))
        org.junit.Assert.assertEquals(null, offer("0.3.0", true))
    }

    /** The messages at the bottom: done, failed and plain news, the longest ones on an upright phone. Each fits on two lines at most. */
    @Test @Config(qualifiers = PHONE) fun realMessagesPhone() = realScreen("real_messages_phone", phone = true) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            listOf(
                Message("Backup saved in Documents/Hearth/Wildfire", true), Message("Confirm button set", true), Message("Copied. Paste it into the issue", true),
                Message("The bookmarks could not be saved there. Pick another folder", false), Message("The language isn't known yet. Try again in a moment", false),
                Message("The update file was damaged. Try again", false), Message("This home screen takes no shortcuts. Use a bookmark", false), Message("Hearth sets this. See Settings, Hearth", null),
                Message("Hold Select to get the controller back", null), Message(newVersion("0.3.0-rc31"), null), Message("Translating… the first time takes longer", null),
            ).forEach { FireMessage(it.text, LocalFire.current, ok = it.ok) }
        }
    }

    /** The quick menu over a page, [gone] from 0 (it stands) to 1 (it is gone). */
    @Composable
    private fun Menu(tab: QamTab, sub: String, hints: List<Pair<String, String>>, gone: Float, start: Boolean = false, rows: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
        val slide = remember { FireQuickSlide().apply { if (gone == 0f) show() else away = gone } }
        Box(Modifier.fillMaxSize()) {
            if (!onlyTop) Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                Top(start = start)
                if (start) Box(Modifier.weight(1f).fillMaxWidth()) { StartPageView(marks, private = false, compact = LocalCompact.current, first = remember { androidx.compose.ui.focus.FocusRequester() }, open = {}, hold = {}) }
                else FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
                Bottom(if (start) startHints(true) else listOf("A" to "Open", "B" to "Back", "X" to "Address", "Y" to "Bookmarks", "Select" to "Menu", "Start" to "Tabs"), page = !start)
            }
            // "This page" isn't there on the start page
            QuickPanel(slide, QamTab.entries.filter { !start || it != QamTab.PAGE }, tab, tab.label, sub, true, if (windowOpen) emptyList() else hints, remember { QamTab.entries.associateWith { androidx.compose.ui.focus.FocusRequester() } }, Modifier, {}, {}, {}, { FireStatus("16:48", 82, LocalFire.current) }, rows)
        }
    }

    @Composable
    private fun MenuPage(gone: Float = 0f, loading: Boolean = false) = Menu(QamTab.PAGE, "en.wikipedia.org · 23 blocked", listOf("L1/R1" to "Tab", "A" to "Select", "B" to "Back"), gone) {
        PageTiles(loading, !loading, true, false, null, {}, {}, {}) {}
        QRow("Find in page", "Or hold X on the page", icon = Icons.find) {}
        QRow("Reader view", "The text of the page, without the rest", icon = Icons.reader) {}
        ZoomRow(1f, true) {}
        QRow("Translate page", "Nothing leaves this device", "Portuguese", Icons.translate) {}
        QRow("Desktop site", "Remembered for en.wikipedia.org", "On", Icons.desktop, ember = true) {}
        QRow("Controller to the page", "For web games. Hold Select to get it back", "Off", Icons.pad, ember = false) {}
        QRow("Share", icon = FireIcons.share) {}
        QRow("Add to home screen", icon = Icons.home) {}
    }

    /** What belongs to all of Wildfire: the first tab on the start page, the second one on a page. */
    @Composable
    private fun MenuWildfire(start: Boolean = false, running: Int = 0) =
        Menu(QamTab.WILDFIRE, downloadsLine(running), listOf("L1/R1" to "Tab", "A" to "Select", "B" to "Back"), 0f, start) { WildfireRows(running, 100) {} }

    @Composable
    private fun MenuQuick(a: String = "Change", start: Boolean = false) = Menu(QamTab.QUICK, "On battery", listOf("L1/R1" to "Tab", "A" to a, "B" to "Back"), 0f, start) {
        SliderRow(Icons.sun, "Brightness", 50, null, {}) {}
        SliderRow(Icons.volume, "Volume", 30, null, {}) {}
        val row = @Composable { a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }
        }
        row({ Tile(Icons.wifi, "Wi-Fi", "Connected", true, it) {} }, { Tile(Icons.bluetooth, "Bluetooth", "Off", false, it) {} })
        row({ Tile(Icons.moon, "Do not disturb", "Off", false, it) {} }, { Tile(Icons.rotate, "Rotation lock", "Off", false, it) {} })
        Tile(Icons.eye, "Keep awake", "Off", false, Modifier.fillMaxWidth()) {}
        QRow("Android settings", icon = Icons.phone, chevron = true) {}
    }

    @Composable
    private fun MenuNotes(music: Boolean = false, start: Boolean = false) = Menu(QamTab.NOTIFICATIONS, "3 waiting", listOf("L1/R1" to "Tab") + if (music) listOf("A" to "Select", "B" to "Back") else listOf("A" to "Open", "X" to "Dismiss", "B" to "Back"), 0f, start) {
        val now = remember { System.currentTimeMillis() }
        if (music) MediaView(MediaInfo("none.music", "Music", "Lo-fi beats to rest to", "Chill Hop", null, false, 65_000, 180_000, 0, 1f), 65_000, null, {}, {}) {}
        listOf(Triple("Discord", "Max", "Up for co-op tonight?"), Triple("Cauldron", "Super Metroid", "State saved"), Triple("Mail", "Your order", "It is on its way")).forEach { (app, title, text) ->
            NotifRow(NItem(app, "none.$app", app, title, text, now, false, null, true), null, {}) {}
        }
        HButton({}, Modifier.fillMaxWidth().height(44.dp), label = "Clear all", icon = Icons.close)
    }

    /** The quick menu, drawn by the app's own code: its tabs, half way in, Light and an upright phone. */
    @Test @Config(qualifiers = G2) fun realQam() = realScreen("real_qam", focus = { focusOn("Reload") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun realQamBookmark() = realScreen("real_qam_bookmark", focus = { focusOn("Bookmark") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun realQamEnd() = realScreen("real_qam_end", focus = { focusOn("Add to home screen") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun realQamStart() = realScreen("real_qam_start", focus = { focusOn("Settings") }) { MenuWildfire(start = true) }
    @Test fun realQamPage() = realScreen("real_qam_page", focus = { focusOn("Desktop site") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun realQamBookmarks() = realScreen("real_qam_bookmarks", focus = { focusOn("Bookmarks") }) { MenuWildfire(running = 2) }
    @Test @Config(qualifiers = G2) fun realQamMoving() = realScreen("real_qam_moving") { MenuPage(0.5f) }
    @Test @Config(qualifiers = G2) fun realQamQuick() = realScreen("real_qam_quick", focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = G2) fun realQamTile() = realScreen("real_qam_tile", focus = { focusOn("Keep awake") }) { MenuQuick("Select") }
    @Test @Config(qualifiers = G2) fun realQamNotifications() = realScreen("real_qam_notifications", focus = { focusOn("Max") }) { MenuNotes() }
    @Test @Config(qualifiers = G2) fun realQamMusic() = realScreen("real_qam_music", focus = { focusOnIcon("Play") }) { MenuNotes(true) }
    @Test @Config(qualifiers = G2) fun realQamMusicNext() = realScreen("real_qam_music_next", focus = { focusOnIcon("Next") }) { MenuNotes(true) }
    @Test @Config(qualifiers = G2) fun realQamLight() = realScreen("real_qam_light", ThemeMode.LIGHT, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = PHONE) fun realQamPhone() = realScreen("real_qam_phone", phone = true) { MenuPage() }

    /** Every tab of the quick menu in each shape, on a page and on the start page. A phone is used by touch and shows no hints. */
    private fun menuTab(tab: QamTab, start: Boolean, shape: String, mode: ThemeMode = ThemeMode.DARK) {
        val touch = shape == "phone"
        val on = when (tab) { QamTab.PAGE -> "Reload"; QamTab.WILDFIRE -> "Settings"; QamTab.QUICK -> "Brightness"; QamTab.NOTIFICATIONS -> "Max" }
        realScreen("real_menu_${tab.name.lowercase()}${if (start) "_start" else ""}_$shape", mode, phone = touch, square = shape == "43" || shape == "11", focus = { if (!touch) focusOn(on) }) {
            when (tab) { QamTab.PAGE -> MenuPage(); QamTab.WILDFIRE -> MenuWildfire(start, if (start) 0 else 1); QamTab.QUICK -> MenuQuick(start = start); QamTab.NOTIFICATIONS -> MenuNotes(start = start) }
        }
    }
    @Test @Config(qualifiers = G2) fun menuPage169() = menuTab(QamTab.PAGE, false, "169")
    @Test @Config(qualifiers = G2) fun menuWildfire169() = menuTab(QamTab.WILDFIRE, false, "169")
    @Test @Config(qualifiers = G2) fun menuWildfireStart169() = menuTab(QamTab.WILDFIRE, true, "169")
    @Test @Config(qualifiers = G2) fun menuQuick169() = menuTab(QamTab.QUICK, false, "169")
    @Test @Config(qualifiers = G2) fun menuQuickStart169() = menuTab(QamTab.QUICK, true, "169")
    @Test @Config(qualifiers = G2) fun menuNotifications169() = menuTab(QamTab.NOTIFICATIONS, false, "169")
    @Test @Config(qualifiers = G2) fun menuNotificationsStart169() = menuTab(QamTab.NOTIFICATIONS, true, "169")
    @Test @Config(qualifiers = SQUARE) fun menuPage43() = menuTab(QamTab.PAGE, false, "43")
    @Test @Config(qualifiers = SQUARE) fun menuWildfire43() = menuTab(QamTab.WILDFIRE, false, "43")
    @Test @Config(qualifiers = SQUARE) fun menuWildfireStart43() = menuTab(QamTab.WILDFIRE, true, "43")
    @Test @Config(qualifiers = SQUARE) fun menuQuick43() = menuTab(QamTab.QUICK, false, "43")
    @Test @Config(qualifiers = SQUARE) fun menuQuickStart43() = menuTab(QamTab.QUICK, true, "43")
    @Test @Config(qualifiers = SQUARE) fun menuNotifications43() = menuTab(QamTab.NOTIFICATIONS, false, "43")
    @Test @Config(qualifiers = SQUARE) fun menuNotificationsStart43() = menuTab(QamTab.NOTIFICATIONS, true, "43")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuPage11() = menuTab(QamTab.PAGE, false, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuWildfire11() = menuTab(QamTab.WILDFIRE, false, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuWildfireStart11() = menuTab(QamTab.WILDFIRE, true, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuQuick11() = menuTab(QamTab.QUICK, false, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuQuickStart11() = menuTab(QamTab.QUICK, true, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuNotifications11() = menuTab(QamTab.NOTIFICATIONS, false, "11")
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuNotificationsStart11() = menuTab(QamTab.NOTIFICATIONS, true, "11")
    @Test @Config(qualifiers = PHONE) fun menuPagePhone() = menuTab(QamTab.PAGE, false, "phone")
    @Test @Config(qualifiers = PHONE) fun menuWildfirePhone() = menuTab(QamTab.WILDFIRE, false, "phone")
    @Test @Config(qualifiers = PHONE) fun menuWildfireStartPhone() = menuTab(QamTab.WILDFIRE, true, "phone")
    @Test @Config(qualifiers = PHONE) fun menuQuickPhone() = menuTab(QamTab.QUICK, false, "phone")
    @Test @Config(qualifiers = PHONE) fun menuQuickStartPhone() = menuTab(QamTab.QUICK, true, "phone")
    @Test @Config(qualifiers = PHONE) fun menuNotificationsPhone() = menuTab(QamTab.NOTIFICATIONS, false, "phone")
    @Test @Config(qualifiers = PHONE) fun menuNotificationsStartPhone() = menuTab(QamTab.NOTIFICATIONS, true, "phone")
    @Test @Config(qualifiers = G2) fun menuPageLight() = menuTab(QamTab.PAGE, false, "light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun menuPageAmoled() = menuTab(QamTab.PAGE, false, "amoled", ThemeMode.AMOLED)
    @Test @Config(qualifiers = G2) fun menuWildfireLight() = menuTab(QamTab.WILDFIRE, false, "light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun menuWildfireAmoled() = menuTab(QamTab.WILDFIRE, false, "amoled", ThemeMode.AMOLED)
    @Test @Config(qualifiers = G2) fun menuQuickLight() = menuTab(QamTab.QUICK, false, "light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun menuQuickAmoled() = menuTab(QamTab.QUICK, false, "amoled", ThemeMode.AMOLED)
    @Test @Config(qualifiers = G2) fun menuNotificationsLight() = menuTab(QamTab.NOTIFICATIONS, false, "light", ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun menuNotificationsAmoled() = menuTab(QamTab.NOTIFICATIONS, false, "amoled", ThemeMode.AMOLED)
    /** "Stop loading" is the longest word of the four. */
    @Test @Config(qualifiers = G2) fun menuLoading() = realScreen("real_menu_loading_169", focus = { focusOn("Stop loading") }) { MenuPage(loading = true) }
    @Test @Config(qualifiers = SQUARE) fun menuLoadingSquare() = realScreen("real_menu_loading_43", square = true, focus = { focusOn("Stop loading") }) { MenuPage(loading = true) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuLoadingOneToOne() = realScreen("real_menu_loading_11", square = true, focus = { focusOn("Stop loading") }) { MenuPage(loading = true) }
    @Test @Config(qualifiers = PHONE) fun menuLoadingPhone() = realScreen("real_menu_loading_phone", phone = true) { MenuPage(loading = true) }

    /** No name on a tile or a row of the menu is cut, in any shape. Back and Forward are as high as the kit's tile beside them. */
    private fun menuWords(compact: Boolean) {
        var at by mutableIntStateOf(0)
        val tabs = listOf<@Composable () -> Unit>({ MenuPage(loading = true) }, { MenuPage() }, { MenuWildfire() }, { MenuQuick() })
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons, LocalCompact provides compact, LocalController provides true) {
                ProvideFire { androidx.compose.runtime.key(at) { tabs[at]() } }
            }
        }
        val names = listOf(
            listOf("Stop loading", "Bookmark", "Back", "Forward"), listOf("Reload", "Bookmark", "Back", "Forward", "Find in page", "Reader view", "Translate page", "Desktop site", "Controller to the page", "Share", "Add to home screen"),
            listOf("Settings", "Bookmarks", "History", "Downloads", "New private tab", "Text size"), listOf("Wi-Fi", "Bluetooth", "Do not disturb", "Rotation lock", "Keep awake", "Android settings"),
        )
        val cut = mutableListOf<String>()
        for (i in tabs.indices) {
            rule.runOnIdle { at = i }
            rule.waitForIdle()
            for (n in names[i]) {
                val r = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                val inMenu = androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("quick menu"))
                rule.onAllNodes(hasText(n) and inMenu and androidx.compose.ui.test.hasAnyAncestor(hasClickAction()), useUnmergedTree = true).fetchSemanticsNodes().first().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(r)
                val t = r[0]
                val whole = !t.didOverflowHeight && (0 until t.lineCount).none { l -> t.isLineEllipsized(l) } && (0 until t.lineCount - 1).none { l -> n[t.getLineEnd(l) - 1] != ' ' }
                if (!whole) cut += "$n (${t.lineCount} lines)"
            }
            if (i == 1) {
                fun high(w: String) = rule.onAllNodes(hasText(w) and hasClickAction() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("quick menu"))).fetchSemanticsNodes().first().size.height
                org.junit.Assert.assertEquals(listOf(high("Bookmark"), high("Bookmark"), high("Bookmark")), listOf(high("Reload"), high("Back"), high("Forward")))
            }
        }
        org.junit.Assert.assertEquals("cut", emptyList<String>(), cut)
    }
    @Test @Config(qualifiers = G2) fun menuWordsSideways() = menuWords(false)
    @Test @Config(qualifiers = SQUARE) fun menuWordsOnFourToThree() = menuWords(true)
    @Test @Config(qualifiers = ONE_TO_ONE) fun menuWordsOnASquare() = menuWords(true)
    @Test @Config(qualifiers = PHONE) fun menuWordsUpright() = menuWords(true)

    /** The window of "Notification access", in each shape; [restricted]: Android 13 and newer. */
    @Composable
    private fun Access(restricted: Boolean = true) = Window { bar, hints -> AccessView(restricted, bar, Modifier, hints, {}) {} }
    @Test @Config(qualifiers = G2) fun realAccess() = realScreen("real_access") { Access() }
    @Test @Config(qualifiers = G2) fun realAccessOld() = realScreen("real_access_android12") { Access(false) }
    @Test @Config(qualifiers = SQUARE) fun realAccessSquare() = realScreen("real_access_43", square = true) { Access() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realAccessOneToOne() = realScreen("real_access_11", square = true) { Access() }
    @Test @Config(qualifiers = PHONE) fun realAccessPhone() = realScreen("real_access_phone", phone = true) { Access() }
    @Test @Config(qualifiers = SIDEWAYS) fun realAccessSideways() = realScreen("real_access_sideways") { Access() }

    /** The tour's card about the menu, in the shapes that have no picture of it yet. */
    @Test @Config(qualifiers = SQUARE) fun realTourMenuSquare() = realScreen("real_tour_menu_43", square = true, focus = { next(3) }) { Touring() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realTourMenuOneToOne() = realScreen("real_tour_menu_11", square = true, focus = { next(3) }) { Touring() }
    @Test @Config(qualifiers = SIDEWAYS) fun realTourMenuSideways() = realScreen("real_tour_menu_sideways", focus = { next(3) }) { Touring() }

    /** "Confirm button" once it is set, as a card and below Hearth's rows, and its window and question on the other shapes. */
    private val learnt: (Prefs) -> Unit = { it.confirmRight = true; it.letterIs("A") }
    @Test @Config(qualifiers = G2) fun realSetupLearnt() = realScreen("real_setup_confirm") { AppSetup(0, learnt) }
    @Test @Config(qualifiers = SQUARE) fun realSetupLearntSquare() = realScreen("real_setup_confirm_43", square = true) { AppSetup(0, learnt) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupLearntOneToOne() = realScreen("real_setup_confirm_11", square = true) { AppSetup(0, learnt) }
    @Test @Config(qualifiers = PHONE) fun realSetupLearntPhone() = realScreen("real_setup_confirm_phone", phone = true) { Used(true) { AppSetup(0, learnt) } }
    @Test @Config(qualifiers = G2) fun realSetupLearntHearth() = lookOfHearth { realScreen("real_setup_confirm_hearth") { AppSetup(0, learnt) } }

    /** The questions: one that deletes, one a website brings up, a message of a page that is long enough to scroll. */
    @Composable
    private fun Question() = Window { bar, hints -> ConfirmView("Clear history?", "Every visited page is removed from this list.", "Clear", "Cancel", bar, Modifier, hints, {}) {} }

    @Composable
    private fun Choices(chosen: Int = 4) = Window { bar, hints -> PickView("Text size", textSizes.mapIndexed { i, n -> Choice("$n%", i == chosen) }, bar, Modifier, hints, {}) {} }

    @Test @Config(qualifiers = G2) fun realDialog() = realScreen("real_dialog") { Question() }
    @Test @Config(qualifiers = G2) fun realDialogMain() = realScreen("real_dialog_main", focus = { focusOn("Clear") }) { Question() }
    @Test fun realDialogLight() = realScreen("real_dialog_light", ThemeMode.LIGHT) { Question() }
    @Test @Config(qualifiers = PHONE) fun realDialogPhone() = realScreen("real_dialog_phone", phone = true) { Question() }
    @Test @Config(qualifiers = G2) fun realDialogAllow() = realScreen("real_dialog_allow") {
        Window { bar, hints -> ConfirmView("maps.example.org wants to know your location", "", "Allow", "Don't allow", bar, Modifier, hints, {}) {} }
    }
    @Test @Config(qualifiers = G2) fun realDialogLong() = realScreen("real_dialog_long") {
        Window { bar, hints -> MessageView("example.org", "This page has a lot to say. ".repeat(60), bar, Modifier, hints) {} }
    }

    /** A list to choose from: it starts on the current choice, also when that is far down; one of a web page with groups and greyed lines. */
    @Test @Config(qualifiers = G2) fun realPick() = realScreen("real_pick") { Choices() }
    @Test @Config(qualifiers = G2) fun realPickFar() = realScreen("real_pick_far") { Choices(9) }
    @Test fun realPickLight() = realScreen("real_pick_light", ThemeMode.LIGHT) { Choices() }
    @Test @Config(qualifiers = PHONE) fun realPickPhone() = realScreen("real_pick_phone", phone = true) { Choices() }
    @Test fun realPickPage() = realScreen("real_pick_page") {
        Window { bar, hints ->
            PickView("example.org", listOf(
                Choice("Consoles", false, false, true), Choice("Super Nintendo", false), Choice("Mega Drive", false, enabled = false),
                Choice("Handhelds", false, false, true), Choice("Game Boy", true), Choice("Game Gear", false),
            ), bar, Modifier, hints, {}) {}
        }
    }

    /** A web page's list where several can be selected: groups, a greyed entry that is selected and one that is not. */
    private fun several(done: (List<PagePrompt.Option>?) -> Unit = {}, long: Boolean = true): PagePrompt.Several {
        fun o(label: String, on: Boolean = false, enabled: Boolean = true, heading: Boolean = false) = PagePrompt.Option(label, on, enabled, heading, null)
        return PagePrompt.Several("example.org", listOf(
            o("Consoles", heading = true), o("Super Nintendo"), o("Mega Drive", enabled = false), o("PlayStation", on = true, enabled = false), o("Dreamcast", on = true),
            o("Handhelds", heading = true), o("Game Boy", on = true), o("Game Gear"),
        ) + if (long) listOf(o("Lynx"), o("Neo Geo Pocket"), o("WonderSwan"), o("Computers", heading = true), o("Amiga"), o("Commodore 64"), o("MSX"), o("ZX Spectrum")) else emptyList(), done)
    }

    @Composable
    private fun Several(p: PagePrompt.Several, onDone: () -> Unit = {}, onClose: () -> Unit = {}) = Window { bar, hints ->
        SeveralView(p.title, p.options.mapIndexed { i, o -> Choice(o.label, p.isOn(i), o.enabled, o.heading) }, bar, Modifier, hints, onClose, onDone) { p.turn(it) }
    }

    /** The long list, held sideways and upright; the short one in Light; the buttons; a greyed entry with the focus, where A has no hint. */
    @Test @Config(qualifiers = G2) fun realSeveral() = realScreen("real_several") { Several(several()) }
    @Test @Config(qualifiers = PHONE) fun realSeveralPhone() = realScreen("real_several_phone", phone = true) { Several(several()) }
    @Test @Config(qualifiers = G2) fun realSeveralLight() = realScreen("real_several_light", ThemeMode.LIGHT, focus = { focusOn("Done") }) { Several(several(long = false)) }
    @Test @Config(qualifiers = G2) fun realSeveralGreyed() = realScreen("real_several_greyed", focus = { focusOn("Mega Drive") }) { Several(several()) }

    /** Whatever has the focus stands whole in the list, going down and going up, greyed or not. */
    @Test @Config(qualifiers = G2) fun focusStaysWholeInTheList() {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) { ProvideFire { Several(several()) } }
        }
        rule.waitForIdle()
        val down = listOf("Dreamcast", "Game Boy", "Game Gear", "Lynx", "Neo Geo Pocket", "WonderSwan", "Amiga", "Commodore 64", "MSX", "ZX Spectrum")
        val wrong = mutableListOf<String>()
        for (name in down + down.reversed() + listOf("PlayStation", "Mega Drive", "Super Nintendo")) {
            focusOn(name); rule.waitForIdle()
            val list = rule.onNode(androidx.compose.ui.test.hasScrollAction()).fetchSemanticsNode()
            val n = rule.onNode(hasText(name) and hasClickAction()).fetchSemanticsNode()
            val top = n.positionInRoot.y - list.boundsInRoot.top; val end = top + n.size.height
            if (top < 0 || end > list.boundsInRoot.height) wrong += "$name $top..$end"
        }
        org.junit.Assert.assertEquals(emptyList<String>(), wrong)
    }

    /** Going down leaves the same room under the focus as at the opening; and a list that opens at its top shows that more follow. */
    @Test @Config(qualifiers = G2) fun realSeveralDown() = realScreen("real_several_down", focus = { focusOn("Lynx") }) { Several(several()) }
    @Test @Config(qualifiers = G2) fun realPickFirst() = realScreen("real_pick_first") { Choices(0) }

    /** The lower edge of a list goes through the words of a row, never between two rows, unless the last one fits. */
    @Test fun listEdge() {
        val d = androidx.compose.ui.unit.Density(1f)
        val rows = List(6) { RowSpot(8 + it * 52, 56 + it * 52, false) }
        // the fourth row stands from 164 to 212, its words in the middle
        org.junit.Assert.assertEquals("between the words", 195, listCut(195, rows, d))
        org.junit.Assert.assertEquals("after them", 201, listCut(214, rows, d))
        org.junit.Assert.assertEquals("before the next one's", 201, listCut(230, rows, d))
        org.junit.Assert.assertEquals("the last one fits", 316, listCut(316, rows, d))
        val named = listOf(RowSpot(8, 37, true), RowSpot(41, 89, false), RowSpot(93, 122, true), RowSpot(126, 174, false))
        org.junit.Assert.assertEquals("a heading is enough", 130, listCut(130, named, d))
        org.junit.Assert.assertEquals("but not its empty top", 78, listCut(100, named, d))
    }

    /** Where a list comes to rest: its lower edge goes to the nearer words, and the row with the focus stays clear of the soft edge. */
    @Test fun restingEdge() {
        val d = androidx.compose.ui.unit.Density(1f)
        // rows of 48 with 4 between them, seen from [top] on; words from 25 to 37 of each
        fun rows(top: Int) = List(10) { RowSpot(8 + it * 52 - top, 56 + it * 52 - top, false) }
        fun shift(top: Int, focus: Int?) = rows(top).let { edgeShift(it, 200, focus?.let(it::get), top, 528 - 200 - top, d) }
        for (top in 0..328) for (focus in listOf(null, 1, 2, 3, 4, 5, 6, 7, 8)) {
            val seen = rows(top)
            val f = focus?.let(seen::get)
            // only where the D-pad leaves the list: the focus 26 clear of both edges, or at an end
            if (f != null && !((f.top >= 26 || top == 0) && (f.end <= 174 || top == 328))) continue
            val by = shift(top, focus)
            val at = top + by
            val now = rows(at)
            org.junit.Assert.assertTrue("$top $focus: at $at the edge is between two rows", at == 328 || at == 0 || now.any { 200 in it.top + 25..it.top + 37 })
            if (focus != null) org.junit.Assert.assertTrue("$top $focus: at $at the focus is in the soft edge", (now[focus].top >= 26 || at == 0) && (now[focus].end <= 174 || at == 328))
            org.junit.Assert.assertEquals("$top $focus: it moves only once", 0, if (at == 0) 0 else shift(at, focus))
        }
    }

    /** The same on the screen: up and down through a long list with the D-pad. */
    @Test @Config(qualifiers = G2) fun dpadLeavesTheEdgeInWords() {
        var focus: androidx.compose.ui.focus.FocusManager? = null
        val names = List(20) { "Entry ${it + 1}" }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                focus = androidx.compose.ui.platform.LocalFocusManager.current
                ProvideFire { PickView("Long", names.mapIndexed { i, n -> Choice(n, i == 0) }, FireSpec.BAR, Modifier, {}, {}) {} }
            }
        }
        rule.waitForIdle()
        val list = rule.onNode(androidx.compose.ui.test.hasScrollAction())
        fun check(where: String) {
            rule.waitForIdle()
            val box = list.fetchSemanticsNode().let { it.positionInRoot.y..(it.positionInRoot.y + it.size.height) }
            val px = rule.density.density
            val rows = names.map { rule.onNode(hasText(it) and hasClickAction()).fetchSemanticsNode() }
            val on = rows.single { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused) == true }
            val i = rows.indexOf(on)
            val low = box.endInclusive - (on.positionInRoot.y + on.size.height)
            val high = on.positionInRoot.y - box.start
            org.junit.Assert.assertTrue("$where, ${names[i]}: $high above", i == 0 || high >= 25.5f * px)
            org.junit.Assert.assertTrue("$where, ${names[i]}: $low below", i == names.lastIndex || low >= 25.5f * px)
            if (rows.last().let { it.positionInRoot.y + it.size.height } <= box.endInclusive) return
            org.junit.Assert.assertTrue("$where, ${names[i]}: the edge is between two rows", rows.any { r -> (box.endInclusive - r.positionInRoot.y) / px in 24f..38f })
        }
        check("open")
        repeat(19) { rule.runOnIdle { focus!!.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }; check("down") }
        repeat(19) { rule.runOnIdle { focus!!.moveFocus(androidx.compose.ui.focus.FocusDirection.Up) }; check("up") }
    }

    /** Every window, with its buttons. */
    private fun windows(): List<Triple<String, List<String>, @Composable () -> Unit>> = listOf(
        Triple("question", listOf("Cancel", "Clear")) { Question() },
        Triple("long question", listOf("Cancel", "OK")) { Window { bar, hints -> ConfirmView("example.org", "Do you want to leave this page? ".repeat(60), "OK", "Cancel", bar, Modifier, hints, {}) {} } },
        Triple("long name", listOf("Cancel", "Remove")) { Window { bar, hints -> ConfirmView("Remove ${"a_very_long_name_of_a_file_".repeat(6)}.zip?", "What is loaded so far is deleted.", "Remove", "Cancel", bar, Modifier, hints, {}) {} } },
        Triple("message", listOf("OK")) { Window { bar, hints -> MessageView("example.org", "The form has errors. ".repeat(80), bar, Modifier, hints) {} } },
        Triple("several", listOf("Cancel", "Done")) { Several(several()) },
        Triple("typing", listOf("Cancel", "Create")) { Window { bar, hints -> TypeView("New folder", "", "Games", "Create", bar, Modifier, hints, {}) {} } },
        Triple("typing over the keyboard", listOf("Cancel", "OK")) { Typing("What should this list be called? ".repeat(20)) },
        Triple("slider", listOf("Cancel", "Done")) { Window { bar, hints -> SliderView("Sound volume", 60, bar, Modifier, hints, {}, {}) {} } },
        Triple("new version", listOf("Later", "Update")) { Window { bar, hints -> UpdateView(FireUpdate("Wildfire", "0.3.0", "Firelight", available = "0.3.1"), fireUpdateNotes("- A long line about something new in this version\n".repeat(20)), bar, Modifier, hints, {}) {} } },
        Triple("what changed", listOf("Close")) { Changes() },
        Triple("about", listOf("Close")) { About() },
        Triple("no backup", listOf("Not now", "Update anyway")) { NoBackup() },
        Triple("learn the button", listOf("Cancel")) { Window { bar, hints -> LearnConfirmView(bar, Modifier, hints) {} } },
        Triple("menu of a link", emptyList()) { Window { bar, hints -> LinkMenu(bar, hints) } },
        Triple("choice", emptyList()) { Choices() },
        Triple("notification access", emptyList()) { Access() },
        Triple("asks for the camera", listOf("Not now", "Continue")) { AskCamera() },
        Triple("restore", listOf("Cancel", "Restore")) { Restoring() },
        Triple("bookmarks", listOf("New folder", "Import", "Export")) { BookmarkWindow() },
        Triple("history", listOf("Clear all")) { HistoryWindow(List(30) { Visit("https://example.org/$it", "Page $it", 1) }) },
        Triple("passwords", listOf("Remove all")) { Window { bar, hints -> PasswordsView(List(12) { Triple("$it", "example$it.org", "rob") }, bar, Modifier, {}, {}, {}, hints) {} } },
        Triple("downloads", listOf("Clear finished", "Continue")) { DownloadWindow() },
        Triple("crash", listOf("Continue", "Copy details", "Report on GitHub")) { CrashView(LocalController.current, Modifier, {}, {}) {} },
    )

    private fun everyWindow(phone: Boolean = false, square: Boolean = false) {
        val all = windows()
        var at by mutableStateOf(0)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons,
                LocalCompact provides (phone || square), LocalController provides !phone, LocalTouched provides phone, LocalStrip provides if (phone || square) 24.dp else 0.dp,
            ) { ProvideFire { androidx.compose.runtime.key(at) { all[at].third() } } }
        }
        val px = rule.density.density
        all.forEachIndexed { i, (name, labels, _) ->
            rule.runOnIdle { at = i }
            rule.waitForIdle()
            val screen = rule.onRoot().fetchSemanticsNode().size
            for (label in labels) for (n in rule.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().also { org.junit.Assert.assertTrue("$name: no $label", it.isNotEmpty() || label == "Continue" && name == "downloads") }) {
                org.junit.Assert.assertEquals("$name: $label is squashed", 44f, n.size.height / px, 0.6f)
                // a row of a list may stand below its lower edge; the window's own buttons are always in view
                if (label == "Continue" && name == "downloads" || name == "bookmarks") continue
                org.junit.Assert.assertEquals("$name: $label is cut off", n.size.height.toFloat(), n.boundsInRoot.height, 1f)
                org.junit.Assert.assertTrue("$name: $label is not on the screen", n.positionInRoot.y >= 0 && n.positionInRoot.y + n.size.height <= screen.height)
            }
        }
    }
    /** Every window opens on the smallest screens, and every button in it has its full height: a handheld's, a 4:3 one's and an upright phone's. */
    @Test @Config(qualifiers = G2) fun windowsOnAHandheld() = everyWindow()
    @Test @Config(qualifiers = SQUARE) fun windowsOnASquare() = everyWindow(square = true)
    @Test @Config(qualifiers = PHONE) fun windowsOnAPhone() = everyWindow(phone = true)

    /** The texts of "About this setting" all fit, on every page, on the smallest screen that shows the panel (it starts at 800 wide; 400 is lower than any device), and also what Hearth and the updates put there. */
    @Test @Config(qualifiers = "w800dp-h400dp-land-xhdpi") fun aboutTextsFit() {
        val cut = linkedSetOf<String>()
        FireAboutFit.cut = { title, text -> cut += "$title: $text" }
        try { aboutTexts() } finally { FireAboutFit.cut = null }
        org.junit.Assert.assertTrue("do not fit:\n" + cut.joinToString("\n"), cut.isEmpty())
    }

    private fun aboutTexts() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); overlay = Overlay.SETTINGS; settingsDetail = true }
        var only by mutableStateOf<Pair<String, String>?>(null)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire {
                    val text = only
                    // as high as in Settings: the screen without its header, tabs and bar
                    if (text == null) SettingsScreen(a, "0.3.0", {}) { FireStatus("16:48", 82, LocalFire.current) }
                    else Box(Modifier.padding(start = 558.dp).height(213.dp)) { FireAboutPanel(text.first, text.second, LocalFire.current, Modifier.width(244.dp)) }
                }
            }
        }
        val seen = HashSet<String>()
        fun look(where: String) {
            rule.waitForIdle()
            // on a theme's row its preview stands there
            if (rule.onAllNodes(hasText("PREVIEW", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) return
            val head = rule.onNode(hasText("ABOUT THIS SETTING"), useUnmergedTree = true).fetchSemanticsNode().positionInRoot
            val texts = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .fetchSemanticsNodes().filter { it.positionInRoot.x == head.x && it.positionInRoot.y > head.y }
            for (n in texts) {
                val r = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
                n.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(r)
                val said = r[0].layoutInput.text.text
                seen += said
                // (hasVisualOverflow says yes to every text shorter than its line here)
                val wide = (0 until r[0].lineCount).maxOf { r[0].getLineRight(it) }
                // too high says the kit (FireAboutFit); too wide would be a word longer than the panel
                org.junit.Assert.assertFalse("$where: does not fit: $said", r[0].isLineEllipsized(r[0].lineCount - 1) || wide > r[0].size.width + 1)
            }
        }
        fun pages(state: String) = SettingsPages.cards.indices.forEach { page ->
            rule.runOnIdle { a.settingsPage = page; a.settingsVersion++ }
            rule.waitForIdle()
            val rows = androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(SemanticsActions.RequestFocus)
            repeat(rule.onAllNodes(rows).fetchSemanticsNodes().size) { i ->
                rule.onAllNodes(rows)[i].performSemanticsAction(SemanticsActions.RequestFocus)
                look("$state, page $page")
            }
        }
        pages("new")
        lookOfHearth { rule.runOnIdle { a.prefs.matchHearth = true; a.prefs.hearthLayout = true; a.prefs.hearthLetter = "A"; a.prefs.hearthVolume = 40; a.prefs.hearthSeeThrough = 1; a.updateLook() }; pages("Hearth") }
        withCard("1234-5678") { withUpdate(52) { pages("card and update") } }
        for (answer in FireUpdateAnswer.entries) withAnswer(answer) { pages("$answer") }
        for (text in listOf(
            "uBlock Origin, the built-in ad blocker, could not start. Close Wildfire and open it again to try once more.",
            "uBlock Origin blocks ads and trackers on every site. Looks for a newer version once a day.",
        )) { rule.runOnIdle { only = "Ad blocker" to text }; look("ad blocker") }
        // before a row has the focus: the page's own title and line
        for (card in SettingsPages.cards) { rule.runOnIdle { only = card.title to card.sub }; look("page") }
        org.junit.Assert.assertTrue("only ${seen.size} texts", seen.size > 60)
    }

    private fun row(text: String) = rule.onNode(hasText(text) and hasClickAction())

    /** Presses select and take back, the window stays, headings and greyed entries don't change, and "Done" says what is selected. */
    @Test @Config(qualifiers = G2) fun selectsSeveral() {
        val p = several(long = false)
        var closed = 0
        var done = 0
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { Several(p, { done++ }) { closed++ } }
            }
        }
        rule.waitForIdle()
        row("Dreamcast").assertIsFocused()
        rule.onNode(hasText("3 selected")).assertExists()
        // the list is longer than the window: a finger moves it until the middle of the entry is in view. (performScrollTo wants all of it
        // in view and tries for ever, as the list then rests with its lower edge in a row's words.)
        fun press(text: String) {
            repeat(40) {
                val list = rule.onNode(androidx.compose.ui.test.hasScrollAction()).fetchSemanticsNode().boundsInRoot
                val n = row(text).fetchSemanticsNode()
                val middle = n.positionInRoot.y + n.size.height / 2f
                val by = if (middle < list.top + 4f) -60f else if (middle > list.bottom - 4f) 60f else { row(text).performClick(); return }
                rule.onNode(androidx.compose.ui.test.hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, by * rule.density.density) }
                rule.waitForIdle()
            }
            org.junit.Assert.fail("$text does not come into view")
        }
        press("Dreamcast")
        press("Super Nintendo")
        press("Game Gear")
        press("Mega Drive")
        press("PlayStation")
        rule.onNode(hasText("CONSOLES") and hasClickAction()).assertDoesNotExist()
        rule.onNode(hasText("4 selected")).assertExists()
        org.junit.Assert.assertEquals(listOf("Super Nintendo", "PlayStation", "Game Boy", "Game Gear"), p.selected().map { it.label })
        org.junit.Assert.assertEquals("a press on an entry leaves the window open", 0, closed + done)
        row("Done").performClick()
        row("Cancel").performClick()
        org.junit.Assert.assertEquals(1, done)
        org.junit.Assert.assertEquals(1, closed)
    }

    /** With every entry greyed there is still something to press. */
    @Test @Config(qualifiers = G2) fun severalAllGreyed() {
        val p = PagePrompt.Several("example.org", listOf(PagePrompt.Option("Mega Drive", true, false, false, null)), {})
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { Several(p) }
            }
        }
        rule.waitForIdle()
        row("Cancel").assertIsFocused()
    }

    /** What the page hears: Start sends the selection, nothing selected clears the list, and B leaves all as it was. */
    @Test fun answersSeveral() = started(MainActivity::class.java) { a ->
        fun press(code: Int) { a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code)); a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code)) }
        a.setup = false; a.splash = false
        var said: List<PagePrompt.Option>? = null
        var answers = 0
        fun ask(change: (PagePrompt.Several) -> Unit) {
            val p = PagePrompt.Several("", listOf(PagePrompt.Option("One", true, true, false, null), PagePrompt.Option("Two", false, true, false, null)), { said = it; answers++ })
            a.dialog = Dlg.Prompt(a.browser.tab!!, p)
            change(p)
        }
        ask { it.turn(1) }; press(android.view.KeyEvent.KEYCODE_BUTTON_START)
        org.junit.Assert.assertEquals(listOf("One", "Two"), said?.map { it.label })
        org.junit.Assert.assertNull(a.dialog)
        ask { it.turn(0) }; press(android.view.KeyEvent.KEYCODE_BUTTON_START)
        org.junit.Assert.assertEquals(emptyList<PagePrompt.Option>(), said)
        ask { it.turn(1) }; a.closeDialog()
        org.junit.Assert.assertNull("cancelled", said)
        org.junit.Assert.assertEquals(3, answers)
    }

    @Test @Config(qualifiers = G2) fun pickStartsOnTheChoice() {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { Choices(9) }
            }
        }
        rule.waitForIdle()
        rule.onNode(hasText("${textSizes[9]}%") and hasClickAction()).assertIsFocused().assertIsDisplayed()
    }

    /** Something to type above Ember on the G2, which leaves about 240: a folder's name, and what a page asks with a long question. */
    @Composable
    private fun Typing(question: String) = Box(Modifier.fillMaxWidth().height(240.dp)) {
        TypeView(if (question.isEmpty()) "New folder" else "example.org", question, "Games", if (question.isEmpty()) "Create" else "OK", 0.dp, Modifier, {}, {}) {}
    }
    /** What a page asks can be read while the keyboard is open. */
    @Test @Config(qualifiers = G2) fun questionShowsAboveTheKeyboard() {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) { ProvideFire { Typing("Your name?") } }
        }
        rule.waitForIdle()
        val n = rule.onNode(hasText("Your name?")).fetchSemanticsNode()
        org.junit.Assert.assertTrue("${n.boundsInRoot.height}", n.boundsInRoot.height / rule.density.density >= 17f)
    }

    @Test @Config(qualifiers = G2) fun realType() = realScreen("real_type") { Typing("") }
    @Test @Config(qualifiers = G2) fun realTypePage() = realScreen("real_type_page") { Typing("What should this list be called? ".repeat(12)) }

    /**
     * Settings, drawn by Wildfire's own screen with the settings of a new install. The activity is never started: it only holds them.
     * [page]: one of [SettingsPages], or null for the cards.
     */
    @Composable
    private fun AppSettings(page: Int?, last: Int = 0, set: (Prefs) -> Unit = {}) {
        val a = remember {
            org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
                prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()).also { it.accent = ORANGE }.also(set)
                look = resolveLook(prefs)
                settingsPage = page ?: last
                settingsDetail = page != null
                overlay = Overlay.SETTINGS
            }
        }
        androidx.compose.runtime.LaunchedEffect(windowOpen) { if (windowOpen) a.dialog = Dlg.Downloads }
        SettingsScreen(a, "0.3.0", { FireCameraStrip("16:48", 82, LocalFire.current, camera = null, height = 32.dp) }) { FireStatus("16:48", 82, LocalFire.current) }
    }
    @Test @Config(qualifiers = G2) fun realSettings() = realScreen("real_settings", focus = { focusOn("Privacy") }) { AppSettings(null) }
    @Test fun realSettingsLight() = realScreen("real_settings_light", ThemeMode.LIGHT, focus = { focusOn("System") }) { AppSettings(null, SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = PHONE) fun realSettingsPhone() = realScreen("real_settings_phone", phone = true) { AppSettings(null) }
    @Test @Config(qualifiers = G2) fun realSetPrivacy() = realScreen("real_set_privacy") { AppSettings(SettingsPages.PRIVACY) }
    @Test @Config(qualifiers = G2) fun realSetPrivacyRow() = realScreen("real_set_privacy_row", focus = { focusOn("Tracking protection") }) { AppSettings(SettingsPages.PRIVACY) }
    @Test @Config(qualifiers = PHONE) fun realSetPrivacyPhone() = realScreen("real_set_privacy_phone", phone = true) { AppSettings(SettingsPages.PRIVACY) }
    @Test @Config(qualifiers = G2) fun realSetSites() = realScreen("real_set_sites") { AppSettings(SettingsPages.SITES) }
    @Test @Config(qualifiers = G2) fun realSetFolder() = withCard("1234-5678") {
        realScreen("real_set_folder", focus = { focusOn("Download folder") }) { AppSettings(SettingsPages.SITES) }
    }
    @Test @Config(qualifiers = G2) fun realSetFolderNoCard() = withCard(null) {
        realScreen("real_set_folder_no_card", focus = { focusOn("Download folder") }) { AppSettings(SettingsPages.SITES) { it.downloadsOnCard = true } }
    }
    private fun withCard(card: String?, test: () -> Unit) {
        val real = Downloads.sdCard
        Downloads.sdCard = { card }
        try { test() } finally { Downloads.sdCard = real }
    }
    @Test @Config(qualifiers = G2) fun realSetSitesSaved() = realScreen("real_set_sites_saved", focus = { focusOn("example.org") }) {
        AppSettings(SettingsPages.SITES) { it.setDesktop("en.wikipedia.org", true); it.setPad("example.org", true) }
    }
    @Test @Config(qualifiers = G2) fun realSetHearth() = realScreen("real_set_hearth") { AppSettings(SettingsPages.HEARTH) }
    @Test @Config(qualifiers = G2) fun realSetLook() = realScreen("real_set_look", focus = { focusOn("The default") }) { AppSettings(SettingsPages.LOOK) }
    @Test fun realSetLookLight() = realScreen("real_set_look_light", ThemeMode.LIGHT) { AppSettings(SettingsPages.LOOK) { it.themeIndex = 0 } }
    @Test @Config(qualifiers = PHONE) fun realSetLookPhone() = realScreen("real_set_look_phone", phone = true) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realSetVolume() = realScreen("real_set_volume", focus = { focusOn("Sound volume") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realSetVolumeHearth() = realScreen("real_set_volume_hearth", focus = { focusOn("Sound volume") }) { AppSettings(SettingsPages.LOOK) { it.hearthVolume = 40; it.matchHearth = true } }
    private fun lookOfHearth(test: () -> Unit) {
        val real = HearthTheme.status
        HearthTheme.status = HearthTheme.Status.FOUND
        HearthTheme.installed = true
        try { test() } finally { HearthTheme.status = real; HearthTheme.installed = false }
    }
    /** The heading over the accent colours names the one with the focus, else the chosen one, and says when Hearth sets it. */
    @Test fun accentHeadings() {
        val blue = accentNames.indexOf("Blue")
        org.junit.Assert.assertEquals("Accent colour  \u00B7  Orange", accentHeading(-1, ORANGE, false))
        org.junit.Assert.assertEquals("Accent colour  \u00B7  Blue", accentHeading(blue, ORANGE, false))
        org.junit.Assert.assertEquals("Accent colour  \u00B7  Flare, with grey surfaces", accentHeading(-1, FLARE, false))
        org.junit.Assert.assertEquals("Accent colour  \u00B7  Set in Hearth", accentHeading(blue, ORANGE, true))
    }
    /** Hearth sets the look: the rows and the heading of the accent colours have the lock. */
    @Test @Config(qualifiers = G2) fun realSetLookHearth() = lookOfHearth { realScreen("real_set_look_hearth", focus = { focusOn("AMOLED") }) { AppSettings(SettingsPages.LOOK) { it.matchHearth = true; it.hearthLook = HearthLook(palette(ThemeMode.DARK, ORANGE), "dark", "Orange").save() } } }
    @Test @Config(qualifiers = PHONE) fun realSetLookHearthPhone() = lookOfHearth { realScreen("real_set_look_hearth_phone", phone = true) { AppSettings(SettingsPages.LOOK) { it.matchHearth = true; it.hearthLook = HearthLook(palette(ThemeMode.DARK, ORANGE), "dark", "Orange").save() } } }
    @Test @Config(qualifiers = G2) fun realSetControls() = realScreen("real_set_controls") { AppSettings(SettingsPages.CONTROLS) }
    /** The button Android calls B confirms and says A: the rows show the A. While Hearth sets them, all three are locked. */
    @Test @Config(qualifiers = G2) fun realSetLetter() = realScreen("real_set_letter", focus = { focusOn("Letter on the button") }) { AppSettings(SettingsPages.CONTROLS) { it.confirmRight = true; it.letterIs("A") } }
    @Test @Config(qualifiers = G2) fun realSetControlsHearth() = lookOfHearth {
        realScreen("real_set_controls_hearth", focus = { focusOn("Learn the confirm button") }) { AppSettings(SettingsPages.CONTROLS) { it.hearthLayout = true; it.hearthConfirm = "right"; it.hearthLetter = "A" } }
    }
    /** Hearth sets the button but sends no letter: only that row can be changed. */
    @Test @Config(qualifiers = G2) fun realSetLetterHearth() = lookOfHearth {
        realScreen("real_set_letter_hearth", focus = { focusOn("Letter on the button") }) { AppSettings(SettingsPages.CONTROLS) { it.hearthLayout = true; it.hearthConfirm = "bottom" } }
    }
    @Test @Config(qualifiers = G2) fun realSetEmber() = realScreen("real_set_ember", focus = { focusOn("Get Ember") }) { AppSettings(SettingsPages.CONTROLS) }
    @Test @Config(qualifiers = G2) fun realSetNotifications() = realScreen("real_set_notifications", focus = { focusOn("Notification access") }) { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = G2) fun realLearn() = realScreen("real_learn") { Window { bar, hints -> LearnConfirmView(bar, Modifier, hints) {} } }
    @Test @Config(qualifiers = G2) fun realLetter() = realScreen("real_letter") {
        Window { bar, hints -> PickView("Which letter is on that button?", letterNames.map { Choice(it, it == "A") }, bar, Modifier, hints, {}) {} }
    }

    /** The printed letter, for every answer: which button confirms, and whether the print is what Android reports. */
    @Test fun printedLetters() {
        fun shows(right: Boolean, swapped: Boolean, letters: String) = Look(palette(ThemeMode.DARK, 0), right, swapped).let {
            org.junit.Assert.assertEquals("$right $swapped", letters, it.confirmLetter + it.backLetter + it.xLetter + it.yLetter)
        }
        shows(false, false, "ABXY"); shows(true, false, "BAYX"); shows(false, true, "BAYX"); shows(true, true, "ABXY")
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val p = Prefs(app)
        org.junit.Assert.assertEquals("nobody asked", "A confirms", resolveLook(p).letters.value)
        // the button Android calls B confirms, and says A
        p.confirmRight = true; p.letterIs("A")
        org.junit.Assert.assertEquals("A confirms", resolveLook(p).letters.value)
        // "B confirms": the other button, which Android calls A
        p.confirmWith("B")
        org.junit.Assert.assertFalse(p.confirmRight)
        org.junit.Assert.assertEquals("B confirms", resolveLook(p).letters.value)
        // Hearth's letter counts with its layout; an older Hearth has none, then the own one counts
        p.hearthLayout = true; p.hearthConfirm = "right"; p.hearthLetter = "B"
        org.junit.Assert.assertEquals("B confirms", resolveLook(p).letters.value)
        p.hearthLetter = ""
        org.junit.Assert.assertEquals("A confirms", resolveLook(p).letters.value)
        // set here, Hearth's layout is off and what it said is kept
        p.hearthLetter = "B"; p.ownButtons()
        org.junit.Assert.assertTrue(p.confirmRight && !p.hearthLayout)
        org.junit.Assert.assertEquals("B confirms", resolveLook(p).letters.value)
    }

    /** Hearth sets the button and has no letter for it: the answer given here counts, and Hearth's layout stays on. */
    @Test fun letterKeepsHearthsLayout() {
        val p = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
        p.hearthLayout = true; p.hearthConfirm = "right"
        p.letterIs("A")
        org.junit.Assert.assertTrue(p.hearthLayout)
        org.junit.Assert.assertFalse("Wildfire's own button stays as it was", p.confirmRight)
        org.junit.Assert.assertEquals("A confirms", resolveLook(p).letters.value)
        p.letterIs("B")
        org.junit.Assert.assertEquals("B confirms", resolveLook(p).letters.value)
        // the letter Hearth sends later counts again
        p.hearthLetter = "A"
        org.junit.Assert.assertEquals("A confirms", resolveLook(p).letters.value)
        org.junit.Assert.assertTrue(p.hearthLayout)
    }

    /**
     * Every setting is in the backup or on its skip list, and comes back from it. Each one Wildfire has is set here through its own
     * property, so a new one of a kind the backup does not know (a Long, a set) fails, instead of being lost without a word.
     */
    @Test fun backupHoldsEverySetting() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val store = app.getSharedPreferences("wildfire", android.content.Context.MODE_PRIVATE)
        val p = Prefs(app)
        var set = 0
        for (m in Prefs::class.java.methods.filter { it.name.startsWith("set") && it.parameterCount == 1 }) {
            val v: Any = when (val t = m.parameterTypes[0]) {
                java.lang.Boolean.TYPE -> !(Prefs::class.java.methods.first { it.name == "get" + m.name.drop(3) }.invoke(p) as Boolean)
                java.lang.Integer.TYPE -> 1
                java.lang.Long.TYPE -> 1L
                java.lang.Float.TYPE -> 1f
                String::class.java -> "x"
                Set::class.java -> setOf("x")
                List::class.java -> listOf(Bookmark("x", "https://example.org/", "Folder"))
                ThemeMode::class.java -> continue // another way to set "theme"
                else -> throw AssertionError("${m.name} takes a $t: say here how to set it, and check that the backup holds it")
            }
            m.invoke(p, v); set++
        }
        val all = store.all.toMap()
        // what belongs to this device has a file of its own, which no backup reads
        val device = app.getSharedPreferences("wildfire-device", android.content.Context.MODE_PRIVATE).all.keys
        org.junit.Assert.assertEquals(setOf("hearthSeeThrough", "shareLast"), device)
        org.junit.Assert.assertEquals("a setting with no key of its own", set, all.size + device.size)
        val text = Backup.json(app, p)
        val saved = org.json.JSONObject(text).getJSONObject("settings").keys().asSequence().toSet()
        org.junit.Assert.assertEquals("neither in the backup nor on the skip list", emptySet<String>(), all.keys - saved - Backup.skip)
        org.junit.Assert.assertEquals("on the skip list, but no setting", emptySet<String>(), Backup.skip - all.keys)
        // and back, into a Wildfire that is new
        store.edit().clear().commit()
        Backup.restore(app, Prefs(app), text)
        for (k in saved) org.junit.Assert.assertEquals(k, all[k], store.all[k])
        org.junit.Assert.assertTrue(Prefs(app).bookmarks.any { it.folder == "Folder" })
    }

    /** What Hearth's provider says, with and without the column of the letter. */
    @Test fun hearthsAnswer() {
        val names = listOf("format", "bg", "surface", "surface2", "text", "sub", "accent", "onAccent", "btn", "line", "isDark", "mode", "accentName", "confirm")
        fun ask(more: Map<String, String>): HearthTheme.Answer {
            val c = android.database.MatrixCursor((names + more.keys).toTypedArray())
            c.addRow(listOf("1") + List(9) { "#FF102030" } + listOf("1", "dark", "Amber", "right") + more.values)
            c.moveToFirst()
            return HearthTheme.read(c)!!
        }
        org.junit.Assert.assertEquals("A", ask(mapOf("confirmLetter" to "A")).letter)
        org.junit.Assert.assertEquals("", ask(mapOf("confirmLetter" to "")).letter)
        org.junit.Assert.assertEquals("", ask(emptyMap()).letter)
        org.junit.Assert.assertEquals("right", ask(emptyMap()).confirm)
        org.junit.Assert.assertEquals("an older Hearth", -1, ask(emptyMap()).seeThrough)
        for ((said, want) in listOf("0" to 0, "1" to 1, "" to -1, "2" to -1, "on" to -1)) org.junit.Assert.assertEquals(said, want, ask(mapOf("seeThrough" to said)).seeThrough)
    }

    /** "Confirm button": the press, then the question about its letter, then the message. */
    @Test fun learnsTheButton() = started(MainActivity::class.java) { a ->
        a.dialog = Dlg.LearnConfirm
        val b = android.view.KeyEvent.KEYCODE_BUTTON_B
        a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, b))
        a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, b))
        val ask = a.dialog as Dlg.Pick
        org.junit.Assert.assertEquals("Which letter is on that button?", ask.title)
        org.junit.Assert.assertEquals("B, until somebody says otherwise", 1, ask.selected)
        a.dialog = null
        ask.onPick(0)
        org.junit.Assert.assertTrue(a.look.confirmRight)
        org.junit.Assert.assertEquals("ABXY", a.look.confirmLetter + a.look.backLetter + a.look.xLetter + a.look.yLetter)
        org.junit.Assert.assertEquals("Confirm button set", a.message?.text)
    }

    /** The sentences that count or say when. */
    @Test fun smallWords() {
        org.junit.Assert.assertNull(finishedText(0))
        org.junit.Assert.assertEquals("Download finished", finishedText(1))
        org.junit.Assert.assertEquals("3 downloads finished", finishedText(3))
        org.junit.Assert.assertEquals("On battery", batteryLine(false, -1))
        org.junit.Assert.assertEquals("Charging", batteryLine(true, -1))
        org.junit.Assert.assertEquals("Charging, full in 40 min", batteryLine(true, 40 * 60_000L))
        org.junit.Assert.assertEquals("now", ago(1_000L, 30_000L))
        org.junit.Assert.assertNotEquals("now", ago(1_000L, 300_000L))
    }
    /** An update that is there, and while it is downloaded. */
    @Test @Config(qualifiers = G2) fun realSetUpdate() = withUpdate(-1) {
        realScreen("real_set_update", focus = { focusOn("Version 0.3.1 is available") }) { AppSettings(SettingsPages.SYSTEM) }
    }
    @Test @Config(qualifiers = G2) fun realSetUpdateRunning() = withUpdate(52) {
        realScreen("real_set_update_running", focus = { focusOn("Version 0.3.1 is available") }) { AppSettings(SettingsPages.SYSTEM) }
    }
    private fun withUpdate(percent: Int, test: () -> Unit) {
        Updater.available = "0.3.1"
        Updater.progress = percent
        Updater.sizeKnown = percent >= 0
        try { test() } finally { Updater.available = null; Updater.progress = -1; Updater.sizeKnown = false }
    }
    /** What the row says when nothing is new, and without a connection. */
    @Test @Config(qualifiers = G2) fun realSetUpdateNone() = withAnswer(FireUpdateAnswer.UpToDate) { realScreen("real_set_update_none") { AppSettings(SettingsPages.SYSTEM) } }
    @Test @Config(qualifiers = PHONE) fun realSetUpdateOffline() = withAnswer(FireUpdateAnswer.Unreachable) { realScreen("real_set_update_offline_phone", phone = true) { AppSettings(SettingsPages.SYSTEM) } }
    private fun withAnswer(answer: FireUpdateAnswer, test: () -> Unit) { Updater.answer = answer; try { test() } finally { Updater.answer = null } }
    /** The badge on the System card. */
    @Test @Config(qualifiers = G2) fun realSettingsBadge() = withUpdate(-1) { realScreen("real_settings_badge", focus = { focusOn("Privacy") }) { AppSettings(null) } }

    /** The dialog of a new version. */
    @Composable
    private fun NewVersion() = Window { bar, hints ->
        UpdateView(
            FireUpdate("Wildfire", "0.3.0", "Firelight", available = "0.3.1"),
            fireUpdateNotes("What is new.\n\n- Updates in one row, with what changed\n- The button hints stay after a touch\n- A new app icon: the treeline on violet\n- And more"),
            bar, Modifier, hints, {}) {}
    }
    @Test @Config(qualifiers = G2) fun realUpdate() = realScreen("real_update") { NewVersion() }
    @Test fun realUpdateLight() = realScreen("real_update_light", ThemeMode.LIGHT) { NewVersion() }
    @Test @Config(qualifiers = PHONE) fun realUpdatePhone() = realScreen("real_update_phone", phone = true) { NewVersion() }

    /** "What changed": the points of the installed version, more than the three of an update. */
    @Composable
    private fun Changes() = Window { bar, hints ->
        ChangesView("0.3.0", fireUpdateNotes("What is new.\n\n- Updates in one row, with what changed\n- The button hints stay after a touch\n- A new app icon: the treeline on violet\n" +
            "- Bookmarks, History and Downloads are windows over the page. A running download has Stop, which really ends it.\n- Typing an address happens in the address bar itself.\n" +
            "- The quick menu slides in and can be pulled shut with a finger.\n- Homepage: choose what a new tab opens. Private tabs always open Wildfire's start page.\n- Download folder: save to the internal storage or to the SD card.", 20), bar, Modifier, hints, {}) {}
    }
    @Test @Config(qualifiers = G2) fun realChanges() = realScreen("real_changes") { Changes() }
    @Test @Config(qualifiers = PHONE) fun realChangesPhone() = realScreen("real_changes_phone", phone = true) { Changes() }

    /** The changelog has the version that is built, and its list starts with the three short points the update dialog shows. */
    @Test fun changelogOfThisVersion() {
        val all = java.io.File("../CHANGELOG.md").readText()
        val version = Regex("versionName = System.getenv\\(\"VERSION_NAME\"\\) \\?: \"([^\"]+)\"").find(java.io.File("build.gradle.kts").readText())!!.groupValues[1]
        val text = changesOf(all, version)
        val lines = fireUpdateNotes(text, 20).lines
        org.junit.Assert.assertTrue("only $lines", lines.size >= 3)
        for (l in lines.take(3)) org.junit.Assert.assertTrue("too long: $l", l.length <= 48)
        org.junit.Assert.assertFalse("the next version is not in it", text.contains("\n## "))
        org.junit.Assert.assertEquals("", changesOf(all, "9.9.9"))
    }

    /** Once a day, once for each version, and what was found is still there after a restart. */
    @Test fun updatesOnceADay() {
        val day = 24 * 3600_000L
        org.junit.Assert.assertFalse(Updater.due(1_000L, 1_000L + day - 1))
        org.junit.Assert.assertTrue(Updater.due(1_000L, 1_000L + day))
        org.junit.Assert.assertTrue("a clock that was set back", Updater.due(day, 5L))
        val prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
        try {
            prefs.updateFound = """{"tag":"v99.0.0","pre":false,"notes":"- One"}"""
            prefs.updateTold = ""
            Updater.load(prefs)
            org.junit.Assert.assertEquals("99.0.0", Updater.untold())
            Updater.tell(prefs)
            Updater.load(prefs)
            org.junit.Assert.assertEquals("99.0.0", Updater.available)
            org.junit.Assert.assertNull(Updater.untold())
            // a test version no longer counts once "Include pre-releases" is off
            prefs.preReleases = false
            prefs.updateFound = """{"tag":"v99.0.0-rc1","pre":true}"""
            Updater.load(prefs)
            org.junit.Assert.assertNull(Updater.available)
        } finally { Updater.forget(prefs); prefs.updateTold = ""; org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("wildfire", android.content.Context.MODE_PRIVATE).edit().remove("preReleases").commit() }
    }

    /** The launcher icon's three drawings, as a round launcher cuts them, and the logo of the start screen beside them. */
    @Test @Config(qualifiers = G2) fun realIcon() = realScreen("real_icon") {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun layer(id: Int) = androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(id), null, Modifier.fillMaxSize())
            // 72 of the 108 are visible
            @Composable fun icon(content: @Composable () -> Unit) = Box(Modifier.size(144.dp).clip(androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(216.dp)) { content() }
            }
            icon { layer(R.drawable.ic_launcher_background); layer(R.drawable.ic_launcher_foreground) }
            icon { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF4A3A5A))); layer(R.drawable.ic_launcher_mono) }
            icon { layer(R.drawable.ic_start_dark) }
        }
    }

    @Test @Config(qualifiers = G2) fun realSetSystem() = realScreen("real_set_system") { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = G2) fun realSetSystemEnd() = realScreen("real_set_system_end", focus = { focusOn("Engine") }) { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = G2) fun realSetAbout() = realScreen("real_set_about", focus = { focusOn("About Wildfire") }) { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = G2) fun realSetWeekly() = realScreen("real_set_weekly", focus = { focusOn("Weekly backup") }) { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = G2) fun realSetFeel() = realScreen("real_set_feel", focus = { focusOn("Animations") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realSlider() = realScreen("real_slider") {
        Window { bar, hints -> SliderView("Sound volume", 60, bar, Modifier, hints, {}, {}) {} }
    }

    /** L1 and R1 go round, B goes from a page to the cards; every page starts on its first row. */
    @Test @Config(qualifiers = G2) fun settingsPagesGoRound() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
            prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
            overlay = Overlay.SETTINGS
        }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { SettingsScreen(a, "0.3.0") }
            }
        }
        rule.waitForIdle()
        rule.onNode(hasText("Search engine, uBlock") and hasClickAction()).assertIsFocused()
        fun starts(row: String) { rule.waitForIdle(); rule.onNode(hasText(row) and hasClickAction()).assertIsFocused() }
        rule.runOnIdle { a.turnSettings(1) }; starts("Search engine")
        rule.runOnIdle { a.turnSettings(-1) }; starts("Check for updates")
        rule.runOnIdle { a.turnSettings(1) }; starts("Search engine")
        rule.runOnIdle { a.turnSettings(1) }; starts("Homepage")
        rule.runOnIdle { a.settingsBack() }; starts("Links, text size, zoom")
        org.junit.Assert.assertFalse(a.settingsDetail)
    }

    /** The setup, drawn by Wildfire's own screen on a new install at [step] (the place in [SetupStep]). [set] changes the settings first. */
    @Composable
    private fun AppSetup(step: Int, set: (Prefs) -> Unit = {}) {
        val a = remember {
            org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
                prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()).also { it.accent = ORANGE; it.setupStep = step }.also(set)
                look = resolveLook(prefs)
                setup = true
            }
        }
        SetupScreen(a) { FireCameraStrip("16:48", 82, LocalFire.current, camera = null, height = 32.dp) }
    }
    @Test @Config(qualifiers = G2) fun realSetupWelcome() = realScreen("real_setup_welcome") { AppSetup(0) }
    @Test @Config(qualifiers = G2) fun realSetupSearch() = realScreen("real_setup_search") { AppSetup(1) }
    @Test @Config(qualifiers = G2) fun realSetupLook() = realScreen("real_setup_look") { AppSetup(3) }
    @Test @Config(qualifiers = PHONE) fun realSetupLookPhone() = realScreen("real_setup_look_phone", phone = true) { AppSetup(3) }
    @Test @Config(qualifiers = SQUARE) fun realSetupLookSquare() = realScreen("real_setup_look_43", square = true) { AppSetup(3) }
    /** The same without a controller: only the key in "Back" is gone. */
    @Test @Config(qualifiers = SQUARE) fun realSetupLookSquareTouch() = realScreen("real_setup_look_43_touch", square = true) { androidx.compose.runtime.CompositionLocalProvider(LocalController provides false) { AppSetup(3) } }
    /** Every step in 16:9 used by touch, and a step with cards on a phone sideways and upright, on 4:3 and on a square screen, by touch and with a controller. */
    @Composable
    private fun Used(controller: Boolean, content: @Composable () -> Unit) = androidx.compose.runtime.CompositionLocalProvider(LocalController provides controller, LocalTouched provides !controller) { content() }
    @Test @Config(qualifiers = G2) fun realSetupWelcomeTouch() = realScreen("real_setup_welcome_touch") { Used(false) { AppSetup(0) } }
    @Test @Config(qualifiers = G2) fun realSetupSearchTouch() = realScreen("real_setup_search_touch") { Used(false) { AppSetup(1) } }
    @Test @Config(qualifiers = G2) fun realSetupExtrasTouch() = realScreen("real_setup_extras_touch") { Used(false) { AppSetup(2) } }
    @Test @Config(qualifiers = G2) fun realSetupLookTouch() = realScreen("real_setup_look_touch") { Used(false) { AppSetup(3) } }
    @Test @Config(qualifiers = G2) fun realSetupDoneTouch() = realScreen("real_setup_done_touch") { Used(false) { AppSetup(4) } }
    @Test @Config(qualifiers = SQUARE) fun realSetupSquareTouch() = realScreen("real_setup_43_touch", square = true) { Used(false) { AppSetup(2) } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupOneToOne() = realScreen("real_setup_11", square = true) { AppSetup(2) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupOneToOneTouch() = realScreen("real_setup_11_touch", square = true) { Used(false) { AppSetup(2) } }
    @Test @Config(qualifiers = SIDEWAYS) fun realSetupSideways() = realScreen("real_setup_sideways") { AppSetup(2) }
    @Test @Config(qualifiers = SIDEWAYS) fun realSetupSidewaysTouch() = realScreen("real_setup_sideways_touch") { Used(false) { AppSetup(2) } }
    @Test @Config(qualifiers = PHONE) fun realSetupExtrasPhonePad() = realScreen("real_setup_extras_phone_pad", phone = true) { Used(true) { AppSetup(2) } }
    /** The first step's card: half the row on 4:3 and square, the whole row on a phone held upright with a controller. */
    @Test @Config(qualifiers = SQUARE) fun realSetupWelcomeSquare() = realScreen("real_setup_welcome_43", square = true) { AppSetup(0) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupWelcomeOneToOne() = realScreen("real_setup_welcome_11", square = true) { AppSetup(0) }
    @Test @Config(qualifiers = PHONE) fun realSetupWelcomePhonePad() = realScreen("real_setup_welcome_phone_pad", phone = true) { Used(true) { AppSetup(0) } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSettingsOneToOne() = realScreen("real_settings_11", square = true) { AppSettings(null) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetLookOneToOne() = realScreen("real_set_look_11", square = true) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realLicencesOneToOne() = realScreen("real_licences_11", square = true) { Licences() }

    /** The time and battery: held upright in the strip, else in the header of Settings and Licences; the setup has them only held upright. */
    private fun timeStands(upright: Boolean, compact: Boolean) {
        var at by mutableStateOf(0)
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); look = resolveLook(prefs); overlay = Overlay.SETTINGS }
        val strip = @Composable { BasicText("the strip") }
        val header = @Composable { BasicText("the header") }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalCompact provides compact) {
                ProvideFire {
                    when (at) {
                        0, 1 -> SettingsScreen(a, "0.3.0", strip, header)
                        2, 3 -> LicencesPage(remember { licenceList() }, if (at == 3 && compact) 1 else -1, {}, Modifier, {}, strip, header) {}
                        else -> SetupScreen(a, strip)
                    }
                }
            }
        }
        for (screen in 0..4) {
            rule.runOnIdle { at = screen; a.settingsDetail = screen == 1; a.setup = screen == 4 }
            rule.waitForIdle()
            fun there(words: String) = rule.onAllNodes(hasText(words)).fetchSemanticsNodes().size
            org.junit.Assert.assertEquals("screen $screen: the strip", if (upright) 1 else 0, there("the strip"))
            org.junit.Assert.assertEquals("screen $screen: the header", if (upright || screen == 4) 0 else 1, there("the header"))
        }
    }
    @Test @Config(qualifiers = PHONE) fun timeStandsUpright() = timeStands(upright = true, compact = true)
    @Test @Config(qualifiers = SQUARE) fun timeStandsOnFourToThree() = timeStands(upright = false, compact = true)
    @Test @Config(qualifiers = ONE_TO_ONE) fun timeStandsOnASquare() = timeStands(upright = false, compact = true)
    @Test @Config(qualifiers = G2) fun timeStandsSideways() = timeStands(upright = false, compact = false)

    /** The choice of the theme begins where the title and the text above it begin. */
    private fun themeInLine(compact: Boolean) {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalCompact provides compact) { ProvideFire { AppSetup(3) } }
        }
        rule.waitForIdle()
        fun left(n: androidx.compose.ui.test.SemanticsNodeInteraction) = n.fetchSemanticsNode().positionInRoot.x
        // the first theme stands 3 inside the pill
        org.junit.Assert.assertEquals(left(rule.onNode(hasText("Make it yours"))), left(rule.onNode(hasText("Light") and hasClickAction())) - 3 * rule.density.density, 1f)
    }
    @Test @Config(qualifiers = G2) fun themeInLineSideways() = themeInLine(false)
    @Test @Config(qualifiers = SQUARE) fun themeInLineOnFourToThree() = themeInLine(true)
    @Test @Config(qualifiers = PHONE) fun themeInLineUpright() = themeInLine(true)

    /** With Hearth on the device: its two switches, and the confirm button only while Hearth does not set it. */
    @Test @Config(qualifiers = G2) fun realSetupHearth() = lookOfHearth { realScreen("real_setup_hearth") { AppSetup(0) } }
    @Test @Config(qualifiers = G2) fun realSetupHearthOn() = lookOfHearth { realScreen("real_setup_hearth_on") { AppSetup(0) { it.matchHearth = true; it.hearthLayout = true; it.hearthConfirm = "bottom"; it.hearthLetter = "A" } } }
    @Test @Config(qualifiers = G2) fun realSetupHearthLetter() = lookOfHearth { realScreen("real_setup_hearth_letter") { AppSetup(0) { it.hearthLayout = true; it.hearthConfirm = "bottom" } } }
    @Test @Config(qualifiers = G2) fun realSetupExtras() = realScreen("real_setup_extras") { AppSetup(2) }
    @Test @Config(qualifiers = G2) fun realSetupDone() = realScreen("real_setup_done") { AppSetup(4) }
    @Test fun realSetupLight() = realScreen("real_setup_light", ThemeMode.LIGHT) { AppSetup(2) { it.themeIndex = 0 } }
    @Test @Config(qualifiers = PHONE) fun realSetupPhone() = realScreen("real_setup_phone", phone = true) { AppSetup(0) }
    @Test @Config(qualifiers = PHONE) fun realSetupExtrasPhone() = realScreen("real_setup_extras_phone", phone = true) { AppSetup(2) }

    /**
     * The real app with a camera cutout as Android reports it, [cut] pixels of its edge: at the top held upright, at the left sideways. The black dot
     * stands for the camera.
     */
    private fun withCamera(cut: Int, upright: Boolean, test: (MainActivity) -> Unit) {
        Prefs(org.robolectric.RuntimeEnvironment.getApplication()).also { it.accent = ORANGE; it.animations = false }
        fixedClock = "16:48" to 82
        try { started(MainActivity::class.java) { a ->
            val root = a.findViewById<android.view.ViewGroup>(android.R.id.content)
            val edge = if (upright) androidx.core.graphics.Insets.of(0, cut, 0, 0) else androidx.core.graphics.Insets.of(cut, 0, 0, 0)
            val type = androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { _, i -> androidx.core.view.WindowInsetsCompat.Builder(i).setInsets(type, edge).build() }
            androidx.core.view.ViewCompat.dispatchApplyWindowInsets(root, androidx.core.view.WindowInsetsCompat.Builder().build())
            if (cut > 0) root.addView(
                object : android.view.View(a) {
                    override fun onDraw(c: android.graphics.Canvas) {
                        val at = cut * 0.55f
                        c.drawCircle(if (upright) width / 2f else at, if (upright) at else height / 2f, cut * 0.3f, android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true })
                    }
                },
            )
            a.splash = false; a.touring = false; a.dialog = null
            letRun(400)
            test(a)
        } } finally { fixedClock = null }
    }

    /** What the windows show in the bar: a window with one button only "A" and its word, else "A Select" and "B Back". */
    @Test @Config(qualifiers = G2) fun windowHints() {
        var hints = emptyList<Pair<String, String>>()
        val say: (List<Pair<String, String>>) -> Unit = { hints = it }
        val bar = FireSpec.BAR
        val both = listOf("A" to "Select", "B" to "Back")
        val notes = fireUpdateNotes("- One")
        val slider = @Composable { SliderView("Sound volume", 60, bar, Modifier, say, {}, {}) {} }
        val list = @Composable { SeveralView("Lists", listOf(Choice("One", true), Choice("Two", false)), bar, Modifier, say, {}, {}) {} }
        val windows = listOf<Triple<String, List<Pair<String, String>>, @Composable () -> Unit>>(
            Triple("about", listOf("A" to "Close")) { AboutView("0.3.0", bar, Modifier, say, {}) {} },
            Triple("what changed", listOf("A" to "Close")) { ChangesView("0.3.0", notes, bar, Modifier, say, {}) {} },
            Triple("question", both) { ConfirmView("Clear?", "", "Clear", "Not now", bar, Modifier, say, {}) {} },
            Triple("choice", both) { PickView("Theme", listOf(Choice("Dark", true)), bar, Modifier, say, {}) {} },
            Triple("typing", listOf("A" to "Select", "B" to "Cancel")) { TypeView("New folder", "", "", "Create", bar, Modifier, say, {}) {} },
            Triple("message", listOf("A" to "OK")) { MessageView("example.org", "Hello", bar, Modifier, say) {} },
            Triple("new version", both) { UpdateView(FireUpdate("Wildfire", "0.3.0", "Firelight", available = "0.3.1"), notes, bar, Modifier, say, {}) {} },
            // the next A or B is the answer here
            Triple("learn the button", emptyList()) { LearnConfirmView(bar, Modifier, say) {} },
            Triple("slider, on its bar", listOf("\u25C0\u25B6" to "Change", "A" to "Done", "B" to "Cancel"), slider),
            Triple("slider, on a button", listOf("A" to "Select", "B" to "Cancel"), slider),
            Triple("the menu of a link", both) { LinkMenu(bar, say) },
            Triple("several, on a chosen one", listOf("A" to "Unselect", "Start" to "Done", "B" to "Cancel"), list),
            Triple("several, on a button", listOf("A" to "Select", "Start" to "Done", "B" to "Cancel"), list),
        )
        var at by mutableIntStateOf(0)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { androidx.compose.runtime.key(at) { windows[at].third() } }
            }
        }
        windows.forEachIndexed { i, (name, words, _) ->
            rule.runOnIdle { at = i }
            rule.waitForIdle()
            if (name == "slider, on a button") focusOn("Done")
            if (name == "several, on a button") focusOn("Done")
            rule.waitForIdle()
            org.junit.Assert.assertEquals(name, words, hints)
        }
    }

    /**
     * The first step of the setup in the real app: the window that waits for the confirm button, the one that asks for its letter and the message
     * after it. None has hints, and none lies on "Next".
     */
    private fun overTheSetup(picture: String?, upright: Boolean = false) = withCamera(0, upright) { a ->
        a.prefs.setupStep = 0; a.setup = true; a.settingsVersion++
        letRun(400)
        fun box(words: String) = rule.onNode(hasText(words) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        fun draw(name: String) { if (picture != null) a.window.decorView.captureRoboImage("build/screens/real_setup_$name$picture.png") }
        val next = box("Next")
        val u = next.height / 56
        // the card ends 22 below its last button, and 8 more below the last row of a list
        a.dialog = Dlg.LearnConfirm
        letRun(400)
        org.junit.Assert.assertTrue("the button: ${box("Cancel")} $next", box("Cancel").bottom + 22 * u <= next.top)
        draw("learn")
        a.askLetter { a.toast("Confirm button set", ok = true) }
        letRun(400)
        org.junit.Assert.assertTrue("its letter: ${box(letterNames.last())} $next", box(letterNames.last()).bottom + 30 * u <= next.top)
        draw("letter")
        (a.dialog as Dlg.Pick).let { a.dialog = null; it.onPick(0) }
        letRun(400)
        val said = rule.onNode(hasText("Confirm button set"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val end = said.center.y + FireMessageSpec.HEIGHT.value / 2 * u
        org.junit.Assert.assertEquals("the message stands 12 above Next", next.top - 12 * u, end, 2f)
        draw("learnt")
    }
    @Test @Config(qualifiers = G2) fun overTheSetupSideways() = overTheSetup("")
    @Test @Config(qualifiers = SQUARE) fun overTheSetupOnFourToThree() = overTheSetup("_43")
    @Test @Config(qualifiers = CAMERA_PHONE) fun overTheSetupUpright() = overTheSetup("_phone", upright = true)
    @Test @Config(qualifiers = ONE_TO_ONE) fun overTheSetupOnASquare() = overTheSetup(null)
    @Test @Config(qualifiers = SIDEWAYS) fun overTheSetupOnAPhoneSideways() = overTheSetup(null)

    /** What the camera's test opens, one after the other, each with something that stands in its header. */
    private val cameraScreens: List<Triple<String, String, (MainActivity) -> Unit>> = listOf(
        Triple("start", "Search or type an address") { it.setup = false; it.browser.tab!!.url = "" },
        Triple("page", "example.org") { it.browser.tab!!.url = "https://example.org/" },
        Triple("bookmarks", "Bookmarks") { it.dialog = Dlg.Bookmarks },
        Triple("settings", "Settings") { it.dialog = null; it.overlay = Overlay.SETTINGS },
        Triple("licences", "Licences") { it.dialog = Dlg.Licences() },
        Triple("tabs", "Tabs") { it.dialog = null; it.overlay = Overlay.TABS },
        Triple("setup", "STEP 3 OF 5") { it.overlay = Overlay.NONE; it.prefs.setupStep = 2; it.setup = true; it.settingsVersion++ },
    )

    /** Where the header's words of every screen stand, and how high the web page starts, with a camera of [cut] pixels. [draw]: the pictures too. */
    private fun cameraTops(cut: Int, upright: Boolean, draw: Boolean = false): Map<String, Rect> {
        val tops = linkedMapOf<String, Rect>()
        withCamera(cut, upright) { a ->
            for ((name, words, open) in cameraScreens) {
                open(a)
                letRun(500)
                if (draw) a.window.decorView.captureRoboImage("build/screens/real_camera_$name.png")
                val found = rule.onAllNodes(hasText(words, substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                org.junit.Assert.assertTrue("$name: no $words", found.isNotEmpty())
                // the last one drawn lies on top
                tops[name] = found.last().boundsInRoot
                if (name == "page") tops["the page"] = IntArray(2).also { a.geckoView!!.getLocationInWindow(it) }.let { (x, y) -> Rect(x.toFloat(), y.toFloat(), x.toFloat(), y.toFloat()) }
            }
        }
        return tops
    }

    /** Held upright the camera's room is left once: with a camera everything stands lower by what the strip grows, and by no more. */
    @Test @Config(qualifiers = CAMERA_PHONE) fun cameraUpright() {
        val without = cameraTops(0, true)
        val cut = 80
        val with = cameraTops(cut, true, draw = true)
        // the strip is 24 units high without a camera: a phone 411 dp wide has 466 units
        val strip = 24 * 411 * 2 / 466f
        for ((name, at) in without) {
            val moved = with.getValue(name).top - at.top
            when (name) {
                // the words of the setup stand above its buttons, at the bottom
                "setup" -> org.junit.Assert.assertEquals(name, 0f, moved, 2f)
                // in the middle of what the strip leaves
                "bookmarks" -> org.junit.Assert.assertEquals(name, (cut - strip) / 2, moved, 2f)
                else -> org.junit.Assert.assertEquals(name, cut - strip, moved, 2f)
            }
            org.junit.Assert.assertTrue("$name lies under the camera", with.getValue(name).top >= cut)
        }
    }

    /** Sideways everything moves beside the camera, as before, and a video in full screen takes the whole screen in both. */
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun cameraSideways() {
        val without = cameraTops(0, false)
        val with = cameraTops(80, false)
        for ((name, at) in without) org.junit.Assert.assertEquals("$name: not lower", at.top, with.getValue(name).top, 2f)
        // 8 units more than the camera's own room; a phone 411 dp high has 466 units
        org.junit.Assert.assertEquals("beside it", 80f + 8 * 411 * 2 / 466f, with.getValue("the page").left - without.getValue("the page").left, 2f)
        cameraFull(false)
    }
    @Test @Config(qualifiers = CAMERA_PHONE) fun cameraFullUpright() = cameraFull(true)
    private fun cameraFull(upright: Boolean) = withCamera(80, upright) { a ->
        a.setup = false
        a.browser.tab!!.url = "https://example.org/"; a.browser.tab!!.fullscreen = true
        letRun(400)
        val v = a.geckoView!!
        org.junit.Assert.assertEquals(listOf(0f, 0f), listOf(a.pageLeft, a.pageTop))
        org.junit.Assert.assertEquals(a.window.decorView.width to a.window.decorView.height, v.width to v.height)
    }

    /** A tap in the bar above a hint is the hint's too, in the bar of a page and in the other one. */
    @Test @Config(qualifiers = G2) fun hintsReachTheBarsEdge() {
        val got = mutableListOf<String>()
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalPress provides { got += it }) {
                ProvideFire { Column { BrowseBar(listOf("A" to "Open", "B" to "Back")); HintBar(listOf("X" to "Address", "Y" to "Bookmarks")) } }
            }
        }
        val u = rule.density.density
        fun tap(words: String, above: Boolean) {
            val b = rule.onAllNodes(hasText(words), useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
            val at = androidx.compose.ui.geometry.Offset(b.center.x, b.center.y + (if (above) -25 else 25) * u)
            rule.onRoot().performTouchInput { down(at); up() }
            rule.waitForIdle()
        }
        for (w in listOf("Open", "Back", "Address", "Bookmarks")) { tap(w, true); tap(w, false) }
        org.junit.Assert.assertEquals(listOf("A", "A", "B", "B", "X", "X", "Y", "Y"), got)
    }

    /** Every step starts on its first item, the last on its button; B goes back; the button says "Skip" where tasks are left. */
    @Test @Config(qualifiers = G2) fun setupSteps() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
            prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()).also { it.setupStep = 0 }
            setup = true
        }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { SetupScreen(a) }
            }
        }
        fun starts(item: String) { rule.waitForIdle(); rule.onNode(hasText(item) and hasClickAction()).assertIsFocused() }
        fun press(word: String) { rule.onNode(hasText(word) and hasClickAction()).performClick() }
        starts("Confirm button"); press("Next")
        starts("Search engine"); press("Next")
        starts("Default browser"); press("Skip")
        starts("Dark"); press("Next")
        starts("Start browsing")
        rule.runOnIdle { a.setupBack?.invoke() }; starts("Dark")
        rule.runOnIdle { a.setupBack?.invoke() }; starts("Default browser")
    }

    /** Down leads from every step to its buttons, and up from them back into the step; held sideways, on a 4:3 screen and upright. */
    private fun setupByDpad(compact: Boolean) {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); setup = true }
        var focus: androidx.compose.ui.focus.FocusManager? = null
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons, LocalCompact provides compact, LocalController provides true,
            ) {
                focus = androidx.compose.ui.platform.LocalFocusManager.current
                ProvideFire { SetupScreen(a, {}) }
            }
        }
        val words = listOf("Back", "Next", "Skip", "Start browsing")
        fun onButton(): Boolean { rule.waitForIdle(); return words.any { w -> rule.onAllNodes(hasText(w) and hasClickAction()).fetchSemanticsNodes().any { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused) == true } } }
        fun move(d: androidx.compose.ui.focus.FocusDirection) = rule.runOnIdle { focus!!.moveFocus(d) }
        for (step in SetupStep.entries) {
            rule.runOnIdle { a.prefs.setupStep = step.ordinal; a.settingsVersion++ }
            rule.waitForIdle()
            if (step == SetupStep.DONE) { org.junit.Assert.assertTrue(onButton()); move(androidx.compose.ui.focus.FocusDirection.Up); org.junit.Assert.assertFalse("$step: up stays on the buttons", onButton()) }
            var steps = 0
            while (!onButton()) { org.junit.Assert.assertTrue("$step: down never reaches the buttons", steps++ < 15); move(androidx.compose.ui.focus.FocusDirection.Down) }
            org.junit.Assert.assertTrue("$step: not from the step", steps > 0)
            for (side in listOf(androidx.compose.ui.focus.FocusDirection.Left, androidx.compose.ui.focus.FocusDirection.Right)) {
                move(side)
                org.junit.Assert.assertTrue("$step: $side leaves the buttons", onButton())
                move(androidx.compose.ui.focus.FocusDirection.Up)
                org.junit.Assert.assertFalse("$step: up stays on the buttons", onButton())
                steps = 0
                while (!onButton()) { org.junit.Assert.assertTrue("$step: down again", steps++ < 15); move(androidx.compose.ui.focus.FocusDirection.Down) }
            }
        }
    }
    @Test @Config(qualifiers = G2) fun setupByDpadSideways() = setupByDpad(false)
    @Test @Config(qualifiers = SQUARE) fun setupByDpadSquare() = setupByDpad(true)
    @Test @Config(qualifiers = PHONE) fun setupByDpadUpright() = setupByDpad(true)

    /** Match Hearth on the first step: Look goes from the steps at once, and comes back. */
    @Test @Config(qualifiers = G2) fun setupWithoutLook() = lookOfHearth {
        withSettings({ SetupScreen(it, {}) }) { a ->
            fun step(words: String) { rule.waitForIdle(); rule.onNode(hasText(words)).assertExists() }
            step("STEP 1 OF 5")
            rule.onNode(hasText("Match Hearth") and hasClickAction()).performClick(); step("STEP 1 OF 4")
            rule.runOnIdle { a.prefs.setupStep = SetupStep.LOOK.ordinal }; step("STEP 4 OF 4")
            rule.onNode(hasText("Start browsing")).assertExists()
            rule.runOnIdle { a.prefs.setupStep = 0 }; step("STEP 1 OF 4")
            rule.onNode(hasText("Match Hearth") and hasClickAction()).performClick(); step("STEP 1 OF 5")
            rule.onNode(hasText("Confirm button") and hasClickAction()).assertExists()
            rule.onNode(hasText("Use Hearth's button layout") and hasClickAction()).performClick()
            rule.waitForIdle()
            rule.onNode(hasText("Confirm button") and hasClickAction()).assertDoesNotExist()
        }
    }

    /** The splash: the peaks and the spark, the flame opening, and its end. */
    @Test @Config(qualifiers = G2) fun realSplashStart() = realScreen("real_splash_start") { SplashView(16f) }
    @Test @Config(qualifiers = G2) fun realSplashMid() = realScreen("real_splash_mid") { SplashView(40f) }
    @Test @Config(qualifiers = G2) fun realSplash() = realScreen("real_splash") { SplashView(75f) }
    @Test fun realSplashLight() = realScreen("real_splash_light", ThemeMode.LIGHT) { SplashView(75f) }
    @Test @Config(qualifiers = PHONE) fun realSplashPhone() = realScreen("real_splash_phone", phone = true) { SplashView(75f) }

    /** The tour over a page (over the start page with [start]), drawn by Wildfire's own overlay from the places the header, page and hints report. */
    @Composable
    private fun Touring(start: Boolean = false) {
        val pad = LocalController.current
        val a = remember {
            org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
                prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
                prefs.layoutMode = if (pad) 1 else 2
                touched = !pad
                touring = true
                MainActivity.instance = this
            }
        }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { MainActivity.instance = null } }
        Box(Modifier.fillMaxSize()) {
            if (start) NewTab() else Browsing()
            TourOverlay(a)
        }
    }
    private fun next(times: Int) = repeat(times) { rule.onNode(hasText("Next") and hasClickAction()).performClick(); rule.waitForIdle() }
    @Test @Config(qualifiers = G2) fun realTourAddress() = realScreen("real_tour_address") { Touring(start = true) }
    @Test @Config(qualifiers = G2) fun realTourPage() = realScreen("real_tour_page", focus = { next(1) }) { Touring() }
    @Test @Config(qualifiers = G2) fun realTourTabs() = realScreen("real_tour_tabs", focus = { next(2) }) { Touring() }
    @Test @Config(qualifiers = G2) fun realTourMenu() = realScreen("real_tour_menu", focus = { next(3) }) { Touring() }
    @Test @Config(qualifiers = G2) fun realTourBookmarks() = realScreen("real_tour_bookmarks", focus = { next(4) }) { Touring() }
    @Test fun realTourLight() = realScreen("real_tour_light", ThemeMode.LIGHT, focus = { next(2) }) { Touring() }
    @Test @Config(qualifiers = PHONE) fun realTourPhone() = realScreen("real_tour_phone", phone = true, focus = { next(3) }) { Touring() }

    /** The slider of a dialog: while the bar has the focus left and right go to it, in steps of 5; on the buttons they move the focus. */
    @Test @Config(qualifiers = G2) fun sliderTakesTheArrows() {
        val heard = mutableListOf<Int>()
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { SliderView("Sound volume", 60, 56.dp, Modifier, {}, { heard += it }, {}) {} }
            }
        }
        rule.waitForIdle()
        org.junit.Assert.assertTrue(MainActivity.sideways)
        for (code in listOf(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_LEFT)) {
            rule.onRoot().performKeyPress(androidx.compose.ui.input.key.KeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code)))
        }
        rule.runOnIdle { org.junit.Assert.assertEquals(listOf(65, 60, 55), heard) }
        focusOn("Done")
        rule.waitForIdle()
        org.junit.Assert.assertFalse(MainActivity.sideways)
    }

    /** The light of a tour never reaches into the page from the header or the hint bar, nor the page's own out of it. */
    @Test fun tourLightEndsAtThePage() {
        val page = androidx.compose.ui.geometry.Rect(12f, 56f, 818f, 411f)
        val holes = tourHoles(listOf(androidx.compose.ui.geometry.Rect(28f, 7f, 100f, 49f), androidx.compose.ui.geometry.Rect(600f, 419f, 700f, 459f)), 12f, 830f, 467f, page)
        org.junit.Assert.assertEquals(56f, holes[0].bottom, 0f)
        org.junit.Assert.assertEquals(411f, holes[1].top, 0f)
        org.junit.Assert.assertEquals(page, tourHoles(listOf(page), 12f, 830f, 467f, page)[0])
    }

    /** Draws [content] with an activity that only holds the settings, and gives it to [test]. */
    private fun withSettings(content: @Composable (MainActivity) -> Unit, test: (MainActivity) -> Unit) {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply {
            prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication())
            settingsDetail = true
        }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { content(a) }
            }
        }
        rule.waitForIdle()
        test(a)
    }

    private fun picture(): String {
        rule.waitForIdle()
        val file = java.io.File("build/redraw-check.png")
        rule.onRoot().captureRoboImage(file.path)
        val img = javax.imageio.ImageIO.read(file)
        return img.getRGB(0, 0, img.width, img.height, null, 0, img.width).contentHashCode().toString()
    }

    /** Presses the row with [text]: with the focus already on it, only its own switch, ember or value can make a difference. */
    private fun pressShows(text: String) {
        focusOn(text)
        val before = picture()
        org.junit.Assert.assertEquals("$text: the picture is not steady", before, picture())
        rule.onNode(hasText(text) and hasClickAction()).performClick()
        org.junit.Assert.assertNotEquals("$text: pressed, but nothing changed on the screen", before, picture())
    }

    /** What is switched or chosen in Settings shows at once, on every page. */
    @Test @Config(qualifiers = G2) fun settingsShowTheirChange() = withSettings({ SettingsScreen(it, "0.3.0", {}) { FireStatus("16:48", 82, LocalFire.current) } }) { a ->
        for ((page, row) in listOf(
            SettingsPages.PRIVACY to "Clear data on exit", SettingsPages.SITES to "Picture-in-picture",
            SettingsPages.LOOK to "AMOLED", SettingsPages.SYSTEM to "Include pre-releases", SettingsPages.SYSTEM to "Diagnostic line", SettingsPages.SYSTEM to "Weekly backup",
        )) {
            rule.runOnIdle { a.settingsPage = page }
            pressShows(row)
        }
        // without Hearth its rows are locked; with it they are switches
        rule.runOnIdle { a.settingsPage = SettingsPages.HEARTH }
        rule.waitForIdle()
        org.junit.Assert.assertEquals(2, rule.onAllNodes(hasText("Needs Hearth")).fetchSemanticsNodes().size)
        lookOfHearth { rule.runOnIdle { a.settingsVersion++ }; pressShows("Match Hearth"); rule.runOnIdle { a.prefs.matchHearth = false } }
        rule.runOnIdle { a.updateLook() }
        Updater.answer = null
        rule.runOnIdle { a.settingsPage = SettingsPages.CONTROLS }
        focusOn("Cursor speed")
        rule.onNode(hasText("Cursor speed") and hasClickAction()).performClick()
        val before = picture()
        rule.runOnIdle { (a.dialog as Dlg.Pick).onPick(2) }
        org.junit.Assert.assertNotEquals("Cursor speed", before, picture())
        fun shows(page: Int, row: String, value: String) {
            rule.runOnIdle { a.settingsPage = page }
            focusOn(row)
            rule.onNode(hasText(row) and hasText(value) and hasClickAction()).assertExists("$row does not show $value")
        }
        shows(SettingsPages.LOOK, "Button hints", "Always")
        rule.runOnIdle { a.prefs.hintMode = HINTS_CURSOR }
        shows(SettingsPages.LOOK, "Button hints", hintNames[HINTS_CURSOR])
        shows(SettingsPages.SITES, "Homepage", "Start page")
        rule.runOnIdle { a.prefs.homepage = "https://en.wikipedia.org/wiki/Main_Page" }
        shows(SettingsPages.SITES, "Homepage", "en.wikipedia.org")
        withCard("1234-5678") {
            rule.runOnIdle { a.prefs.textSize = 110 } // draws the page again, now with a card
            shows(SettingsPages.SITES, "Download folder", "Internal storage")
            rule.onNode(hasText("Download folder") and hasClickAction()).performClick()
            rule.runOnIdle { (a.dialog as Dlg.Pick).onPick(1) }
            org.junit.Assert.assertTrue(a.prefs.downloadsOnCard)
            shows(SettingsPages.SITES, "Download folder", "SD card")
        }
    }

    /** The same in every step of the setup. */
    @Test @Config(qualifiers = G2) fun setupShowsItsChange() = withSettings({ SetupScreen(it, {}) }) { a ->
        fun step(n: Int) = rule.runOnIdle { a.prefs.setupStep = n; a.setup = true }
        fun pick(row: String, choice: Int, shown: String) {
            focusOn(row)
            rule.onNode(hasText(row) and hasClickAction()).performClick()
            rule.runOnIdle { (a.dialog as Dlg.Pick).onPick(choice) }
            rule.waitForIdle()
            rule.onNode(hasText(shown) and hasText(row) and hasClickAction()).assertExists("$row does not show $shown")
        }
        step(0); focusOn("Confirm button")
        rule.runOnIdle { a.prefs.confirmRight = true; a.prefs.letterIs("A"); a.updateLook() }
        rule.waitForIdle()
        rule.onNode(hasText("A confirms", substring = true) and hasText("Confirm button") and hasClickAction()).assertExists()
        step(1); pick("Search engine", 4, "Google"); pressShows("Ad blocker"); pick("Tracking protection", 0, "Standard")
        step(2); pressShows("Get Ember")
        step(3); pressShows("AMOLED")
        step(4)
        rule.waitForIdle()
        focusOn("Ad blocker")
        rule.waitForIdle()
        val before = picture()
        rule.runOnIdle { a.prefs.adBlock = !a.prefs.adBlock }
        org.junit.Assert.assertNotEquals("the summary", before, picture())
    }

    /** Who had the hints off before there were three choices keeps them off. */
    @Test fun hintsStayOff() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val saved = app.getSharedPreferences("wildfire", android.content.Context.MODE_PRIVATE)
        saved.edit().clear().putBoolean("showHints", false).commit()
        org.junit.Assert.assertEquals(HINTS_OFF, Prefs(app).hintMode)
        saved.edit().clear().commit()
        org.junit.Assert.assertEquals(0, Prefs(app).hintMode)
    }

    /** "With the cursor": the hints over the lower edge of the page. */
    @Test @Config(qualifiers = G2) fun realBrowseCursor() = realScreen("real_browse_cursor") {
        val a = remember { org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get() }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                Top()
                FireWildfireSheet(Modifier.weight(1f).fillMaxWidth(), edge = true) { WikiPage() }
            }
            HintsOver(a, true, Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) { BrowseBar(pageHints, own = downloadsButton) }
        }
    }

    /**
     * "With the cursor": the hints are a part of the frame. It has one colour all the way round and the page ends in round corners, with the
     * hints away, while they slide in, and when they are there.
     */
    private fun frameWithHints(mode: ThemeMode) {
        val paper = androidx.compose.ui.graphics.Color.Magenta
        var up by mutableStateOf(false)
        var bg = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val look = Look(palette(mode, ORANGE), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides true, LocalInputModeManager provides buttons) {
                ProvideFire {
                    val a = remember { org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get() }
                    bg = LocalFire.current.bg.toArgb()
                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
                            Top()
                            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth(), edge = true) { Box(Modifier.fillMaxSize().background(paper)) }
                        }
                        HintsOver(a, up, Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) { BrowseBar(pageHints) }
                    }
                }
            }
        }
        val u = rule.density.density
        /** Where the page ends, from the top. */
        fun look(at: String): Int {
            rule.mainClock.advanceTimeByFrame()
            val file = java.io.File("build/frame-check.png")
            rule.onRoot().captureRoboImage(file.path)
            val img = javax.imageio.ImageIO.read(file)
            fun near(a: Int, b: Int) = listOf(0, 8, 16).all { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) <= 2 }
            fun plain(x: Int, y: Int) = org.junit.Assert.assertTrue("$mode, $at: $x, $y is ${Integer.toHexString(img.getRGB(x, y))}", near(img.getRGB(x, y), bg))
            fun page(x: Int, y: Int) = org.junit.Assert.assertTrue("$mode, $at: $x, $y is not the page", near(img.getRGB(x, y), paper.toArgb()))
            val mid = (40 * u).toInt()
            val end = (img.height - 1 downTo 0).first { near(img.getRGB(mid, it), paper.toArgb()) } + 1
            val edge = (12 * u).toInt()
            for (left in listOf(true, false)) {
                fun x(n: Int) = if (left) n else img.width - 1 - n
                // beside the page and under it, up to the hints themselves
                for (y in (56 * u).toInt() until img.height) for (n in 0 until edge) plain(x(n), y)
                for (y in end + 1 until img.height) for (n in 0 until (26 * u).toInt()) plain(x(n), y)
                // a corner of 20: 3 in from both sides is the frame's, 8 in is the page's
                plain(x((15 * u).toInt()), end - (3 * u).toInt())
                page(x((20 * u).toInt()), end - (8 * u).toInt())
                page(x((13 * u).toInt()), end - (22 * u).toInt())
            }
            // nothing of a line or a glow over the end of the page
            for (y in end - (30 * u).toInt() until end - 1) for (n in listOf(img.width / 3, img.width / 2, img.width - mid)) page(n, y)
            for (n in (34 * u).toInt() until img.width - (34 * u).toInt()) plain(n, end + 1)
            return img.height - end
        }
        rule.mainClock.advanceTimeBy(300)
        val away = look("away")
        up = true
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        val slides = (1..10).map { rule.mainClock.advanceTimeByFrame(); look("sliding, frame $it") }
        rule.mainClock.advanceTimeBy(400)
        val there = look("there")
        org.junit.Assert.assertEquals("the edge of 12", 12f, away / u, 1f)
        org.junit.Assert.assertEquals("above the bar", 56f, there / u, 1f)
        org.junit.Assert.assertTrue("$slides", slides.any { it > away + 4 && it < there - 4 } && slides == slides.sorted())
    }
    @Test @Config(qualifiers = G2) fun frameWithHintsDark() = frameWithHints(ThemeMode.DARK)
    @Test @Config(qualifiers = G2) fun frameWithHintsLight() = frameWithHints(ThemeMode.LIGHT)
    @Test @Config(qualifiers = G2) fun frameWithHintsAmoled() = frameWithHints(ThemeMode.AMOLED)
    @Test @Config(qualifiers = G2) fun realPickHints() = realScreen("real_pick_hints") {
        Window { bar, hints -> PickView("Button hints", hintNames.mapIndexed { i, n -> Choice(n, i == 0, sub = hintSubs[i]) }, bar, Modifier, hints, {}) {} }
    }

    /** Bars hidden with R3: over every page, but not while something is open over it, nor without a controller to bring them back. */
    @Test fun barsByHand() {
        org.junit.Assert.assertFalse(areBarsAway(scrolled = false, byHand = false, open = false, controller = true))
        org.junit.Assert.assertTrue(areBarsAway(scrolled = false, byHand = true, open = false, controller = true))
        org.junit.Assert.assertFalse(areBarsAway(scrolled = false, byHand = true, open = true, controller = true))
        org.junit.Assert.assertFalse(areBarsAway(scrolled = false, byHand = true, open = false, controller = false))
        org.junit.Assert.assertTrue("scrolling hides them as before", areBarsAway(scrolled = true, byHand = false, open = false, controller = false))
    }

    /** The page with the bars hidden by R3, and the message that says how to get them back: on a wide screen under the slim strip. */
    @Composable
    private fun BarsHidden(said: Boolean = true, url: String = "https://en.wikipedia.org/wiki/Super_Metroid", private: Boolean = false, work: FireWork? = null) = Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            if (LocalCompact.current) FireCameraStrip("16:48", 82, LocalFire.current, camera = null, height = 32.dp) else SlimStripView(url, private, "16:48", work)
            FireWildfireSheet(Modifier.weight(1f).fillMaxWidth(), edge = true) { WikiPage() }
        }
        if (said) FireMessage(BARS_HIDDEN, LocalFire.current, Modifier.align(Alignment.BottomCenter).padding(bottom = FireSpec.BAR + FireSpec.EDGE, start = 16.dp, end = 16.dp), ok = null)
    }
    /** The ember while a page loads: in the slim strip in the lock's place, also in a private tab, and on a page without a lock the site stands at the same place. */
    @Test @Config(qualifiers = G2) fun realStripLoading() = realScreen("real_strip_loading") { BarsHidden(said = false, work = FireWork.Working) }
    @Test @Config(qualifiers = G2) fun realStripPrivate() = realScreen("real_strip_private", ThemeMode.LIGHT) { BarsHidden(said = false, private = true, work = FireWork.Done) }
    @Test @Config(qualifiers = G2) fun realStripHttp() = realScreen("real_strip_http", ThemeMode.AMOLED) { BarsHidden(said = false, url = "http://neverssl.com/") }

    /** The ember takes the logo's or the lock's place: nothing beside it moves when it comes and goes. */
    @Test @Config(qualifiers = G2) fun emberMovesNothing() {
        var work by mutableStateOf<FireWork?>(null)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false) {
                ProvideFire {
                    Column {
                        BrowseTop(4, "https://en.wikipedia.org/wiki/Super_Metroid", false, false, 23, true, work, {}, {}, {}, {}, time = "16:48", battery = 82)
                        SlimStripView("https://github.com/", false, "16:48", work)
                        SlimStripView("http://neverssl.com/", false, "16:48", work)
                    }
                }
            }
        }
        fun left(text: String): Float { rule.waitForIdle(); return rule.onNode(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x }
        val sites = listOf("en.wikipedia.org", "github.com", "neverssl.com")
        val before = sites.map(::left)
        org.junit.Assert.assertEquals("with and without a lock", before[1], before[2], 0.01f)
        for (w in FireWork.entries) { rule.runOnIdle { work = w }; org.junit.Assert.assertEquals("$w", before, sites.map(::left)) }
    }

    @Test @Config(qualifiers = G2) fun realBarsHidden() = realScreen("real_bars_hidden") { BarsHidden() }
    @Test @Config(qualifiers = PHONE) fun realBarsHiddenPhone() = realScreen("real_bars_hidden_phone", phone = true) { BarsHidden() }

    /** Holding R3 hides the bars and says so, every time; holding it again brings them back and says nothing. */
    @Test fun saysTheBarsAreHidden() = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false; a.touring = false; a.dialog = null
        a.browser.tab!!.url = "https://example.org/"
        val r3 = android.view.KeyEvent.KEYCODE_BUTTON_THUMBR
        fun hold() {
            a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, r3))
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
            a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, r3))
        }
        repeat(2) {
            a.message = null
            hold()
            org.junit.Assert.assertTrue(a.barsOff)
            org.junit.Assert.assertEquals("Bars hidden. Hold R3 to show them", a.message?.text)
            hold()
            org.junit.Assert.assertFalse(a.barsOff)
            org.junit.Assert.assertNull(a.message)
        }
    }

    /**
     * The cursor hits what it stands on: the real screen with the bars shown and hidden, and the real page view, which tells where a press
     * arrives. The page keeps its size, and what lies beside it or under a bar is never the page's.
     */
    private fun cursorHits(upright: Boolean) = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false; a.touring = false; a.dialog = null
        a.browser.tab!!.url = "https://example.org/"
        val confirm = if (a.look.confirmRight) android.view.KeyEvent.KEYCODE_BUTTON_B else android.view.KeyEvent.KEYCODE_BUTTON_A
        fun settle() = letRun(400)
        val got = mutableListOf<Pair<Float, Float>>()
        val sizes = mutableListOf<Int>()
        for (hidden in listOf(false, true, false)) {
            a.barsHidden = hidden
            settle()
            val v = a.geckoView!!
            org.junit.Assert.assertEquals(upright, a.compact)
            v.setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) got += e.x to e.y; true }
            sizes += v.height
            val at = IntArray(2).also { v.getLocationInWindow(it) }
            // Wildfire's idea of where the page stands, by which the cursor is drawn, is where it really stands
            org.junit.Assert.assertEquals("left, hidden $hidden", at[0].toFloat(), a.pageLeft, 1f)
            org.junit.Assert.assertEquals("top, hidden $hidden", at[1].toFloat(), a.pageTop, 1f)
            org.junit.Assert.assertEquals("the same edge at both sides", a.pageLeft, a.screenW - a.pageLeft - v.width, 1.5f)
            // what is seen of it ends at the bar, or at the edge
            val seen = a.barsSlide.seenEnd - a.pageTop
            org.junit.Assert.assertEquals("nothing of its beginning is covered", a.pageTop, a.barsSlide.seenTop, 1f)
            val under = a.screenH - a.pageTop - seen
            if (hidden) org.junit.Assert.assertEquals("the edge below is as wide as at the sides", a.pageLeft, under, 1.5f) else org.junit.Assert.assertTrue("a bar stands below", under > 3 * a.pageLeft)
            for ((x, y) in listOf(5f to 5f, v.width / 2f to v.height / 2f, v.width - 5f to seen - 5f)) {
                got.clear()
                a.cursorVisible = true; a.cursorX = x; a.cursorY = y
                a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, confirm)); a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, confirm))
                org.junit.Assert.assertEquals("hidden $hidden", listOf(x to y), got.toList())
            }
            // under the page: the frame, or a bar
            got.clear()
            // at the side, where no hint and no button stands: a hint's touch area is as high as the bar
            a.cursorVisible = true; a.cursorX = 1f; a.cursorY = seen + 3f
            a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, confirm)); a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, confirm))
            org.junit.Assert.assertEquals("hidden $hidden: beside the page", emptyList<Pair<Float, Float>>(), got.toList())
        }
        org.junit.Assert.assertEquals("the page keeps its size", 1, sizes.distinct().size)
    }
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi") fun cursorHitsSideways() = cursorHits(false)
    @Test @Config(qualifiers = "w411dp-h891dp-port-xhdpi") fun cursorHitsUpright() = cursorHits(true)

    /** "With the cursor": the page keeps its size when the hints come, a press right above them is the page's, also in its corners, and one on them is not. */
    @Test @Config(qualifiers = "w960dp-h540dp-land-xhdpi") fun cursorHitsAboveTheHints() = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false; a.touring = false; a.dialog = null
        a.prefs.hintMode = HINTS_CURSOR
        a.settingsVersion++
        a.browser.tab!!.url = "https://example.org/"
        val confirm = if (a.look.confirmRight) android.view.KeyEvent.KEYCODE_BUTTON_B else android.view.KeyEvent.KEYCODE_BUTTON_A
        letRun(400)
        val v = a.geckoView!!
        val got = mutableListOf<Pair<Float, Float>>()
        v.setOnTouchListener { _, e -> if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) got += e.x to e.y; true }
        fun press(x: Float, y: Float): List<Pair<Float, Float>> {
            got.clear()
            a.cursorVisible = true; a.cursorX = x; a.cursorY = y
            a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, confirm)); a.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, confirm))
            return got.toList()
        }
        val size = v.width to v.height
        org.junit.Assert.assertEquals("no hints yet", 0f, a.hintsOver)
        press(v.width / 2f, v.height / 2f)
        letRun(400)
        org.junit.Assert.assertTrue("the hints are there", a.hintsUp && a.hintsOver > 0f)
        org.junit.Assert.assertEquals("the page keeps its size", size, v.width to v.height)
        // the page reaches on below the edge while it stands below the header
        val end = a.barsSlide.seenEnd - a.pageTop - a.hintsOver
        for (x in listOf(3f, v.width / 2f, v.width - 3f)) org.junit.Assert.assertEquals(listOf(x to end - 2f), press(x, end - 2f))
        org.junit.Assert.assertEquals("on the hints", emptyList<Pair<Float, Float>>(), press(5f, end + 3f))
    }

    /** Fast scrolling: only a stick held all the way, and only after a moment. */
    @Test fun scrollsFasterWhileHeld() {
        fun near(want: Float, got: Float) = org.junit.Assert.assertEquals(want, got, 0.05f)
        /** Holds the stick at [ry] from [from] to [to], a frame every 16 ms, and says the last answer. */
        fun ScrollPace.hold(ry: Float, from: Long, to: Long): Float { var last = 0f; for (t in from..to step 16) last = times(0f, ry, t); return last }
        val p = ScrollPace()
        near(1f, p.hold(0.6f, 1000, 9000))
        near(1f, p.hold(1f, 9016, 9500))
        near(3f, p.hold(1f, 9516, 9016 + 1750))
        near(5f, p.hold(1f, 10782, 14000))
        // not quite all the way for a moment: it goes on
        near(5f, p.hold(0.8f, 14016, 14100))
        // the other way, a smaller tilt, or let go: from the start
        near(1f, p.hold(-1f, 14116, 14300))
        near(1f, p.hold(0.5f, 14316, 14400))
        near(1f, p.hold(1f, 14416, 14800))
        near(5f, p.hold(1f, 14816, 19000))
        near(1f, p.hold(1f, 19300, 19600))
    }

    /** The bars follow the player's way, added up, and never the page: so no loop can start between the two. */
    @Test fun barsDontLoop() {
        fun rule() = BarsRule(28f)
        // slowly or fast, the way counts
        for (step in listOf(0.5f, 3f, 27.9f, 400f)) {
            val b = rule()
            var gone = 0f
            while (true) { gone += step; if (b.push(step, false) == true) break; org.junit.Assert.assertTrue("$step: $gone", gone < 28f) }
            org.junit.Assert.assertTrue("$step: $gone", gone >= 28f)
            var back = 0f
            while (true) { back += step; if (b.push(-step, true) == false) break; org.junit.Assert.assertTrue("$step back: $back", back < 28f) }
            org.junit.Assert.assertTrue(back >= 28f && b.up)
        }
        // further the same way says nothing more
        val b = rule()
        org.junit.Assert.assertEquals(true, b.push(30f, false)); org.junit.Assert.assertNull(b.push(300f, true))
        // turning round starts the count anew: from where it turned
        org.junit.Assert.assertNull(b.push(-20f, true)); org.junit.Assert.assertNull(b.push(25f, true)); org.junit.Assert.assertNull(b.push(-20f, true))
        org.junit.Assert.assertEquals(false, b.push(-10f, true))
        // a trembling finger turns nothing round
        val t = rule()
        var said: Boolean? = null
        for (n in 1..20) { said = said ?: t.push(3f, false); said = said ?: t.push(-1f, false) }
        org.junit.Assert.assertEquals(true, said)
    }

    /** What a finger does counts only when it goes up or down, alone, and when the page doesn't use it itself. */
    @Test fun aFingersWay() {
        fun way() = FingerWay(8f).also { it.down(100f, 500f) }
        var f = way()
        org.junit.Assert.assertEquals(0f, f.move(100f, 495f), 0f)
        org.junit.Assert.assertEquals("the engine has not answered yet", 0f, f.move(102f, 470f), 0f)
        org.junit.Assert.assertEquals("then all of it counts", 30f, f.answer(f.id, false), 0f)
        org.junit.Assert.assertEquals(-20f, f.move(102f, 490f), 0f)
        f = way(); f.answer(f.id, false)
        org.junit.Assert.assertEquals("to the side", 0f, f.move(130f, 480f) + f.move(140f, 200f), 0f)
        f = way(); f.answer(f.id, false); f.lose()
        org.junit.Assert.assertEquals("a pinch", 0f, f.move(100f, 200f), 0f)
        f = way(); f.move(100f, 300f)
        org.junit.Assert.assertEquals("a map", 0f, f.answer(f.id, true) + f.move(100f, 200f), 0f)
        f = way(); f.move(100f, 300f); val old = f.id; f.down(100f, 500f)
        org.junit.Assert.assertEquals("an answer to the touch before", 0f, f.answer(old, false), 0f)
    }

    // ---- a web page with its bars, as it is scrolled ----

    private enum class Scrolled(val out: Float, val down: Float, val page: Float) { TOP(0f, 1f, 0f), HALF(0.5f, 0f, 0.2f), AWAY(1f, 0f, 0.5f), BACK(0f, 0f, 0.5f), END(1f, 0f, 1f) }

    /** A long page with lines to count, [at] from its top (0) to its end (1), and a line the site keeps at its lower edge, where the engine puts it. */
    @Composable
    private fun LongPage(slide: BarsSlide, at: Float) {
        val ink = Color(0xFF2A1D16)
        Box(Modifier.fillMaxSize().background(Color(0xFFF6F1EA))) {
            androidx.compose.ui.layout.Layout({
                Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                    BasicText("The first line of the page", style = TextStyle(color = ink, fontSize = 30.sp, fontFamily = WildfireFraunces))
                    for (n in 2..39) BasicText("Line $n. The player controls the bounty hunter Samus Aran.", Modifier.padding(top = 10.dp), style = TextStyle(color = ink, fontSize = 16.sp), maxLines = 1)
                    BasicText("The last line of the page", Modifier.padding(top = 10.dp, bottom = 34.dp), style = TextStyle(color = ink, fontSize = 20.sp, fontFamily = WildfireFraunces))
                }
            }) { m, c -> val p = m[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = c.maxWidth)); layout(c.maxWidth, c.maxHeight) { p.place(0, -((p.height - c.maxHeight) * at).toInt()) } }
            Box(Modifier.align(Alignment.BottomCenter).offset { androidx.compose.ui.unit.IntOffset(0, -slide.covered) }.fillMaxWidth().height(34.dp).background(Color(0xFF2A4B7C)), contentAlignment = Alignment.Center) {
                BasicText("What the site keeps at its lower edge", style = TextStyle(color = Color.White, fontSize = 14.sp))
            }
        }
    }

    @Composable
    private fun PageWithBars(at: Scrolled, touch: Boolean) {
        val slide = remember(at) { BarsSlide().apply { turn(true, false); out = at.out; down = at.down } }
        val compact = LocalCompact.current
        Box(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
            PageFrame(
                slide, sliding = true, framed = true, hidden = at.out == 1f,
                status = if (compact) ({ FireCameraStrip("16:48", 82, LocalFire.current, camera = null, height = 32.dp) }) else null,
                header = { BrowseTop(4, "https://en.wikipedia.org/wiki/Super_Metroid", false, false, 23, false, null, {}, {}, {}, {}, time = "16:48", battery = 82) },
                slim = if (compact) null else ({ SlimStripView("https://en.wikipedia.org/wiki/Super_Metroid", false, "16:48") }),
                find = null, bar = { if (touch) TouchBarView(false, true, false, true, {}, {}, {}, {}) else BrowseBar(pageHints, own = if (compact) null else downloadsButton) },
            ) { LongPage(slide, at.page) }
        }
    }

    private fun pageWithBars(shape: String, touch: Boolean = false, mode: ThemeMode = ThemeMode.DARK, states: List<Scrolled> = Scrolled.entries) {
        var at by mutableStateOf(states[0])
        for ((n, one) in states.withIndex()) {
            at = one
            val name = "real_page_${one.name.lowercase()}_$shape"
            if (n == 0) realScreen(name, mode, phone = touch, square = shape == "43" || shape == "11") { PageWithBars(at, touch) }
            else { rule.waitForIdle(); rule.onRoot().captureRoboImage("build/screens/$name.png") }
        }
    }
    @Test @Config(qualifiers = G2) fun pageWithBarsWide() = pageWithBars("169")
    @Test @Config(qualifiers = SQUARE) fun pageWithBarsSquare() = pageWithBars("43")
    @Test @Config(qualifiers = ONE_TO_ONE) fun pageWithBarsOneToOne() = pageWithBars("11")
    @Test @Config(qualifiers = PHONE) fun pageWithBarsPhone() = pageWithBars("phone", touch = true)
    @Test @Config(qualifiers = SIDEWAYS) fun pageWithBarsSideways() = pageWithBars("sideways")
    @Test @Config(qualifiers = G2) fun pageWithBarsLight() = pageWithBars("light", mode = ThemeMode.LIGHT, states = listOf(Scrolled.HALF, Scrolled.BACK))
    @Test @Config(qualifiers = G2) fun pageWithBarsAmoled() = pageWithBars("amoled", mode = ThemeMode.AMOLED, states = listOf(Scrolled.HALF, Scrolled.BACK))

    /** The quick menu on a phone held sideways. */
    @Test @Config(qualifiers = SIDEWAYS) fun menuSideways() = realScreen("real_menu_page_sideways", focus = { focusOn("Reload") }) { MenuPage() }
    @Test @Config(qualifiers = SIDEWAYS) fun menuWildfireSideways() = realScreen("real_menu_wildfire_sideways", focus = { focusOn("Settings") }) { Menu(QamTab.WILDFIRE, "1 download running", listOf("L1/R1" to "Tab", "A" to "Select", "B" to "Back"), 0f) { WildfireRows(1, 100) {} } }

    // The main screens with Flare, in Dark, Light and AMOLED: only the accent is colourful, nothing brown is left.
    private fun flare(screen: String, mode: ThemeMode, focus: () -> Unit = {}, content: @Composable () -> Unit) =
        realScreen("real_flare_${screen}_${mode.name.lowercase()}", mode, accent = FLARE, focus = focus, content = content)
    @Composable
    private fun FlareLook(theme: Int) = AppSettings(SettingsPages.LOOK) { it.accent = FLARE; it.themeIndex = theme }
    @Test @Config(qualifiers = G2) fun flareBrowseDark() = flare("browse", ThemeMode.DARK) { Browsing() }
    @Test @Config(qualifiers = G2) fun flareBrowseLight() = flare("browse", ThemeMode.LIGHT) { Browsing() }
    @Test @Config(qualifiers = G2) fun flareBrowseAmoled() = flare("browse", ThemeMode.AMOLED) { Browsing() }
    @Test @Config(qualifiers = G2) fun flareNewtabDark() = flare("newtab", ThemeMode.DARK, focus = { focusOn("Wikipedia") }) { NewTab() }
    @Test @Config(qualifiers = G2) fun flareNewtabLight() = flare("newtab", ThemeMode.LIGHT, focus = { focusOn("Wikipedia") }) { NewTab() }
    @Test @Config(qualifiers = G2) fun flareNewtabAmoled() = flare("newtab", ThemeMode.AMOLED, focus = { focusOn("Wikipedia") }) { NewTab() }
    @Test @Config(qualifiers = G2) fun flareTabsDark() = flare("tabs", ThemeMode.DARK, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }
    @Test @Config(qualifiers = G2) fun flareTabsLight() = flare("tabs", ThemeMode.LIGHT, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }
    @Test @Config(qualifiers = G2) fun flareTabsAmoled() = flare("tabs", ThemeMode.AMOLED, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }
    @Test @Config(qualifiers = G2) fun flareDownloadsDark() = flare("downloads", ThemeMode.DARK) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun flareDownloadsLight() = flare("downloads", ThemeMode.LIGHT) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun flareDownloadsAmoled() = flare("downloads", ThemeMode.AMOLED) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun flareQamDark() = flare("qam", ThemeMode.DARK, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = G2) fun flareQamLight() = flare("qam", ThemeMode.LIGHT, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = G2) fun flareQamAmoled() = flare("qam", ThemeMode.AMOLED, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = G2) fun flareDialogDark() = flare("dialog", ThemeMode.DARK) { Question() }
    @Test @Config(qualifiers = G2) fun flareDialogLight() = flare("dialog", ThemeMode.LIGHT) { Question() }
    @Test @Config(qualifiers = G2) fun flareDialogAmoled() = flare("dialog", ThemeMode.AMOLED) { Question() }
    @Test @Config(qualifiers = G2) fun flareSettingsDark() = flare("settings", ThemeMode.DARK, focus = { focusOn("Privacy") }) { AppSettings(null) }
    @Test @Config(qualifiers = G2) fun flareSettingsLight() = flare("settings", ThemeMode.LIGHT, focus = { focusOn("Privacy") }) { AppSettings(null) }
    @Test @Config(qualifiers = G2) fun flareSettingsAmoled() = flare("settings", ThemeMode.AMOLED, focus = { focusOn("Privacy") }) { AppSettings(null) }
    @Test @Config(qualifiers = G2) fun flareLookDark() = flare("look", ThemeMode.DARK) { FlareLook(1) }
    @Test @Config(qualifiers = G2) fun flareLookLight() = flare("look", ThemeMode.LIGHT) { FlareLook(0) }
    @Test @Config(qualifiers = G2) fun flareLookAmoled() = flare("look", ThemeMode.AMOLED) { FlareLook(2) }
    @Test @Config(qualifiers = G2) fun flareSetupDark() = flare("setup", ThemeMode.DARK) { AppSetup(2) }
    @Test @Config(qualifiers = G2) fun flareSetupLight() = flare("setup", ThemeMode.LIGHT) { AppSetup(2) }
    @Test @Config(qualifiers = G2) fun flareSetupAmoled() = flare("setup", ThemeMode.AMOLED) { AppSetup(2) }
    /** The heading over the colours is longest with Flare; the texts about the right stick and R3. */
    @Test @Config(qualifiers = G2) fun flareSetupLook() = realScreen("real_flare_setup_look", accent = FLARE) { AppSetup(3) { it.accent = FLARE } }
    @Test @Config(qualifiers = PHONE) fun flareSetupLookPhone() = realScreen("real_flare_setup_look_phone", phone = true, accent = FLARE) { AppSetup(3) { it.accent = FLARE } }
    @Test @Config(qualifiers = G2) fun flareLookColours() = realScreen("real_flare_look_colours", accent = FLARE, focus = { focusOnIcon("Flare, chosen") }) { FlareLook(1) }
    @Test @Config(qualifiers = G2) fun realSetHideBars() = realScreen("real_set_hide_bars", focus = { focusOn("Hide bars while scrolling") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realSetScrollSpeed() = realScreen("real_set_scroll_speed", focus = { focusOn("Scroll speed") }) { AppSettings(SettingsPages.CONTROLS) }
    /** Twelve accents on a narrow upright screen, the last one chosen. */
    @Test @Config(qualifiers = PHONE) fun flareLookPhone() = realScreen("real_flare_look_phone", phone = true, accent = FLARE) { FlareLook(1) }

    // Every moved screen once in AMOLED, and once on a 4:3 handheld.
    @Test @Config(qualifiers = G2) fun realBrowseAmoled() = realScreen("real_browse_amoled", ThemeMode.AMOLED) { Browsing() }
    @Test @Config(qualifiers = SQUARE) fun realBrowseSquare() = realScreen("real_browse_43", square = true) { Browsing() }
    @Test @Config(qualifiers = G2) fun realNewtabAmoled() = realScreen("real_newtab_amoled", ThemeMode.AMOLED) { NewTab() }
    @Test @Config(qualifiers = SQUARE) fun realNewtabSquare() = realScreen("real_newtab_43", square = true) { NewTab() }
    @Test @Config(qualifiers = G2) fun realTabsAmoled() = realScreen("real_tabs_amoled", ThemeMode.AMOLED, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }
    @Test @Config(qualifiers = SQUARE) fun realTabsSquare() = realScreen("real_tabs_43", square = true, focus = { focusOn("Super Metroid – Wikipedia") }) { Tabs() }
    @Test @Config(qualifiers = G2) fun realFindAmoled() = realScreen("real_find_amoled", ThemeMode.AMOLED) { Find() }
    @Test @Config(qualifiers = SQUARE) fun realFindSquare() = realScreen("real_find_43", square = true) { Find() }
    @Test @Config(qualifiers = G2) fun realAddressAmoled() = realScreen("real_address_amoled", ThemeMode.AMOLED, focus = { rule.runOnIdle { field.requestFocus() } }) { Addressing() }
    @Test @Config(qualifiers = SQUARE) fun realAddressSquare() = realScreen("real_address_43", square = true, focus = { rule.runOnIdle { field.requestFocus() } }) { Addressing() }
    @Test @Config(qualifiers = G2) fun realBookmarksAmoled() = realScreen("real_bookmarks_amoled", ThemeMode.AMOLED) { BookmarkWindow() }
    @Test @Config(qualifiers = SQUARE) fun realBookmarksSquare() = realScreen("real_bookmarks_43", square = true) { BookmarkWindow() }
    @Test @Config(qualifiers = G2) fun realDownloadsAmoled() = realScreen("real_downloads_amoled", ThemeMode.AMOLED) { DownloadWindow() }
    @Test @Config(qualifiers = SQUARE) fun realDownloadsSquare() = realScreen("real_downloads_43", square = true) { DownloadWindow() }
    @Test @Config(qualifiers = G2) fun realQamAmoled() = realScreen("real_qam_amoled", ThemeMode.AMOLED, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = SQUARE) fun realQamSquare() = realScreen("real_qam_43", square = true, focus = { focusOn("Brightness") }) { MenuQuick() }
    @Test @Config(qualifiers = G2) fun realDialogAmoled() = realScreen("real_dialog_amoled", ThemeMode.AMOLED) { Question() }
    @Test @Config(qualifiers = SQUARE) fun realDialogSquare() = realScreen("real_dialog_43", square = true) { Question() }
    @Test @Config(qualifiers = G2) fun realPickAmoled() = realScreen("real_pick_amoled", ThemeMode.AMOLED) { Choices() }
    @Test @Config(qualifiers = SQUARE) fun realPickSquare() = realScreen("real_pick_43", square = true) { Choices() }
    @Test @Config(qualifiers = G2) fun realSettingsAmoled() = realScreen("real_settings_amoled", ThemeMode.AMOLED) { AppSettings(null) }
    @Test @Config(qualifiers = SQUARE) fun realSettingsSquare() = realScreen("real_settings_43", square = true) { AppSettings(null) }
    @Test @Config(qualifiers = G2) fun realSetLookAmoled() = realScreen("real_set_look_amoled", ThemeMode.AMOLED) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = SQUARE) fun realSetLookSquare() = realScreen("real_set_look_43", square = true) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realLicencesAmoled() = realScreen("real_licences_amoled", ThemeMode.AMOLED) { Licences() }
    @Test @Config(qualifiers = SQUARE) fun realLicencesSquare() = realScreen("real_licences_43", square = true) { Licences() }
    @Test @Config(qualifiers = G2) fun realCrashAmoled() = realScreen("real_crash_amoled", ThemeMode.AMOLED) { CrashView(true, Modifier, {}, {}) {} }
    @Test @Config(qualifiers = SQUARE) fun realCrashSquare() = realScreen("real_crash_43", square = true) { CrashView(true, Modifier, {}, {}) {} }
    @Test @Config(qualifiers = G2) fun realSetupAmoled() = realScreen("real_setup_amoled", ThemeMode.AMOLED) { AppSetup(2) }
    @Test @Config(qualifiers = SQUARE) fun realSetupSquare() = realScreen("real_setup_43", square = true) { AppSetup(2) }
    @Test @Config(qualifiers = G2) fun realSplashAmoled() = realScreen("real_splash_amoled", ThemeMode.AMOLED) { SplashView(75f) }
    @Test @Config(qualifiers = SQUARE) fun realSplashSquare() = realScreen("real_splash_43", square = true) { SplashView(75f) }
    @Test @Config(qualifiers = G2) fun realTourAmoled() = realScreen("real_tour_amoled", ThemeMode.AMOLED, focus = { next(2) }) { Touring() }
    @Test @Config(qualifiers = SQUARE) fun realTourSquare() = realScreen("real_tour_43", square = true, focus = { next(2) }) { Touring() }

    private fun licenceList() = licences { name -> listOf("../$name", "../docs/$name").map { java.io.File(it) }.first { it.exists() }.readText() }

    /** The kit's page of licences; [open]: the text that has the page to itself on a narrow screen. */
    @Composable
    private fun Licences(open: Int = -1) =
        LicencesPage(remember { licenceList() }, open, {}, Modifier, {}, { FireCameraStrip("16:48", 82, LocalFire.current, camera = null, height = 32.dp) }, { FireStatus("16:48", 82, LocalFire.current) }) {}

    @Composable
    private fun About() = Window { bar, hints -> AboutView("0.3.0", bar, Modifier, hints, {}) {} }

    @Composable
    private fun NoBackup() = Window { bar, hints -> ConfirmView("Update without a backup?", NO_BACKUP, "Update anyway", "Not now", bar, Modifier, hints, {}) {} }

    @Test @Config(qualifiers = G2) fun realLicencesFont() = realScreen("real_licences_font", focus = { focusOn("Fraunces") }) { Licences() }
    @Test @Config(qualifiers = PHONE) fun realLicencesTextPhone() = realScreen("real_licences_text_phone", phone = true) { Licences(9) }
    @Test @Config(qualifiers = SQUARE) fun realLicencesTextSquare() = realScreen("real_licences_text_43", square = true) { Licences(9) }
    @Test @Config(qualifiers = G2) fun realAbout() = realScreen("real_about") { About() }
    @Test @Config(qualifiers = PHONE) fun realAboutPhone() = realScreen("real_about_phone", phone = true) { About() }
    @Test @Config(qualifiers = G2) fun realNoBackup() = realScreen("real_no_backup", focus = { row("Not now").assertIsFocused() }) { NoBackup() }

    /** Every part has its owner and its whole licence, and the build copies them all into the app. */
    @Test fun licencesAreWhole() {
        val list = licences(org.robolectric.RuntimeEnvironment.getApplication())
        org.junit.Assert.assertEquals(licenceList(), list)
        org.junit.Assert.assertEquals("Wildfire", list.first().name)
        for (l in list) org.junit.Assert.assertTrue(l.name, l.owner.isNotBlank() && l.text.length > 500)
        // a line that is only drawn, with dashes or equals signs: the kit leaves it out. Every other word is there, in the text and as the kit shows it
        fun isRule(line: String) = line.trim().let { t -> t.length >= 5 && t.all { it == '-' || it == '=' } }
        fun words(t: String) = t.split(Regex("\\s+")).filter { it.isNotEmpty() && !isRule(it) }
        fun whole(name: String, file: String) {
            val text = list.first { it.name == name }.text
            org.junit.Assert.assertEquals(name, words(java.io.File(file).readText()), words(text))
            org.junit.Assert.assertEquals("$name, as shown", words(text), words(fireLicenceText(text)))
        }
        whole("Wildfire", "../LICENSE"); whole("GeckoView", "../MPL-2.0.txt"); whole("Fraunces", "../docs/FRAUNCES-OFL.txt")
        // as the kit shows them: no line that is only drawn, and a title keeps a line of its own
        for (l in list) org.junit.Assert.assertTrue(l.name, fireLicenceText(l.text).lines().none(::isRule))
        fun lines(name: String) = fireLicenceText(list.first { it.name == name }.text).lines().map { it.trim() }
        org.junit.Assert.assertEquals(listOf("GNU GENERAL PUBLIC LICENSE", "Version 3, 29 June 2007"), lines("Wildfire").take(2))
        org.junit.Assert.assertEquals(listOf("Apache License", "Version 2.0, January 2004"), lines("Guava").take(2))
        whole("Google Play services", "../Android-SDK-License.txt"); whole("AndroidX and Jetpack Compose", "../Apache-2.0.txt"); whole("Bluetooth icon from Lucide", "../ISC-Lucide.txt")
    }

    /** Upright a row opens its text on a page of its own, and B goes from there to the list, then out. */
    @Test @Config(qualifiers = PHONE) fun licenceOpensOnAPhone() = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false
        val d = Dlg.Licences()
        a.dialog = d
        letRun(500)
        org.junit.Assert.assertNull("nothing to scroll in the list", a.dialogScroll)
        rule.onNode(hasText("GeckoView") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        letRun(500)
        org.junit.Assert.assertEquals(1, d.open)
        org.junit.Assert.assertNotNull("the text scrolls", a.dialogScroll)
        a.closeDialog(); letRun(500)
        org.junit.Assert.assertEquals(-1, d.open)
        org.junit.Assert.assertSame(d, a.dialog)
        a.closeDialog()
        org.junit.Assert.assertNull(a.dialog)
    }

    /** Beside the list, L1 and R1 scroll the text. */
    @Test @Config(qualifiers = G2) fun licenceScrolls() = started(MainActivity::class.java) { a ->
        a.setup = false; a.splash = false
        a.dialog = Dlg.Licences()
        letRun(500)
        val axis = androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        // the text is the longest thing that scrolls
        fun at() = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes().map { it.config[axis] }.maxByOrNull { it.maxValue() }!!.value()
        fun press(code: Int) { for (what in listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) a.dispatchKeyEvent(android.view.KeyEvent(what, code)); letRun(1500) }
        org.junit.Assert.assertEquals(0f, at())
        press(android.view.KeyEvent.KEYCODE_BUTTON_R1)
        org.junit.Assert.assertTrue("${at()}", at() > 0f)
        press(android.view.KeyEvent.KEYCODE_BUTTON_L1)
        org.junit.Assert.assertEquals(0f, at())
    }

    /** A folder of backups in memory. [broken]: nothing can be written. */
    private class Folder : Backup.Shelf {
        val files = linkedMapOf<String, String>()
        var broken = false
        private fun saved(name: String) = Backup.Saved(name, android.net.Uri.parse("test://$name"))
        override fun all() = files.keys.map(::saved)
        override fun write(name: String, bytes: ByteArray): Backup.Saved { check(!broken); files[name] = String(bytes); return saved(name) }
        override fun read(it: Backup.Saved) = files[it.name]
        override fun delete(it: Backup.Saved) { files.remove(it.name) }
    }

    private fun inFolder(test: (Folder, android.content.Context, Prefs) -> Unit) {
        val real = Backup.shelf
        val f = Folder()
        Backup.shelf = { f }
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        try { test(f, app, Prefs(app).also { it.setupDone = true }) } finally { Backup.shelf = real }
    }

    private val day = 24 * 3600_000L

    /** Once a week, and only when something changed that is not just this device's. */
    @Test fun weeklyBackup() = inFolder { f, app, p ->
        val now = 1_798_000_000_000L
        fun weekly(at: Long) = Backup.weekly(app, p, at) != null
        p.setupDone = false
        org.junit.Assert.assertFalse("not before the setup is done", weekly(now))
        p.setupDone = true
        org.junit.Assert.assertTrue("the first", weekly(now))
        org.junit.Assert.assertFalse("nothing changed", weekly(now + 8 * day))
        p.openTabs = "https://example.org/"; p.updateChecked = "5"
        org.junit.Assert.assertFalse("only this device's", weekly(now + 8 * day))
        p.textSize = 120
        org.junit.Assert.assertFalse("not due yet", weekly(now + 6 * day))
        org.junit.Assert.assertTrue("changed", weekly(now + 9 * day))
        p.bookmarks = p.bookmarks + Bookmark("x", "https://example.org/", "Folder")
        p.weeklyBackup = false
        org.junit.Assert.assertFalse("off", weekly(now + 20 * day))
        p.weeklyBackup = true
        org.junit.Assert.assertTrue("a bookmark", weekly(now + 20 * day))
        p.textSize = 90
        org.junit.Assert.assertTrue("the last one is in the future", weekly(now + 10 * day))
        p.textSize = 80
        f.broken = true
        org.junit.Assert.assertFalse("failed", weekly(now + 40 * day))
        f.broken = false
        org.junit.Assert.assertTrue("tried again", weekly(now + 40 * day))
        org.junit.Assert.assertEquals(5, f.files.size)
    }

    /** The newest ten stay, with the one just written always among them, and nothing else in the folder is touched. */
    @Test fun keepsTenBackups() = inFolder { f, app, p ->
        val now = 1_798_000_000_000L
        f.files["notes.json"] = "mine"; f.files["wildfire-backup-of-mine.txt"] = "mine"
        val names = (0 until 12).map { Backup.write(app, p, now + it * day) }
        org.junit.Assert.assertEquals(names.takeLast(10).toSet() + setOf("notes.json", "wildfire-backup-of-mine.txt"), f.files.keys.toSet())
        // the clock went back a year
        val old = Backup.write(app, p, now - 365 * day)
        org.junit.Assert.assertTrue(old in f.files)
        org.junit.Assert.assertEquals(12, f.files.size)
        // nothing goes when the new one could not be written
        f.broken = true
        val before = f.files.keys.toSet()
        org.junit.Assert.assertTrue(runCatching { Backup.write(app, p, now + 50 * day) }.isFailure)
        org.junit.Assert.assertEquals(before, f.files.keys.toSet())
    }

    /** What is written comes back, also the switch of the weekly backup. */
    @Test fun backupComesBack() = inFolder { f, app, p ->
        p.weeklyBackup = false; p.textSize = 150
        p.bookmarks = listOf(Bookmark("One", "https://example.org/", "Folder"))
        val text = f.files.getValue(Backup.write(app, p))
        app.getSharedPreferences("wildfire", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val new = Prefs(app)
        Backup.restore(app, new, text)
        org.junit.Assert.assertFalse(new.weeklyBackup)
        org.junit.Assert.assertEquals(150, new.textSize)
        org.junit.Assert.assertTrue(new.bookmarks.any { it.title == "One" && it.folder == "Folder" })
    }

    /** Before an update: a backup only when something changed, also with the weekly one off; when it fails Wildfire asks, and waits with that until no other window is open. */
    @Test fun backupBeforeAnUpdate() = inFolder { f, app, p ->
        p.weeklyBackup = false
        org.junit.Assert.assertTrue(Backup.beforeUpdate(app, p))
        org.junit.Assert.assertEquals(1, f.files.size)
        f.broken = true
        org.junit.Assert.assertTrue("nothing changed, so none is needed", Backup.beforeUpdate(app, p))
        p.textSize = 150
        org.junit.Assert.assertFalse(Backup.beforeUpdate(app, p))
        started(MainActivity::class.java) { a ->
            a.setup = false; a.splash = false; a.touring = false
            var went = 0
            a.afterBackup(true) { went++ }
            org.junit.Assert.assertEquals("it worked: nothing is asked", 1, went)
            org.junit.Assert.assertNull(a.dialog)
            a.dialog = Dlg.Bookmarks
            a.afterBackup(false) { went++ }
            letRun(300)
            org.junit.Assert.assertTrue(a.dialog is Dlg.Bookmarks)
            a.dialog = null
            letRun(500)
            org.junit.Assert.assertEquals("Update without a backup?", (a.dialog as Dlg.Confirm).title)
            a.closeDialog()
            org.junit.Assert.assertNull(a.dialog)
            org.junit.Assert.assertEquals("Not now", 1, went)
            a.afterBackup(false) { went++ }
            letRun(300)
            rule.onNode(hasText("Update anyway") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            org.junit.Assert.assertEquals(2, went)
        }
    }

    /** The groups and rows of System, in the guide's order. */
    @Test @Config(qualifiers = G2) fun systemInOrder() = withSettings({ SettingsScreen(it, "0.3.0", {}) { FireStatus("16:48", 82, LocalFire.current) } }) { a ->
        rule.runOnIdle { a.settingsPage = SettingsPages.SYSTEM }
        rule.waitForIdle()
        val order = listOf(
            "UPDATES", "Check automatically", "Include pre-releases", "What changed", "BACKUP", "Back up now", "Weekly backup", "Restore", "ACCESS", "Notification access", "Default browser", "Notifications",
            "HELP", "Show the tour", "Run the setup again", "Diagnostic line", "ABOUT", "About Wildfire", "Source code", "Licences", "Engine",
        )
        val y = order.map { rule.onNode(hasText(it), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y }
        org.junit.Assert.assertEquals(y.sorted(), y)
        for (gone in listOf("GitHub repository", "Copyright \u00A9 2026 Paul Ghimboasa")) rule.onNode(hasText(gone)).assertDoesNotExist()
    }

    @Test @Config(qualifiers = G2) fun realLicences() = realScreen("real_licences") { Licences() }
    @Test fun realLicencesLight() = realScreen("real_licences_light", ThemeMode.LIGHT) { Licences() }
    @Test @Config(qualifiers = PHONE) fun realLicencesPhone() = realScreen("real_licences_phone", phone = true) { Licences() }

    /** The screen after a crash. */
    @Test @Config(qualifiers = G2) fun realCrash() = realScreen("real_crash") { CrashView(true, Modifier, {}, {}) {} }
    @Test fun realCrashLight() = realScreen("real_crash_light", ThemeMode.LIGHT) { CrashView(true, Modifier, {}, {}) {} }
    @Test @Config(qualifiers = PHONE) fun realCrashPhone() = realScreen("real_crash_phone", phone = true) { CrashView(false, Modifier, {}, {}) {} }

    /** The saved passwords: the list window with a line above and "Remove all" below. */
    @Test @Config(qualifiers = G2) fun realPasswords() = realScreen("real_passwords") {
        Window { bar, hints ->
            PasswordsView(listOf(Triple("1", "github.com", "robsretroroom"), Triple("2", "reddit.com", ""), Triple("3", "steamgriddb.com", "rob@example.org")), bar, Modifier, {}, {}, {}, hints) {}
        }
    }

    // Every moved screen in Light, and on an upright phone used by touch.
    @Test fun realBrowseLight() = realScreen("real_browse_light", ThemeMode.LIGHT) { Browsing() }
    @Test @Config(qualifiers = PHONE) fun realBrowsePhone() = realScreen("real_browse_phone", phone = true) { Browsing() }
    @Test fun realPrivateLight() = realScreen("real_private_light", ThemeMode.LIGHT) { PrivateTab() }
    @Test @Config(qualifiers = PHONE) fun realPrivatePhone() = realScreen("real_private_phone", phone = true) { PrivateTab() }
    @Test fun realNewTabLight() = realScreen("real_newtab_light", ThemeMode.LIGHT) { NewTab() }
    @Test @Config(qualifiers = PHONE) fun realNewTabPhone() = realScreen("real_newtab_phone", phone = true) { NewTab() }
    @Test fun realTabsLight() = realScreen("real_tabs_light", ThemeMode.LIGHT) { Tabs() }
    @Test @Config(qualifiers = PHONE) fun realTabsPhone() = realScreen("real_tabs_phone", phone = true) { Tabs() }
    @Test fun realFindLight() = realScreen("real_find_light", ThemeMode.LIGHT) { Find() }
    @Test @Config(qualifiers = PHONE) fun realFindPhone() = realScreen("real_find_phone", phone = true) { Find() }
    @Test fun realAddressLight() = realScreen("real_address_light", ThemeMode.LIGHT, focus = { rule.runOnIdle { field.requestFocus() } }) { Addressing() }
    @Test @Config(qualifiers = PHONE) fun realAddressPhone() = realScreen("real_address_phone", phone = true, focus = { rule.runOnIdle { field.requestFocus() } }) { Addressing() }

    /** Hints that change while they are on screen (Type to Open, Stop to Back) are drawn anew and still press their own button. */
    @Test fun hintsChange() {
        var typing by mutableStateOf(true)
        var loading by mutableStateOf(true)
        val pressed = mutableListOf<String>()
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalPress provides { pressed += it }) {
                ProvideFire {
                    Column {
                        BrowseBar(addressHints(!typing, "super met"))
                        HintBar(listOf("X" to "Address", "B" to (if (loading) "Stop" else "Back")))
                    }
                }
            }
        }
        rule.onNodeWithContentDescription("A, Type").assertExists()
        rule.onNodeWithContentDescription("B, Stop").assertExists()
        rule.runOnIdle { typing = false; loading = false }
        rule.onNodeWithContentDescription("A, Type").assertDoesNotExist()
        rule.onNodeWithContentDescription("B, Stop").assertDoesNotExist()
        rule.onNodeWithContentDescription("A, Open").performClick()
        rule.onNodeWithContentDescription("B, Back").performClick()
        rule.runOnIdle { org.junit.Assert.assertEquals(listOf("A", "B"), pressed) }
        // and back again
        rule.runOnIdle { typing = true; loading = true }
        rule.onNodeWithContentDescription("A, Type").assertExists()
        rule.onNodeWithContentDescription("B, Stop").assertExists()
    }

    /** A held direction whose release never comes (Ember took it): it ends when the keyboard opens and doesn't start again by itself. */
    @Test fun heldDirectionEnds() {
        val d = HeldDirection()
        org.junit.Assert.assertTrue(d.read(1)); org.junit.Assert.assertEquals(1, d.now)
        d.end() // the keyboard opens
        org.junit.Assert.assertEquals(0, d.now)
        org.junit.Assert.assertFalse("still held: not a new press", d.read(1))
        // the release is lost; the keyboard closes, and the next press counts at once
        d.end()
        org.junit.Assert.assertTrue(d.read(1)); org.junit.Assert.assertEquals(1, d.now)
        // the release comes after all: the press after it counts
        d.end(); d.read(0)
        org.junit.Assert.assertTrue(d.read(1))
        // another direction counts at once
        d.end()
        org.junit.Assert.assertTrue(d.read(-1)); org.junit.Assert.assertEquals(-1, d.now)
    }

    /** The start page never lets the web view behind it through (here a white one): no white at its edges. */
    @Test fun startPageIsNotSeeThrough() {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false) {
                ProvideFire { Box(Modifier.fillMaxSize().background(Color.White)) { StartPageView(marks, private = false, compact = false, first = remember { androidx.compose.ui.focus.FocusRequester() }, open = {}, hold = {}) } }
            }
        }
        rule.waitForIdle()
        val file = java.io.File("build/start-page-check.png")
        rule.onRoot().captureRoboImage(file.path)
        val img = javax.imageio.ImageIO.read(file)
        for ((x, y) in listOf(4 to 4, img.width - 5 to 4, 4 to img.height - 5, img.width - 5 to img.height - 5, img.width - 5 to img.height / 2)) {
            val c = java.awt.Color(img.getRGB(x, y))
            org.junit.Assert.assertTrue("light at $x, $y: $c", c.red < 120 && c.green < 120 && c.blue < 120)
        }
    }

    // ---- rc18 ----

    /** What holding a link that is a picture too offers, beside the place it was held at. */
    @Composable
    private fun LinkMenu(bar: androidx.compose.ui.unit.Dp, hints: (List<Pair<String, String>>) -> Unit, picture: Boolean = false, at: androidx.compose.ui.geometry.Offset? = null) {
        val a = remember { org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()) } }
        val rows = remember { a.heldItems(Tab(org.mozilla.geckoview.GeckoSession(), false), "https://en.wikipedia.org/wiki/Samus_Aran", if (picture) "https://example.org/a.png" else null, if (picture) "picture" else null, "Samus Aran") }
        MenuView("Samus Aran", rows.map { it.label to it.icon }, at, bar, Modifier, hints, {}) {}
    }
    private fun heldAt(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x, y)
    @Test @Config(qualifiers = G2) fun realLinkMenu() = realScreen("real_link_menu") { Window { bar, hints -> LinkMenu(bar, hints, at = heldAt(330f, 260f)) } }
    @Test @Config(qualifiers = G2) fun realLinkMenuLow() = realScreen("real_link_menu_low") { Window { bar, hints -> LinkMenu(bar, hints, picture = true, at = heldAt(1500f, 700f)) } }
    @Test fun realLinkMenuLight() = realScreen("real_link_menu_light", ThemeMode.LIGHT) { Window { bar, hints -> LinkMenu(bar, hints, at = heldAt(330f, 260f)) } }
    @Test @Config(qualifiers = SQUARE) fun realLinkMenuSquare() = realScreen("real_link_menu_43", square = true) { Window { bar, hints -> LinkMenu(bar, hints, at = heldAt(330f, 260f)) } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realLinkMenuOneToOne() = realScreen("real_link_menu_11", square = true) { Window { bar, hints -> LinkMenu(bar, hints, picture = true) } }
    @Test @Config(qualifiers = PHONE) fun realLinkMenuPhone() = realScreen("real_link_menu_phone", phone = true) { Window { bar, hints -> LinkMenu(bar, hints, picture = true) } }

    /** Wildfire's own window before Android asks, and the question before a backup is restored, in the app's own words. */
    @Composable
    private fun Asked(open: (MainActivity) -> Unit) = Window { bar, hints ->
        val d = remember {
            org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()) }.also(open).dialog as Dlg.Confirm
        }
        ConfirmView(d.title, d.message, d.yes, d.no, bar, Modifier, hints, {}, d.safe) {}
    }
    @Composable
    private fun AskCamera() = Asked {
        it.askForPage(arrayOf(android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO), NoAnswer(), free = true)
    }
    private class NoAnswer : org.mozilla.geckoview.GeckoSession.PermissionDelegate.Callback { var said: Boolean? = null; override fun grant() { said = true }; override fun reject() { said = false } }
    @Composable
    private fun Restoring() = Asked { it.askRestore("""{"app":"Wildfire","format":1}""") }
    @Test @Config(qualifiers = G2) fun realAskCamera() = realScreen("real_ask_camera") { AskCamera() }
    @Test @Config(qualifiers = SQUARE) fun realAskCameraSquare() = realScreen("real_ask_camera_43", square = true) { AskCamera() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realAskCameraOneToOne() = realScreen("real_ask_camera_11", square = true) { AskCamera() }
    @Test @Config(qualifiers = PHONE) fun realAskCameraPhone() = realScreen("real_ask_camera_phone", phone = true) { AskCamera() }
    @Test @Config(qualifiers = G2) fun realAskBrowser() = realScreen("real_ask_browser") { Asked { it.askFor(Ask.BROWSER) } }
    @Test @Config(qualifiers = G2) fun realAskQuiet() = realScreen("real_ask_quiet") { Asked { it.askFor(Ask.QUIET) } }
    @Test @Config(qualifiers = G2) fun realRestore() = realScreen("real_restore") { Restoring() }
    @Test @Config(qualifiers = SQUARE) fun realRestoreSquare() = realScreen("real_restore_43", square = true) { Restoring() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realRestoreOneToOne() = realScreen("real_restore_11", square = true) { Restoring() }
    @Test @Config(qualifiers = PHONE) fun realRestorePhone() = realScreen("real_restore_phone", phone = true) { Restoring() }

    /** "Access" after a no: a coal, "Not allowed" and the way to Android's settings. */
    @Test @Config(qualifiers = G2) fun realSetAccess() = realScreen("real_set_access", focus = { focusOn("Camera") }) { AppSettings(SettingsPages.SYSTEM) { it.asked = setOf("browser", "notes", "camera", "microphone", "place", "quiet") } }
    @Test @Config(qualifiers = SQUARE) fun realSetAccessSquare() = realScreen("real_set_access_43", square = true, focus = { focusOn("Camera") }) { AppSettings(SettingsPages.SYSTEM) { it.asked = setOf("browser", "camera") } }
    @Test @Config(qualifiers = PHONE) fun realSetAccessPhone() = realScreen("real_set_access_phone", phone = true, focus = { focusOn("Camera") }) { AppSettings(SettingsPages.SYSTEM) { it.asked = setOf("browser", "camera") } }
    @Test @Config(qualifiers = G2) fun realSetHearthFound() = lookOfHearth { realScreen("real_set_hearth_found") { AppSettings(SettingsPages.HEARTH) { it.matchHearth = true } } }

    // what this version changed, in the shapes that had no picture of it
    @Composable private fun Volume() = Window { bar, hints -> SliderView("Sound volume", 60, bar, Modifier, hints, {}, {}) {} }
    @Test @Config(qualifiers = SQUARE) fun realSliderSquare() = realScreen("real_slider_43", square = true) { Volume() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSliderOneToOne() = realScreen("real_slider_11", square = true) { Volume() }
    @Test @Config(qualifiers = PHONE) fun realSliderPhone() = realScreen("real_slider_phone", phone = true) { Volume() }
    @Test @Config(qualifiers = G2) fun realSliderOff() = realScreen("real_slider_off", focus = { focusOn("Done") }) { Window { bar, hints -> SliderView("Sound volume", 0, bar, Modifier, hints, {}, {}) {} } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realPickOneToOne() = realScreen("real_pick_11", square = true) { Choices() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realCrashOneToOne() = realScreen("real_crash_11", square = true) { CrashView(true, Modifier, {}, {}) {} }
    @Test @Config(qualifiers = PHONE) fun realCrashPhonePad() = realScreen("real_crash_phone_pad", phone = true) { Used(true) { CrashView(true, Modifier, {}, {}) {} } }
    @Test @Config(qualifiers = SIDEWAYS) fun realCrashSideways() = realScreen("real_crash_sideways") { CrashView(true, Modifier, {}, {}) {} }
    @Test @Config(qualifiers = G2) fun realAboutButton() = realScreen("real_about_quiet") { Window { bar, _ -> AboutView("0.3.0", bar, Modifier.focusProperties { canFocus = false }, {}, {}) {} } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realBookmarksOneToOne() = realScreen("real_bookmarks_11", square = true) { BookmarkWindow() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realDownloadsOneToOne() = realScreen("real_downloads_11", square = true) { DownloadWindow() }
    @Test @Config(qualifiers = SQUARE) fun realHistorySquare() = realScreen("real_history_43", square = true) { HistoryWindow(List(30) { Visit("https://example.org/$it", "Page $it", 1) }) }
    @Test @Config(qualifiers = G2) fun realHistoryLong() = realScreen("real_history_long") { HistoryWindow(List(30) { Visit("https://example.org/$it", "Page $it", 1) }) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realTabsOneToOne() = realScreen("real_tabs_11", square = true) { Tabs() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realTourTabsOneToOne() = realScreen("real_tour_11", square = true, focus = { next(2) }) { Touring() }
    @Test @Config(qualifiers = PHONE) fun realTourTabsPhonePad() = realScreen("real_tour_phone_pad", phone = true, focus = { next(2) }) { Used(true) { Touring() } }
    @Test @Config(qualifiers = PHONE) fun realTourMenuPhonePad() = realScreen("real_tour_menu_phone_pad", phone = true, focus = { next(3) }) { Used(true) { Touring() } }
    @Test @Config(qualifiers = SQUARE) fun realSetupHearthSquare() = lookOfHearth { realScreen("real_setup_hearth_43", square = true) { AppSetup(0) } }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupHearthOneToOne() = lookOfHearth { realScreen("real_setup_hearth_11", square = true) { AppSetup(0) } }
    @Test @Config(qualifiers = PHONE) fun realSetupHearthPhone() = lookOfHearth { realScreen("real_setup_hearth_phone", phone = true) { Used(true) { AppSetup(0) } } }
    @Test @Config(qualifiers = SIDEWAYS) fun realSetupHearthSideways() = lookOfHearth { realScreen("real_setup_hearth_sideways") { AppSetup(0) } }
    @Test @Config(qualifiers = SQUARE) fun realSetupDoneSquare() = realScreen("real_setup_done_43", square = true) { AppSetup(4) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupDoneOneToOne() = realScreen("real_setup_done_11", square = true) { AppSetup(4) }
    @Test @Config(qualifiers = PHONE) fun realSetupDonePhone() = realScreen("real_setup_done_phone", phone = true) { AppSetup(4) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realSetupLookOneToOne() = realScreen("real_setup_look_11", square = true) { AppSetup(3) }
    /** Only one thing is missing: it is a card, and the rest stands in the box below it. */
    private fun oneMissing(test: () -> Unit) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        org.robolectric.Shadows.shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        android.provider.Settings.Secure.putString(app.contentResolver, "enabled_notification_listeners", app.packageName)
        test()
    }
    @Test @Config(qualifiers = G2) fun realSetupDoneOne() = oneMissing { realScreen("real_setup_done_one") { AppSetup(4) } }
    @Test @Config(qualifiers = SQUARE) fun realSetupDoneOneSquare() = oneMissing { realScreen("real_setup_done_one_43", square = true) { AppSetup(4) } }
    @Test @Config(qualifiers = PHONE) fun realSetupDoneOnePhone() = oneMissing { realScreen("real_setup_done_one_phone", phone = true) { AppSetup(4) } }
    /** Nothing waits: one sentence, and nothing under the title. */
    @Composable private fun NothingWaits() = Menu(QamTab.NOTIFICATIONS, "", listOf("L1/R1" to "Tab", "B" to "Back"), 0f) { BasicText("No notifications", style = fireText(FireType.SMALL, LocalFire.current.sub)) }
    @Test @Config(qualifiers = G2) fun realNothingWaits() = realScreen("real_menu_notifications_none") { NothingWaits() }

    /** The heading and the colours begin in one line with the theme row: at the words' edge. */
    private fun accentInLine(compact: Boolean) {
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalCompact provides compact) { ProvideFire { AppSetup(3) } }
        }
        rule.waitForIdle()
        fun left(n: androidx.compose.ui.test.SemanticsNodeInteraction) = n.fetchSemanticsNode().positionInRoot.x
        val edge = left(rule.onNode(hasText("Make it yours")))
        org.junit.Assert.assertEquals("the heading", edge, left(rule.onNode(hasText("ACCENT COLOUR", substring = true))), 1f)
        org.junit.Assert.assertEquals("the colours", edge, left(rule.onNode(androidx.compose.ui.test.hasContentDescription(accentNames[0], substring = true), useUnmergedTree = true)), 1f)
    }
    @Test @Config(qualifiers = G2) fun accentInLineSideways() = accentInLine(false)
    @Test @Config(qualifiers = SQUARE) fun accentInLineOnFourToThree() = accentInLine(true)
    @Test @Config(qualifiers = PHONE) fun accentInLineUpright() = accentInLine(true)

    /**
     * No button of a window, of a tour's card or of a tip has the glass look: each is quiet or in the accent. It compares the colour inside every button with
     * the four a button can have on a solid window. (Wildfire has no tips. The round X beside a row is the kit's own round button, which has no quiet look.)
     */
    @Test @Config(qualifiers = G2) fun noButtonOfAWindowIsGlass() {
        val cards: List<Triple<String, List<String>, @Composable () -> Unit>> = listOf(true, false).flatMap { pad ->
            (0..4).map { card -> Triple("the tour's card ${card + 1}", emptyList<String>()) { Used(pad) { TourView(card, 5, "Tabs", "A text.", null, false, null, pad, null, onBack = {}, onNext = {}) } } }
        }
        val all = windows().filter { it.first != "crash" } + cards
        var at by mutableStateOf(-1)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, ORANGE), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire {
                    if (at >= 0) androidx.compose.runtime.key(at) { all[at].third() }
                    else Column(Modifier.fillMaxSize().background(LocalFire.current.solid).padding(20.dp)) {
                        for (style in listOf(FireButtonStyle.Glass, FireButtonStyle.Quiet, FireButtonStyle.Accent, FireButtonStyle.Primary)) FireButton("$style", LocalFire.current, false, Modifier.tap { }, style = style)
                    }
                }
            }
        }
        fun colours(): List<Pair<String, java.awt.Color>> {
            rule.waitForIdle()
            val file = java.io.File("build/glass-check.png")
            rule.onRoot().captureRoboImage(file.path)
            val img = javax.imageio.ImageIO.read(file)
            val px = rule.density.density
            // a pill with a word: 44 high, and not as wide as a row
            return rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { n ->
                val b = n.boundsInRoot
                kotlin.math.abs(b.height / px - 44) < 1.5f && b.width / px < 260 && n.config.getOrNull(SemanticsProperties.Text) != null && SemanticsActions.SetText !in n.config &&
                    n.config.getOrNull(SemanticsProperties.Focused) != true
            }.map { n -> n.config[SemanticsProperties.Text].joinToString() to java.awt.Color(img.getRGB((n.boundsInRoot.left + 10 * px).toInt(), n.boundsInRoot.center.y.toInt())) }
        }
        val (glass, quiet, accent) = colours().map { it.second }
        fun like(a: java.awt.Color, b: java.awt.Color) = kotlin.math.abs(a.red - b.red) <= 1 && kotlin.math.abs(a.green - b.green) <= 1 && kotlin.math.abs(a.blue - b.blue) <= 1
        org.junit.Assert.assertFalse("glass and quiet look the same: $glass", like(glass, quiet))
        val wrong = mutableListOf<String>()
        var seen = 0
        all.forEachIndexed { i, (name, _, _) ->
            rule.runOnIdle { at = i }
            for ((word, colour) in colours()) { seen++; if (!like(colour, quiet) && !like(colour, accent)) wrong += "$name, $word: $colour" }
        }
        org.junit.Assert.assertEquals(emptyList<String>(), wrong)
        org.junit.Assert.assertTrue("only $seen buttons", seen > 25)
    }

    /** Gives the item with [text] in it the real focus, as the D-pad would. */
    private fun focusOn(text: String) {
        rule.onNode(hasText(text) and hasClickAction()).performSemanticsAction(SemanticsActions.RequestFocus)
    }

    private fun focusOnIcon(label: String) {
        rule.onNode(androidx.compose.ui.test.hasAnyDescendant(androidx.compose.ui.test.hasContentDescription(label)) and hasClickAction() or (androidx.compose.ui.test.hasContentDescription(label) and hasClickAction()))
            .performSemanticsAction(SemanticsActions.RequestFocus)
    }

    // ---- kit alpha ----

    /** Wildfire's own accents on Light are the same twelve as in every app, and a colour that Hearth sent is not darkened again. */
    @Test fun accentsOnLight() {
        val want = listOf(0xB7803A, 0x57A08B, 0x4A78B7, 0x7562B7, 0xB75982, 0xB74B4B, 0xB77335, 0xAE9533, 0x76A03E, 0x3599A6, 0x8F9299, 0xB4510A)
        fun near(what: String, rgb: Int, c: Color) = listOf(16, 8, 0).forEach { s -> org.junit.Assert.assertEquals("$what ${Integer.toHexString(c.toArgb())}", (rgb shr s and 255).toFloat(), (c.toArgb() shr s and 255).toFloat(), 1f) }
        org.junit.Assert.assertEquals(want.size, accentColors.size)
        want.forEachIndexed { i, rgb ->
            val pal = palette(ThemeMode.LIGHT, i)
            near(accentNames[i], rgb, pal.fire().accent)
            // and as Hearth sends it: the same colour, already dark
            val p = Prefs(org.robolectric.RuntimeEnvironment.getApplication()).also { it.matchHearth = true; it.hearthLook = HearthLook(pal, "light", accentNames[i]).save() }
            near("Hearth's ${accentNames[i]}", rgb, resolveLook(p).pal.fire().accent)
            listOf(ThemeMode.DARK, ThemeMode.AMOLED).forEach { m -> org.junit.Assert.assertEquals(accentColors[i], palette(m, i).accent) }
        }
    }

    /** On a theme's row its preview stands beside the list, on every other row "About this setting" again. While Hearth sets the theme there is none. */
    @Test @Config(qualifiers = G2) fun themePreview() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get().apply { prefs = Prefs(org.robolectric.RuntimeEnvironment.getApplication()); overlay = Overlay.SETTINGS; settingsDetail = true; settingsPage = SettingsPages.LOOK }
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) { ProvideFire { SettingsScreen(a, "0.3.0") } }
        }
        fun there(text: String) = rule.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        rule.waitForIdle()
        for (t in FireTheme.entries) {
            focusOn(t.sub); rule.waitForIdle()
            org.junit.Assert.assertTrue("$t", there("PREVIEW \u00B7 " + t.word.uppercase()) && there(t.about) && !there("ABOUT THIS SETTING"))
        }
        focusOn("Vibration"); rule.waitForIdle()
        org.junit.Assert.assertTrue(there("ABOUT THIS SETTING") && !there("PREVIEW"))
        lookOfHearth {
            rule.runOnIdle { a.prefs.matchHearth = true; a.settingsVersion++ }; rule.waitForIdle()
            focusOn("AMOLED"); rule.waitForIdle()
            org.junit.Assert.assertTrue(there("ABOUT THIS SETTING") && !there("PREVIEW") && there("Hearth sets the theme"))
        }
    }

    @Test @Config(qualifiers = G2) fun realThemeLight() = realScreen("real_theme_light", focus = { focusOn("Light background") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realThemeAmoled() = realScreen("real_theme_amoled", focus = { focusOn("True black") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realThemeSystem() = realScreen("real_theme_system", focus = { focusOn("Switches with Android") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realThemeOnLight() = realScreen("real_theme_on_light", ThemeMode.LIGHT, focus = { focusOn("The default") }) { AppSettings(SettingsPages.LOOK) { it.themeIndex = 0 } }
    @Test @Config(qualifiers = G2) fun realThemeOnAmoled() = realScreen("real_theme_on_amoled", ThemeMode.AMOLED, focus = { focusOn("True black") }) { AppSettings(SettingsPages.LOOK) { it.themeIndex = 2 } }
    /** The lowest screen with the panel: the small picture gives way, the words don't. */
    @Test @Config(qualifiers = "w800dp-h400dp-land-xhdpi") fun realThemeLow() = realScreen("real_theme_low", focus = { focusOn("Switches with Android") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = "w800dp-h400dp-land-xhdpi") fun realAboutLow() = realScreen("real_about_low", focus = { focusOn("Notification access") }) { AppSettings(SettingsPages.SYSTEM) }
    @Test @Config(qualifiers = SIDEWAYS) fun realThemeSideways() = realScreen("real_theme_sideways", focus = { focusOn("The default") }) { AppSettings(SettingsPages.LOOK) }

    /** The accent colours with the rows around them, in every shape: six in a row at most. */
    private val onAColour: () -> Unit = { rule.onNodeWithContentDescription("Blue").performSemanticsAction(SemanticsActions.RequestFocus) }
    @Test @Config(qualifiers = G2) fun realColours() = realScreen("real_colours", focus = onAColour) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = SQUARE) fun realColoursSquare() = realScreen("real_colours_43", square = true, focus = onAColour) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realColoursOneToOne() = realScreen("real_colours_11", square = true, focus = onAColour) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = SIDEWAYS) fun realColoursSideways() = realScreen("real_colours_sideways", focus = onAColour) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = PHONE) fun realColoursPhone() = realScreen("real_colours_phone", phone = true, focus = { rule.onNodeWithContentDescription("Flare").performScrollTo() }) { AppSettings(SettingsPages.LOOK) }

    /** Every page of Settings and the start page, on Light and AMOLED. */
    private fun everyPage(shape: String, phone: Boolean) {
        var mode by mutableStateOf(ThemeMode.LIGHT)
        var page by mutableIntStateOf(-1)
        rule.setContent {
            val look = Look(palette(mode, ORANGE), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons,
                LocalCompact provides true, LocalController provides !phone, LocalTouched provides phone, LocalStrip provides if (phone) 0.dp else 32.dp,
            ) {
                ProvideFire { FireBackdrop(LocalFire.current) { androidx.compose.runtime.key(mode, page) { if (page < 0) NewTab() else AppSettings(page) { it.themeIndex = if (mode == ThemeMode.LIGHT) 0 else 2 } } } }
            }
        }
        // without Hearth, whatever the test before this one found
        rule.runOnIdle { HearthTheme.status = HearthTheme.Status.MISSING }
        for (m in listOf(ThemeMode.LIGHT, ThemeMode.AMOLED)) for (p in -1..SettingsPages.cards.lastIndex) {
            rule.runOnIdle { mode = m; page = p }
            rule.waitForIdle()
            val name = if (p < 0) "start" else listOf("privacy", "sites", "hearth", "look", "controls", "system")[p]
            rule.onRoot().captureRoboImage("build/screens/real_page_${name}_${shape}_${m.name.lowercase()}.png")
        }
    }
    @Test @Config(qualifiers = SQUARE) fun everyPageSquare() = everyPage("43", false)
    @Test @Config(qualifiers = ONE_TO_ONE) fun everyPageOneToOne() = everyPage("11", false)
    @Test @Config(qualifiers = PHONE) fun everyPagePhone() = everyPage("phone", true)

    // ---- kit beta ----

    /** What lies behind a menu: a web page or the start page, with its own hints. */
    @Composable
    private fun Behind(start: Boolean) = Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) {
        Top(start = start)
        if (start) Box(Modifier.weight(1f).fillMaxWidth()) { StartPageView(marks, private = false, compact = LocalCompact.current, first = remember { androidx.compose.ui.focus.FocusRequester() }, open = {}, hold = {}) }
        else FireWildfireSheet(Modifier.weight(1f).fillMaxWidth()) { WikiPage() }
        Bottom(if (windowOpen) emptyList() else if (start) startHints(true) else pageHints, page = !start, downloads = !windowOpen)
    }

    /** With "See-through menus" on: first what lies [behind], then [top] over it, with a still of what was there before. [over]: behind it is a web page. */
    private fun seeThrough(
        name: String, mode: ThemeMode = ThemeMode.DARK, phone: Boolean = false, square: Boolean = false, over: Boolean = true,
        behind: @Composable () -> Unit = { Behind(!over) }, focus: () -> Unit = {}, top: @Composable () -> Unit,
    ) {
        var open by mutableStateOf(false)
        try {
            rule.setContent {
                val look = Look(palette(mode, ORANGE), false)
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons,
                    LocalCompact provides (phone || square), LocalController provides !phone, LocalTouched provides phone, LocalStrip provides if (square) 32.dp else 0.dp,
                    LocalFireSeeThrough provides true, LocalOverPage provides over,
                ) { ProvideFire { FireBackdrop(LocalFire.current) { Box(Modifier.fillMaxSize()) { behind(); if (open) top() } } } }
            }
            rule.waitForIdle()
            val before = java.io.File("build/behind-$name.png")
            rule.onRoot().captureRoboImage(before.path)
            FireStill.test = FireTestStill(android.graphics.BitmapFactory.decodeFile(before.path)!!)
            onlyTop = true
            rule.runOnIdle { open = true }
            rule.waitForIdle(); focus(); rule.waitForIdle()
            rule.onRoot().captureRoboImage("build/screens/$name.png")
        } finally { onlyTop = false; windowOpen = false }
    }

    @Test @Config(qualifiers = G2) fun glassMenu() = seeThrough("real_glass_menu", focus = { focusOn("Reload") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun glassMenuLight() = seeThrough("real_glass_menu_light", ThemeMode.LIGHT, focus = { focusOn("Reload") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun glassMenuAmoled() = seeThrough("real_glass_menu_amoled", ThemeMode.AMOLED, focus = { focusOn("Reload") }) { MenuPage() }
    @Test @Config(qualifiers = G2) fun glassMenuHalf() = seeThrough("real_glass_menu_half") { MenuPage(gone = 0.5f) }
    @Test @Config(qualifiers = G2) fun glassMenuStart() = seeThrough("real_glass_menu_start", over = false, focus = { focusOn("Settings") }) { MenuWildfire(start = true) }
    @Test @Config(qualifiers = G2) fun glassMenuStartLight() = seeThrough("real_glass_menu_start_light", ThemeMode.LIGHT, over = false, focus = { focusOn("Settings") }) { MenuWildfire(start = true) }
    @Test @Config(qualifiers = SQUARE) fun glassMenuSquare() = seeThrough("real_glass_menu_43", square = true) { MenuPage() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun glassMenuOneToOne() = seeThrough("real_glass_menu_11", square = true) { MenuPage() }
    @Test @Config(qualifiers = PHONE) fun glassMenuPhone() = seeThrough("real_glass_menu_phone", phone = true) { MenuPage() }
    @Test @Config(qualifiers = SIDEWAYS) fun glassMenuSideways() = seeThrough("real_glass_menu_sideways") { MenuPage() }

    @Composable private fun GlassList() = Window { bar, hints -> PickView("Text size", textSizes.mapIndexed { i, n -> Choice("$n%", i == 4) }, bar, Modifier, hints, {}, glass = true) {} }
    @Test @Config(qualifiers = G2) fun glassList() = seeThrough("real_glass_list") { GlassList() }
    @Test @Config(qualifiers = G2) fun glassListLight() = seeThrough("real_glass_list_light", ThemeMode.LIGHT) { GlassList() }
    @Test @Config(qualifiers = G2) fun glassListAmoled() = seeThrough("real_glass_list_amoled", ThemeMode.AMOLED) { GlassList() }
    @Test @Config(qualifiers = SQUARE) fun glassListSquare() = seeThrough("real_glass_list_43", square = true) { GlassList() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun glassListOneToOne() = seeThrough("real_glass_list_11", square = true) { GlassList() }
    @Test @Config(qualifiers = PHONE) fun glassListPhone() = seeThrough("real_glass_list_phone", phone = true) { GlassList() }
    /** The list of a row opens over the settings, which Wildfire draws itself. */
    @Test @Config(qualifiers = G2) fun glassListSettings() = seeThrough("real_glass_list_settings", over = false, behind = { AppSettings(SettingsPages.LOOK) }) {
        Window { bar, hints -> PickView("Button hints", hintNames.mapIndexed { i, n -> Choice(n, i == 0, sub = hintSubs[i]) }, bar, Modifier, hints, {}, glass = true) {} }
    }
    /** From the quick menu: the menu stays open behind it, and the list shows the page, not the menu. */
    @Test @Config(qualifiers = G2) fun glassListFromMenu() = seeThrough("real_glass_list_from_menu") { MenuWildfire(); GlassList() }

    @Composable private fun GlassLink(x: Float = 330f) = Window { bar, hints -> LinkMenu(bar, hints, picture = true, at = heldAt(x, 260f)) }
    @Test @Config(qualifiers = G2) fun glassLink() = seeThrough("real_glass_link") { GlassLink() }
    @Test @Config(qualifiers = G2) fun glassLinkLight() = seeThrough("real_glass_link_light", ThemeMode.LIGHT) { GlassLink() }
    @Test @Config(qualifiers = G2) fun glassLinkAmoled() = seeThrough("real_glass_link_amoled", ThemeMode.AMOLED) { GlassLink() }
    @Test @Config(qualifiers = SQUARE) fun glassLinkSquare() = seeThrough("real_glass_link_43", square = true) { GlassLink() }
    @Test @Config(qualifiers = PHONE) fun glassLinkPhone() = seeThrough("real_glass_link_phone", phone = true) { GlassLink() }

    /** A question and a window with buttons stay solid with the switch on. */
    @Test @Config(qualifiers = G2) fun glassQuestion() = seeThrough("real_glass_question") { Question() }
    @Test @Config(qualifiers = G2) fun glassSlider() = seeThrough("real_glass_slider") { Volume() }

    @Test @Config(qualifiers = G2) fun realSeeThroughRow() = realScreen("real_see_through_row", focus = { focusOn("See-through menus") }) { AppSettings(SettingsPages.LOOK) { it.seeThrough = true } }
    @Test @Config(qualifiers = G2) fun realSeeThroughRowAmoled() = realScreen("real_see_through_row_amoled", ThemeMode.AMOLED, focus = { focusOn("See-through menus") }) { AppSettings(SettingsPages.LOOK) { it.themeIndex = 2 } }
    @Test @Config(qualifiers = PHONE) fun realSeeThroughRowPhone() = realScreen("real_see_through_row_phone", phone = true, focus = { focusOn("See-through menus") }) { AppSettings(SettingsPages.LOOK) }
    @Test @Config(qualifiers = G2) fun realAccessAllowed() = realScreen("real_access_allowed", focus = { focusOn("Camera") }) {
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.CAMERA)
        AppSettings(SettingsPages.SYSTEM) { it.asked = setOf("camera", "microphone") }
    }
    @Test @Config(qualifiers = SIDEWAYS) fun realHistorySideways() = realScreen("real_history_sideways") { HistoryWindow() }
    @Test @Config(qualifiers = SQUARE) fun realDownloadsSquareLong() = realScreen("real_bookmarks_43_long", square = true) { BookmarkWindow(list = entries + marks.map { Entry.Mark(it.copy(url = it.url + "/2")) }) }

    /** The dimmed layer covers the bar too, in one even darkness; a tap above the bar closes, one beside a hint does nothing. */
    @Test @Config(qualifiers = G2) fun dimmedBar() {
        var closed = 0
        var light by mutableStateOf(false)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, ORANGE), false)
            androidx.compose.runtime.CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons) {
                ProvideFire { Box(Modifier.fillMaxSize().background(Color.White)) {
                    if (light) MenuView("Link", listOf("Open" to Icons.plus), null, FireSpec.BAR, Modifier, {}, { closed++ }) {}
                    else ConfirmView("Clear?", "", "Clear", "Cancel", FireSpec.BAR, Modifier, {}, { closed++ }) {}
                    WindowHints(listOf("A" to "Select", "B" to "Back"))
                } }
            }
        }
        for (menu in listOf(false, true)) {
            rule.runOnIdle { light = menu; closed = 0 }
            rule.waitForIdle()
            val file = java.io.File("build/dimmed.png")
            rule.onRoot().captureRoboImage(file.path)
            val img = javax.imageio.ImageIO.read(file)
            val column = (0 until img.height).map { img.getRGB(6, it) }.toSet()
            org.junit.Assert.assertEquals("one colour from top to bottom", 1, column.size)
            org.junit.Assert.assertTrue("dimmed", column.first() and 255 < 250)
            rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(20f, height - 20f)) }; rule.waitForIdle()
            org.junit.Assert.assertEquals("beside a hint", 0, closed)
            rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(20f, height / 2f)) }; rule.waitForIdle()
            org.junit.Assert.assertEquals("on the dimmed page", 1, closed)
        }
    }

    /** A long list begins 12 from the top, over the time; where a camera is, 12 below it. A short one, and every other window, stays where it was. */
    @Test @Config(qualifiers = PHONE) fun listsOverTheTime() {
        var camera by mutableStateOf(0.dp)
        var many by mutableStateOf(true)
        rule.setContent {
            val look = Look(palette(ThemeMode.DARK, 0), false)
            androidx.compose.runtime.CompositionLocalProvider(
                LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalCompact provides true, LocalStrip provides 48.dp, LocalCamera provides camera,
            ) { ProvideFire { androidx.compose.runtime.key(many) { HistoryView(if (many) List(40) { Visit("https://example.org/$it", "Page $it", 1) } else emptyList(), { "" }, 0.dp, Modifier, {}, {}, {}, {}) {} } } }
        }
        fun top() = with(rule.density) { rule.waitForIdle(); rule.onNode(hasText("History")).fetchSemanticsNode().boundsInRoot.top.toDp() }
        val free = top()
        org.junit.Assert.assertTrue("$free", free >= 12.dp && free < 12.dp + 30.dp)
        rule.runOnIdle { camera = 40.dp }
        org.junit.Assert.assertEquals("below the camera", (free + 40.dp).value, top().value, 1f)
        rule.runOnIdle { many = false }
        org.junit.Assert.assertTrue("a short one stays in the middle", top() > 200.dp)
    }

    /**
     * A long list that covers any part of the time or the battery hides both while it is open; where it touches neither, both stay. They come back when it closes,
     * and nothing else in the header moves. [covers]: what has to happen in this shape.
     */
    private fun timeUnderLists(covers: Boolean, phone: Boolean = false, square: Boolean = false, camera: androidx.compose.ui.unit.Dp = 0.dp) {
        val windows = listOf<Pair<String, @Composable () -> Unit>>(
            "Bookmarks" to { BookmarkWindow(list = List(30) { Entry.Mark(Bookmark("Page $it", "https://example.org/$it")) }) },
            "History" to { HistoryWindow(List(30) { Visit("https://example.org/$it", "Page $it", 1) }) },
            "Downloads" to { val many = remember { List(30) { i -> Download("file$i.zip", "", mb).apply { state = DState.DONE } } }; Window { bar, hints -> DownloadsView(many, bar, Modifier, {}, { _, _ -> }, {}, hints) {} } },
            // a short one stays in the middle
            "Downloads" to { Window { bar, hints -> DownloadsView(files().take(1), bar, Modifier, {}, { _, _ -> }, {}, hints) {} } },
        )
        var open by mutableStateOf<Int?>(null)
        onlyTop = true
        try {
            rule.setContent {
                val look = Look(palette(ThemeMode.DARK, ORANGE), false)
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalPal provides look.pal, LocalLook provides look, LocalAnim provides false, LocalInputModeManager provides buttons,
                    LocalCompact provides (phone || square), LocalController provides !phone, LocalTouched provides phone, LocalStrip provides if (phone || square) 32.dp else 0.dp, LocalCamera provides camera,
                ) { ProvideFire { FireBackdrop(LocalFire.current) { Box(Modifier.fillMaxSize()) { Behind(false); open?.let { androidx.compose.runtime.key(it) { windows[it].second() } } } } } }
            }
            val said = listOf("16:48", "82%")
            fun at(word: String) = rule.onNode(hasText(word), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            fun header() = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("header") { it.boundsInRoot.bottom < 100 * rule.density.density && it.boundsInRoot.width < 300 * rule.density.density }, useUnmergedTree = true).fetchSemanticsNodes().associate { it.id to it.boundsInRoot }
            fun picture(): java.awt.image.BufferedImage { rule.waitForIdle(); val f = java.io.File("build/time.png"); rule.onRoot().captureRoboImage(f.path); return javax.imageio.ImageIO.read(f) }
            fun both(what: String) { val img = picture(); for (w in said) org.junit.Assert.assertEquals("$what: $w", true, drawnAt(img, at(w), null)) }
            both("nothing open")
            val before = header()
            windows.forEachIndexed { i, (name, _) ->
                rule.runOnIdle { open = i }
                val img = picture()
                val card = rule.onNode(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.PaneTitle, name)).fetchSemanticsNode().boundsInRoot
                val touches = said.any { at(it).overlaps(card) }
                val what = "$name $i, card $card, time ${at("16:48")}, battery ${at("82%")}"
                org.junit.Assert.assertEquals(what, covers && i < 3, touches)
                for (w in said) drawnAt(img, at(w), card)?.let { org.junit.Assert.assertEquals("$w with $what", !touches, it) }
                val now = header()
                for ((id, was) in before) now[id]?.let { org.junit.Assert.assertEquals("moved with $what", was, it) }
                rule.runOnIdle { open = null }
                both("after $name $i")
            }
        } finally { onlyTop = false; windowOpen = false }
    }
    @Test @Config(qualifiers = G2) fun timeUnderLists830() = timeUnderLists(true)
    @Test fun timeUnderLists1280() = timeUnderLists(false)
    @Test @Config(qualifiers = SQUARE) fun timeUnderLists43() = timeUnderLists(true, square = true)
    @Test @Config(qualifiers = ONE_TO_ONE) fun timeUnderLists11() = timeUnderLists(true, square = true)
    /** A camera keeps the list below the strip; a phone without one has the list over it. */
    @Test @Config(qualifiers = PHONE) fun timeUnderListsUpright() = timeUnderLists(false, phone = true, camera = 32.dp)
    @Test @Config(qualifiers = PHONE) fun timeUnderListsNoCamera() = timeUnderLists(true, phone = true)
    @Test @Config(qualifiers = SIDEWAYS) fun timeUnderListsSideways() = timeUnderLists(false)

    /** The glass gets only the part of the page that is seen between the bars. */
    @Test fun seenPartOfAPage() {
        val b = android.graphics.Bitmap.createBitmap(10, 200, android.graphics.Bitmap.Config.ARGB_8888)
        for (y in 0 until 200) for (x in 0 until 10) b.setPixel(x, y, if (y < 40) android.graphics.Color.RED else if (y < 160) android.graphics.Color.GREEN else android.graphics.Color.BLUE)
        // the view is half as large as the picture
        val p = seenPart(b, 20, 60, 100)
        org.junit.Assert.assertEquals(120, p.height)
        org.junit.Assert.assertEquals(setOf(android.graphics.Color.GREEN), (0 until 120).map { p.getPixel(5, it) }.toSet())
        org.junit.Assert.assertEquals("never beyond it", 20, seenPart(b, 90, 60, 100).height)
    }

    /** "See-through menus" is off at first and stands in the backup; a backup that doesn't name it leaves it as it is, like every other setting. */
    // ---- kit gamma ----

    /** "With the cursor" over a web page, with [top] open: the page ends above the bar, which has its ground. [menu]: the page's hints stay, dimmed. */
    private fun cursorWindow(name: String, mode: ThemeMode = ThemeMode.DARK, square: Boolean = false, menu: Boolean = false, top: @Composable () -> Unit) {
        onlyTop = true
        try {
            realScreen(name, mode, square = square) {
                val a = remember { org.robolectric.Robolectric.buildActivity(MainActivity::class.java).get() }
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().background(LocalFire.current.bg)) { Top(); FireWildfireSheet(Modifier.weight(1f).fillMaxWidth(), edge = true) { WikiPage() } }
                    HintsOver(a, true, Modifier.align(androidx.compose.ui.Alignment.BottomCenter), slides = false) { Bottom(if (menu) pageHints else emptyList(), downloads = menu) }
                    top()
                }
            }
        } finally { onlyTop = false; windowOpen = false }
    }
    @Test @Config(qualifiers = G2) fun cursorQuestion() = cursorWindow("real_cursor_question") { Question() }
    @Test @Config(qualifiers = G2) fun cursorQuestionLight() = cursorWindow("real_cursor_question_light", ThemeMode.LIGHT) { Question() }
    @Test @Config(qualifiers = G2) fun cursorBookmarks() = cursorWindow("real_cursor_bookmarks") { BookmarkWindow() }
    @Test @Config(qualifiers = G2) fun cursorMenu() = cursorWindow("real_cursor_menu", menu = true) { MenuPage() }
    @Test @Config(qualifiers = G2) fun cursorLink() = cursorWindow("real_cursor_link") { GlassLink() }
    @Test @Config(qualifiers = SQUARE) fun cursorQuestionSquare() = cursorWindow("real_cursor_question_43", square = true) { Question() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun cursorQuestionOneToOne() = cursorWindow("real_cursor_question_11", square = true) { Question() }
    @Test @Config(qualifiers = PHONE) fun cursorQuestionUpright() = cursorWindow("real_cursor_question_upright", square = true) { Question() }
    @Test @Config(qualifiers = SIDEWAYS) fun cursorQuestionSideways() = cursorWindow("real_cursor_question_sideways") { Question() }

    private val shareNames = listOf("Messages", "Gmail", "Bluetooth", "Nearby Share", "Save to Drive", "Telegram", "Syncthing", "Signal", "Notes", "Photos", "K-9 Mail", "Keep")
    /** Round and square icons of no real app; every fourth a white outline, which takes the colour of the words. */
    private fun shareApps(names: List<String>) = names.mapIndexed { i, n ->
        val outline = i % 4 == 3
        val b = android.graphics.Bitmap.createBitmap(88, 88, android.graphics.Bitmap.Config.ARGB_8888)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = if (outline) -1 else listOf(0xFF2E7D32, 0xFFC62828, 0xFF1565C0, 0, 0xFFEF6C00)[i % 5].toInt().let { if (it == 0) 0xFF6A1B9A.toInt() else it }; if (outline) { style = android.graphics.Paint.Style.STROKE; strokeWidth = 7f } }
        android.graphics.Canvas(b).run { if (i % 2 == 0) drawCircle(44f, 44f, 42f, paint) else drawRoundRect(6f, 6f, 82f, 82f, 20f, 20f, paint) }
        FireShareApp(n, b.asImageBitmap(), outline)
    }
    @Composable
    private fun ShareWindow(names: List<String> = shareNames, title: String = "Super Metroid \u2013 Wikipedia", detail: String = "en.wikipedia.org/wiki/Super_Metroid", picture: Boolean = false) =
        Window { bar, hints -> ShareView(title, detail, null, if (picture) FireIcons.image else FireIcons.globe, remember(names) { shareApps(names) }, bar, Modifier, hints, {}) {} }

    @Test @Config(qualifiers = G2) fun realShare() = realScreen("real_share") { ShareWindow() }
    @Test @Config(qualifiers = G2) fun realShareLight() = realScreen("real_share_light", ThemeMode.LIGHT, focus = { focusOn("Nearby Share") }) { ShareWindow() }
    @Test @Config(qualifiers = G2) fun realShareAmoled() = realScreen("real_share_amoled", ThemeMode.AMOLED) { ShareWindow() }
    @Test @Config(qualifiers = G2) fun realShareEnd() = realScreen("real_share_end", focus = { focusOn(FireShareWords.ANDROID) }) { ShareWindow() }
    @Test @Config(qualifiers = G2) fun realShareOne() = realScreen("real_share_one") { ShareWindow(shareNames.take(1)) }
    @Test @Config(qualifiers = G2) fun realShareForty() = realScreen("real_share_forty", focus = { focusOn("App 23") }) { ShareWindow(List(40) { "App $it" }) }
    @Test @Config(qualifiers = G2) fun realShareLong() = realScreen("real_share_long") {
        ShareWindow(listOf("Send to my other handheld over the local network", "Donaudampfschifffahrtsgesellschaft") + shareNames, "A page with a very long name that goes on and on, far beyond what two lines of this window can ever show \u2013 and its end", "example.org/" + "a-long-way/".repeat(12), picture = true)
    }
    @Test fun realShareLarge() = realScreen("real_share_large") { ShareWindow() }
    @Test @Config(qualifiers = SQUARE) fun realShareSquare() = realScreen("real_share_43", square = true) { ShareWindow() }
    @Test @Config(qualifiers = ONE_TO_ONE) fun realShareOneToOne() = realScreen("real_share_11", square = true) { ShareWindow() }
    @Test @Config(qualifiers = PHONE) fun realSharePhone() = realScreen("real_share_phone", phone = true) { ShareWindow() }
    @Test @Config(qualifiers = SIDEWAYS) fun realShareSideways() = realScreen("real_share_sideways") { ShareWindow() }
    @Test @Config(qualifiers = G2) fun glassShare() = seeThrough("real_glass_share") { ShareWindow() }
    @Test @Config(qualifiers = G2) fun glassShareAmoled() = seeThrough("real_glass_share_amoled", ThemeMode.AMOLED) { ShareWindow() }
    @Test @Config(qualifiers = PHONE) fun glassSharePhone() = seeThrough("real_glass_share_phone", phone = true) { ShareWindow() }

    /** Hearth sets "See-through menus": the lock, and what Hearth has. */
    private fun hearthGlass(name: String, mode: ThemeMode = ThemeMode.DARK, on: Int = 1, phone: Boolean = false, square: Boolean = false) = lookOfHearth {
        realScreen(name, mode, phone = phone, square = square, focus = { focusOn("See-through menus") }) {
            AppSettings(SettingsPages.LOOK) { it.matchHearth = true; it.hearthSeeThrough = on; it.hearthLook = HearthLook(palette(mode, ORANGE), mode.name.lowercase(), "Orange").save() }
        }
    }
    @Test @Config(qualifiers = G2) fun hearthGlassOn() = hearthGlass("real_see_through_hearth")
    @Test @Config(qualifiers = G2) fun hearthGlassOff() = hearthGlass("real_see_through_hearth_off", on = 0)
    @Test @Config(qualifiers = G2) fun hearthGlassAmoled() = hearthGlass("real_see_through_hearth_amoled", ThemeMode.AMOLED)
    @Test @Config(qualifiers = SQUARE) fun hearthGlassSquare() = hearthGlass("real_see_through_hearth_43", square = true)
    @Test @Config(qualifiers = ONE_TO_ONE) fun hearthGlassOneToOne() = hearthGlass("real_see_through_hearth_11", square = true)
    @Test @Config(qualifiers = PHONE) fun hearthGlassPhone() = hearthGlass("real_see_through_hearth_phone", on = 0, phone = true)
    @Test @Config(qualifiers = SIDEWAYS) fun hearthGlassSideways() = hearthGlass("real_see_through_hearth_sideways")

    /** Hearth's "See-through menus" counts only while Match Hearth is on and Hearth sends it. The own choice stays, also in a backup, which holds neither Hearth's nor the app used last. */
    @Test fun whoseGlass() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val p = Prefs(app)
        p.seeThrough = true; p.matchHearth = true
        val before = Backup.json(app, p)
        for ((hearth, want) in listOf(-1 to true, 0 to false, 1 to true)) { p.hearthSeeThrough = hearth; org.junit.Assert.assertEquals("$hearth", want, p.glass) }
        p.hearthSeeThrough = 0; p.shareLast = "com.example/com.example.Send"
        org.junit.Assert.assertEquals("the backup", before, Backup.json(app, p))
        org.junit.Assert.assertTrue("the own choice", p.seeThrough)
        p.matchHearth = false
        org.junit.Assert.assertTrue("matching ended", p.glass)
        p.matchHearth = true; p.seeThrough = false; p.hearthSeeThrough = 1
        org.junit.Assert.assertTrue("Hearth's, the own one is off", p.glass)
        Backup.restore(app, p, before)
        org.junit.Assert.assertTrue("restored", p.seeThrough); org.junit.Assert.assertEquals("stays on the device", "com.example/com.example.Send", p.shareLast)
    }

    @Test fun seeThroughInTheBackup() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val p = Prefs(app)
        org.junit.Assert.assertFalse(p.seeThrough)
        val old = Backup.json(app, p)
        p.seeThrough = true
        val new = Backup.json(app, p)
        Backup.restore(app, p, old)
        org.junit.Assert.assertTrue("not named", p.seeThrough)
        p.seeThrough = false
        Backup.restore(app, p, new)
        org.junit.Assert.assertTrue("named", p.seeThrough)
    }
}
