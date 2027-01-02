package app.hearth.wildfire

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.WildfireSettingsCards

/** The pages of Settings, one card each: Wildfire's own three, then the three every app has. */
object SettingsPages {
    const val PRIVACY = 0
    const val SITES = 1
    const val HEARTH = 2
    const val LOOK = 3
    const val CONTROLS = 4
    const val SYSTEM = 5
    val cards = WildfireSettingsCards + FireSettingsBottomRow
    val own = WildfireSettingsCards.size
}

/** From this width the "About this setting" panel stands beside a page, at Hearth's width. */
private val ABOUT_FROM = 800.dp
private val ABOUT_WIDTH = 244.dp

/**
 * Settings, as in Hearth: the cards first; A opens one, B goes back to them. L1 and R1 switch between the pages and go round.
 * [status] and [phoneStatus] are the clock and battery, [version] is Wildfire's: the pictures pass fixed ones.
 */
@Composable
fun SettingsScreen(
    a: MainActivity, version: String = BuildConfig.VERSION_NAME, phoneStatus: @Composable () -> Unit = { PhoneStatus() }, status: @Composable () -> Unit = { StatusBar() },
) {
    val fire = LocalFire.current
    val compact = LocalCompact.current
    val touch = compact && !LocalController.current
    val page = a.settingsPage.coerceIn(0, SettingsPages.cards.lastIndex)
    val trap = rememberTrap(hold = true) { a.dialog == null && a.overlay == Overlay.SETTINGS }
    // held upright the time and battery stand in the strip beside the camera, on every other screen, 4:3 and square too, in the header
    val strip = heldUpright()
    val right: @Composable () -> Unit = { if (!strip) status() }
    FireBackdrop(fire, Modifier.then(trap).solid()) {
        // where the focus waits while one page is swapped for another, so it does not jump to the back button on the way
        Box(Modifier.size(1.dp).focusRequester(a.settingsPark).focusProperties { canFocus = a.settingsParked }.focusable())
        Column(Modifier.fillMaxSize()) {
            if (strip) phoneStatus()
            Box(Modifier.weight(1f)) {
                if (a.settingsDetail) key(page) { SettingsDetail(a, page, version, touch, right) } else SettingsHome(a, page, touch, right)
            }
        }
    }
}

/** The hints as the kit's bar takes them; a phone used by touch has none, and so no bar (`bar = false`). Behind an open window there are none. A tap on L1 goes to the page before, on R1 to the next. */
@Composable
private fun settingsHints(a: MainActivity, touch: Boolean, vararg own: Pair<String, String>): List<FireHint> {
    if (touch) return emptyList()
    // those of an open window stand on top of its dimmed layer (WindowHints)
    val shown = if (a.dialog != null) emptyList() else own.toList() + ("L1/R1" to "Page")
    return fireHints(shown).map { h -> if ((h.onClick as? HintButton)?.role == "R1") h.copy(onFirst = { a.turnSettings(-1) }, onClick = { a.turnSettings(1) }) else h }
}

@Composable
private fun SettingsHome(a: MainActivity, page: Int, touch: Boolean, status: @Composable () -> Unit) {
    val focus = remember { SettingsPages.cards.map { FocusRequester() } }
    val back = rememberFocusItem({ a.settingsBack() })
    val cards = SettingsPages.cards.indices.map { i -> rememberFocusItem({ a.openSettingsPage(i) }, focus[i]) }
    LaunchedEffect(Unit) { focus[page].startHere(); a.settingsParked = false }
    val badge = if (Updater.available != null) "Update" else null
    FireSettingsHome(
        FireApp.Wildfire, "Wildfire", WildfireSettingsCards, LocalFire.current, cards.indexOfFirst { it.focused }, animate = LocalAnim.current,
        headerRight = status, hints = settingsHints(a, touch, "A" to "Open", "B" to "Back"), cardModifier = { cards[it].modifier },
        onBack = { a.settingsBack() }, backFocused = back.focused, backModifier = back.modifier,
        bar = !touch,
        shared = FireSettingsBottomRow.mapIndexed { i, c -> if (i == FireSettingsBottomRow.lastIndex) c.copy(badge = badge) else c },
    )
}

/** A finger on a row that Hearth sets; A does nothing there, and has no hint. */
internal val HEARTH_SETS: () -> Unit = { MainActivity.instance?.toast("Hearth sets this. See Settings, Hearth") }

/** What the page's rows share: where the first one gets the focus, the list, and what the focused one says and does. */
internal class SettingRows(val first: FocusRequester, val list: ScrollState) {
    var about by mutableStateOf<Pair<String, String>?>(null)
    /** The theme whose row has the focus, if it can be chosen here: its preview stands in place of "About this setting". */
    var theme by mutableStateOf<FireTheme?>(null)
        private set
    /** A does something on the focused row. */
    var works by mutableStateOf(true)

    /** The row [title] has the focus. */
    fun on(title: String, text: String, works: Boolean, theme: FireTheme? = null) {
        // the one title wider than the panel: it breaks there as it always has, and the kit, which only breaks at spaces, knows it fits
        about = title.replace("Picture-in-picture", "Picture-in-\npicture") to text
        this.works = works
        this.theme = theme
    }
}

internal val LocalSettingRows = compositionLocalOf<SettingRows> { error("Only on a page of Settings") }

@Composable
private fun SettingsDetail(a: MainActivity, page: Int, version: String, touch: Boolean, status: @Composable () -> Unit) {
    val fire = LocalFire.current
    val card = SettingsPages.cards[page]
    val list = rememberScrollState()
    val rows = remember { SettingRows(FocusRequester(), list) }
    val back = rememberFocusItem({ a.settingsBack() }, onFocus = { rows.works = true })
    // a page opens with the focus on its first row
    LaunchedEffect(Unit) { rows.first.startHere(); a.settingsParked = false }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= ABOUT_FROM
        FireSettingsPage(
            FireApp.Wildfire, "Wildfire", card.title, fireSettingsTabs(WildfireSettingsCards), fireSettingsTabIndex(page, SettingsPages.own), fire,
            side = if (LocalCompact.current) 16.dp else 28.dp, animate = LocalAnim.current, headerRight = status,
            hints = if (rows.works) settingsHints(a, touch, "A" to "Select", "B" to "Back") else settingsHints(a, touch, "B" to "Back"),
            tabModifier = { tab ->
                // the line between the tabs counts as one
                if (tab == SettingsPages.own) Modifier else {
                    val i = if (tab < SettingsPages.own) tab else tab - 1
                    Modifier.pointerInput(i) { detectTapGestures { a.showSettingsPage(i) } }
                }
            },
            onBack = { a.settingsBack() }, backFocused = back.focused, backModifier = back.modifier, listState = list,
            bar = !touch, keys = !touch, onL1 = { a.turnSettings(-1) }, onR1 = { a.turnSettings(1) },
            about = if (wide) ({
                val theme = rows.theme
                if (theme != null) FireThemePanel(FireApp.Wildfire, theme, accentColors[a.prefs.accent.coerceIn(0, accentColors.lastIndex)], fire, width = ABOUT_WIDTH)
                else FireAboutPanel(rows.about?.first ?: card.title, rows.about?.second ?: card.sub, fire, Modifier.width(ABOUT_WIDTH))
            }) else null,
        ) {
            CompositionLocalProvider(LocalSettingRows provides rows) { SettingsPage(a, page, version) }
        }
    }
}

/**
 * One setting, the kit's row. [sub] is its line, [about] what the panel beside the page says, in full. [on] a switch, [value] what
 * it is set to, [bar] a value on a bar, [opens] the arrow. [locked] says why it can't be changed here: greyed, still a focus stop,
 * and A does nothing; [hearth]: because Hearth sets it, so it has the small lock. [acts] false: a row only to read. [first] and [last] scroll the list to its ends.
 * [download]: what the row stands for is being downloaded. [theme]: the theme this row chooses, for its preview. [keepsSub]: its line stays while it is locked, because [value] says why.
 */
@Composable
internal fun Setting(
    title: String, sub: String? = null, about: String? = null, value: String? = null, on: Boolean? = null, opens: Boolean = false, ember: Boolean? = null,
    bar: Int? = null, locked: String? = null, hearth: Boolean = false, acts: Boolean = true, first: Boolean = false, last: Boolean = false, download: FireDownload? = null, theme: FireTheme? = null, keepsSub: Boolean = false, onClick: () -> Unit = {},
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val rows = LocalSettingRows.current
    val works = locked == null && acts
    val item = rememberFocusItem(onClick, if (first) rows.first else null, enabled = works)
    val text = about ?: sub.orEmpty()
    LaunchedEffect(item.focused, title, text, works, theme) { if (item.focused) rows.on(title, text, works, theme.takeIf { works }) }
    FireScrollEnds(item.focused, first, last, rows.list, anim)
    FireSettingRow(title, fire, item.focused, item.modifier, sub = if (keepsSub) sub else locked ?: sub, ember = ember, animate = anim, locked = locked != null, lock = locked != null && hearth, download = download, onLockedTap = if (hearth) HEARTH_SETS else null) {
        when {
            on != null -> FireSwitch(on, fire, onFocusFill = item.focused)
            bar != null -> FireSettingBar(bar / 100f, if (bar == 0) "Off" else "$bar%", fire, item.focused, anim)
            value != null || opens -> FireSettingValue(value.orEmpty(), fire, item.focused, opens, anim)
        }
    }
}

/** The one row for updates, the kit's: it looks for a new version, says that there is one and shows its download. The page's first row. */
@Composable
private fun UpdateRow(a: MainActivity, version: String) {
    val rows = LocalSettingRows.current
    val update = Updater.state(version)
    val item = rememberFocusItem({
        when {
            // never the window again: the download that runs goes on
            update.download != null -> Updater.stillLoading()?.let { a.toast(it) }
            update.available != null -> { a.dialog = Dlg.Update }
            else -> Updater.check(a.prefs, pressed = true)
        }
    }, rows.first)
    LaunchedEffect(item.focused, update.title, update.about) { if (item.focused) rows.on(update.title, update.about, true) }
    FireScrollEnds(item.focused, true, false, rows.list, LocalAnim.current)
    FireUpdateRow(update, LocalFire.current, item.focused, item.modifier, animate = LocalAnim.current)
}

/**
 * What stands over the accent colours: the name of the one with the focus ([focused], -1 for none), else of the chosen one. While Hearth
 * sets the colour ([locked]) it says that instead, whichever has the focus.
 */
internal fun accentHeading(focused: Int, chosen: Int, locked: Boolean): String {
    val name = accentNames.getOrNull(if (focused >= 0) focused else chosen)
    val says = if (locked) "Set in Hearth" else if (name == "Flare") "Flare, with grey surfaces" else name
    return "Accent colour" + (says?.let { "  \u00B7  $it" } ?: "")
}

/** The accent colours with their heading, the same in Settings and in the setup, at most six in a row. [edge]: both begin where the words of the setup's step do. */
@Composable
internal fun AccentColours(chosen: Int, locked: Boolean, edge: Boolean = false, onChoose: (Int) -> Unit) {
    var focused by remember { mutableIntStateOf(-1) }
    val heading = accentHeading(focused, chosen, locked)
    if (edge) BasicText(heading.uppercase(), Modifier.padding(top = 14.dp, bottom = 4.dp), style = fireCaps(LocalFire.current.sub), maxLines = 1)
    else Group(heading, lock = locked)
    Swatches(chosen, locked, if (edge) -SWATCH_ROOM else 12.dp, { focused = it }, onChoose)
}

/** How many accent colours stand in a row at most, in every app. */
private const val SWATCHES = 6

/** The room round a colour for its focus. */
private val SWATCH_ROOM = 7.dp

/** The accent colours as round swatches, as in Hearth; the chosen one has the check mark. As many in a row as fit, [SWATCHES] at most. [onFocus]: which has the focus, -1 for none. */
@Composable
private fun Swatches(chosen: Int, locked: Boolean, side: Dp, onFocus: (Int) -> Unit, onChoose: (Int) -> Unit) {
    val p = LocalPal.current
    val rows = LocalSettingRows.current
    val about = if (locked) "Hearth sets the accent colour. Turn off Match Hearth on the Hearth page to choose it here."
    else "Tints the glow of the focused item, the embers and the main buttons. The whole look follows it."
    var inside by remember { mutableStateOf(false) }
    // locked: greyed as a row is, at full strength while one of them has the focus; the lock stands beside the heading
    BoxWithConstraints((if (side < 0.dp) Modifier.offset(x = side) else Modifier.padding(horizontal = side)).padding(vertical = 2.dp).onFocusChanged { inside = it.hasFocus; if (!it.hasFocus) onFocus(-1) }.then(if (locked && !inside) Modifier.graphicsLayer { alpha = FireSpec.LOCKED_ALPHA } else Modifier)) {
        val each = ((maxWidth + 8.dp) / 60.dp).toInt().coerceIn(1, SWATCHES)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            accentColors.indices.chunked(each).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { i ->
                        FocusBox({ onChoose(i) }, shape = CircleShape, enabled = !locked, onLocked = if (locked) HEARTH_SETS else null, onFocus = { onFocus(i); rows.on("Accent colour", about, !locked) }) {
                            Box(Modifier.padding(7.dp).size(38.dp).clip(CircleShape).background(accentColors[i]).semantics { contentDescription = accentNames[i] + if (i == chosen) ", chosen" else "" }, contentAlignment = Alignment.Center) {
                                if (i == chosen) FireIcon(FireIcons.check, p.onAccent, size = 20.dp, stroke = 3f)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Group(label: String, lock: Boolean = false) = FireSettingGroup(label, LocalFire.current, lock)

/** A line of text between the rows. */
@Composable
internal fun SettingNote(text: String) = BasicText(text, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), style = fireText(FireType.SMALL, LocalFire.current.sub))

private fun MainActivity.changed() = updateLook()

@Composable
private fun SettingsPage(a: MainActivity, page: Int, version: String) {
    when (page) {
        SettingsPages.PRIVACY -> PrivacyPage(a)
        SettingsPages.SITES -> SitesPage(a)
        SettingsPages.HEARTH -> HearthPage(a)
        SettingsPages.LOOK -> LookPage(a)
        SettingsPages.CONTROLS -> ControlsPage(a)
        else -> SystemPage(a, version)
    }
}

private fun MainActivity.pick(title: String, options: List<String>, current: Int, set: (Int) -> Unit) {
    dialog = Dlg.Pick(title, options, current) { set(it); changed() }
}

@Composable
private fun PrivacyPage(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    Group("Search")
    val engine = searchNames[s.search.coerceIn(0, searchNames.lastIndex)]
    Setting("Search engine", "For what you type that is not an address", "Used when what you type is not an address.", engine, opens = true, first = true) {
        a.pick("Search engine", searchNames, s.search) { s.search = it }
    }
    val hasSuggest = suggestUrls.getOrNull(s.search) != null
    Setting(
        "Search suggestions", "From $engine while you type", if (hasSuggest) "Asks $engine for suggestions while you type. Never in private tabs." else "$engine has no suggestions.",
        on = s.suggestions && hasSuggest, locked = if (hasSuggest) null else "$engine has none",
    ) { s.suggestions = !s.suggestions; a.changed() }
    Group("Privacy")
    // never the text of the error itself
    val failed = Engine.adBlockError != null
    val ready = !failed && Engine.adBlocker != null
    Setting(
        "Ad blocker", if (ready) "uBlock Origin ${Engine.adBlockVersion ?: ""}, built in" else "uBlock Origin, starting\u2026",
        if (failed) "uBlock Origin, the built-in ad blocker, could not start. Close Wildfire and open it again to try once more."
        else "uBlock Origin blocks ads and trackers on every site. Looks for a newer version once a day.",
        on = s.adBlock && !failed, ember = if (failed) false else if (ready) s.adBlock else null, locked = if (failed) "uBlock Origin could not start" else null,
    ) { s.adBlock = !s.adBlock; Engine.setAdBlock(s.adBlock); a.changed() }
    if (ready) Setting("Look for a newer uBlock Origin", "Its filter lists update themselves") {
        a.toast("Looking\u2026"); Engine.checkAdBlockUpdate(s, force = true) { text, ok -> a.toast(text, ok, later = true); a.changed() }
    }
    Setting(
        "Tracking protection", "Against trackers and fingerprinting", "Firefox's own protection. Standard helps when a site breaks with Strict.",
        protectionNames[s.protection.coerceIn(0, 1)], opens = true,
    ) { a.pick("Tracking protection", protectionNames, s.protection) { s.protection = it; Engine.applyProtection(s) } }
    Group("Passwords")
    Setting("Save passwords", "Encrypted, on this device only", "Offers to keep a password after you sign in, and fills it in next time. Encrypted, on this device only.", on = s.savePasswords) {
        s.savePasswords = !s.savePasswords; Engine.applyLook(s); a.changed()
    }
    Setting("Saved passwords", "${Passwords.items.size} saved", "Copy or remove the passwords Wildfire keeps.", opens = true) { a.dialog = Dlg.Passwords }
    Group("Data")
    Setting("History", "${History.items.size} pages", "The pages you visited.", opens = true) { a.dialog = Dlg.History }
    Setting("Clear data on exit", "Cookies, cache, history and tabs", "Cookies, site data, cache, history and open tabs when Wildfire closes.", on = s.clearOnExit) {
        s.clearOnExit = !s.clearOnExit; a.changed()
    }
    Setting("Clear browsing data now", "You are signed out of every site", "Cookies, site data, cache and history of every site. Asks you first.", last = true) {
        a.dialog = Dlg.Confirm("Clear browsing data?", "Cookies, site data, cache and history of every site. You are signed out of every site.", "Clear", danger = true) {
            Engine.clearData(); History.clear(); a.toast("Browsing data cleared", ok = true)
        }
    }
}

@Composable
private fun SitesPage(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    val desktop = s.hostSet(s.desktopHosts).sorted()
    val pad = s.hostSet(s.padHosts).sorted()
    Group("Links and videos")
    Setting(
        "Homepage", "For new tabs, and when no tab is open", "The page a new tab opens. Private tabs always open Wildfire's start page.",
        if (s.homepage.isEmpty()) "Start page" else host(s.homepage).ifEmpty { s.homepage }, opens = true, first = true,
    ) { a.pickHomepage() }
    Setting("Open in apps", "In the quick menu, when a page has an app", "Offers the app of a page, such as a video app, in the quick menu.", on = s.openInApps) { s.openInApps = !s.openInApps; a.changed() }
    Setting("Picture-in-picture", "A video goes on in a small window", "A video in full screen goes on in a small window when you leave Wildfire.", on = s.pip) { s.pip = !s.pip; a.changed() }
    Group("Downloads")
    val card = Downloads.sdCard(a) != null
    Setting(
        "Download folder", "For new downloads", "On the internal storage or the SD card. Files you already have stay where they are.",
        downloadFolders[if (card && s.downloadsOnCard) 1 else 0], opens = card, locked = if (card) null else "No SD card found",
    ) { a.pick("Download folder", downloadFolders, if (s.downloadsOnCard) 1 else 0) { s.downloadsOnCard = it == 1; a.changed() } }
    Group("Pages")
    Setting("Prefer dark sites", "Where a site has a dark design", "Asks sites for their dark design, where they have one.", on = s.darkSites) {
        s.darkSites = !s.darkSites; Engine.applyLook(s); a.changed()
    }
    Setting("Text size", "Of every page", "Of every page. Also in the quick menu.", "${s.textSize}%", opens = true) {
        a.pick("Text size", textSizes.map { "$it%" }, textSizes.indexOf(s.textSize)) { a.setTextSize(textSizes[it]) }
    }
    Setting(
        "Zoom on every site", "Also where a site turns it off", "Lets L2, R2 and pinching zoom sites that turn zooming off.", on = s.zoomEverywhere, last = desktop.isEmpty() && pad.isEmpty(),
    ) { s.zoomEverywhere = !s.zoomEverywhere; Engine.applyLook(s); a.changed() }
    Group("Saved for sites")
    if (desktop.isEmpty() && pad.isEmpty()) SettingNote("Desktop site and Controller to the page are remembered for each site. They show up here.")
    desktop.forEachIndexed { i, h ->
        key("desktop", h) {
            Setting(h, "Desktop site \u00B7 press to forget", "This site is shown as on a computer. Press to forget it.", "On", last = pad.isEmpty() && i == desktop.lastIndex) { s.setDesktop(h, false); a.changed() }
        }
    }
    pad.forEachIndexed { i, h ->
        key("pad", h) {
            Setting(h, "Controller to the page \u00B7 press to forget", "This site gets the whole controller. Press to forget it.", "On", last = i == pad.lastIndex) { s.setPad(h, false); a.changed() }
        }
    }
}

@Composable
private fun HearthPage(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    val found = HearthTheme.status == HearthTheme.Status.FOUND
    val without = when (HearthTheme.status) {
        HearthTheme.Status.FOUND -> null
        HearthTheme.Status.MISSING -> if (HearthTheme.installed) "Needs Hearth 0.2.0 or newer" else "Needs Hearth"
        HearthTheme.Status.UNKNOWN -> "Looking for Hearth\u2026"
    }
    Group("Hearth")
    Setting(
        "Match Hearth", "Theme, accent colour and sound volume", "Uses Hearth's theme, accent colour, see-through menus and sound volume. They can't be changed in Wildfire then.", on = s.matchHearth && found,
        locked = without, first = true,
    ) { s.matchHearth = !s.matchHearth; a.changed() }
    Setting(
        "Use Hearth's button layout", "Which button confirms", "Uses Hearth's button layout: which button confirms and which one goes back.", on = s.hearthLayout && found,
        locked = without, last = true,
    ) { s.hearthLayout = !s.hearthLayout; a.changed() }
}

@Composable
private fun LookPage(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    val locked = s.matchHearth && HearthTheme.status == HearthTheme.Status.FOUND
    // while Hearth sets the look, the embers and the name show Hearth's choice
    val hearth = if (locked) HearthLook.load(s.hearthLook) else null
    val theme = if (hearth != null) listOf("light", "dark", "amoled").indexOf(hearth.mode).let { if (it < 0) 3 else it } else s.themeIndex
    val accent = if (hearth != null) accentNames.indexOf(hearth.accentName) else s.accent
    Group("Theme")
    themeNames.forEachIndexed { i, t ->
        Setting(
            t, themeSubs[i], if (locked) "Hearth sets the theme. Turn off Match Hearth on the Hearth page to choose it here." else null, ember = theme == i,
            locked = if (locked) "Set in Hearth" else null, hearth = true, first = i == 0, theme = FireTheme.entries[i],
        ) { s.themeIndex = i; a.changed() }
    }
    val amoled = LocalFire.current.mode == FireMode.Amoled
    val hearthGlass = s.hearthGlass
    Setting(
        FireSettingWords.SEE_THROUGH, if (amoled) FireSettingWords.SEE_THROUGH_AMOLED else FireSettingWords.SEE_THROUGH_SUB,
        if (hearthGlass != null) "Hearth sets it. Turn off Match Hearth on the Hearth page to choose it here." else FireSettingWords.SEE_THROUGH_ABOUT,
        value = hearthGlass?.let { (if (it) "On" else "Off") + " \u00B7 Set in Hearth" }, on = if (hearthGlass == null) s.seeThrough else null,
        locked = if (hearthGlass != null) "Set in Hearth" else null, hearth = true, keepsSub = true,
    ) { s.seeThrough = !s.seeThrough; a.changed() }
    AccentColours(accent, locked) { s.accent = it; a.changed() }
    Group("Screen")
    Setting("Hide bars while scrolling", "The page gets the whole screen", "Scroll down and they go, up and they are back. R3 held hides them until held again.", on = s.hideBars) {
        s.hideBars = !s.hideBars; a.barsHidden = false; a.changed()
    }
    Setting(
        "Button hints", "The row of buttons at the bottom", "Shows what the buttons do. On web pages they can stay hidden until you move the cursor. Menus always show them.",
        hintNames[s.hintMode.coerceIn(0, hintNames.lastIndex)], opens = true,
    ) { a.dialog = Dlg.Pick("Button hints", hintNames, s.hintMode, hintSubs) { s.hintMode = it; a.changed() } }
    Group("Sound and feel")
    Setting(FireSettingWords.SOUNDS, FireSettingWords.SOUNDS_SUB, "Short, soft sounds when you move, select or go back. The volume keys change them.", on = s.sounds) { s.sounds = !s.sounds; a.changed() }
    val hearthVolume = Sounds.hearthVolume(s)
    Setting(
        FireSettingWords.VOLUME, FireSettingWords.VOLUME_SUB,
        if (hearthVolume != null) "Hearth sets the sound volume. Turn off Match Hearth on the Hearth page to choose it here." else "How loud Wildfire's own sounds are next to videos and games.",
        bar = hearthVolume ?: s.soundVolume, locked = if (hearthVolume != null) "Set in Hearth" else null, hearth = true,
    ) {
        a.dialog = Dlg.Slider("Sound volume", s.soundVolume, { v -> Sounds.volume = (v ?: s.soundVolume) / 100f }) { v -> s.soundVolume = v; a.changed() }
    }
    Setting(FireSettingWords.VIBRATION, FireSettingWords.VIBRATION_SUB, "A short tick when the focus moves, on the phone and on a controller with rumble.", on = s.haptics) { s.haptics = !s.haptics; a.changed() }
    Setting(FireSettingWords.ANIMATIONS, FireSettingWords.ANIMATIONS_SUB, "The splash, the focused item that grows, and all that moves. Off, changes are instant.", on = s.animations, last = true) { s.animations = !s.animations; a.changed() }
}

@Composable
private fun ControlsPage(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    Group("Buttons")
    Setting(
        "Controller", "Shows button hints or touch buttons",
        "For narrow screens. A wide one always has the hints, unless Button hints in Look and sound hides them.",
        layoutNames[s.layoutMode.coerceIn(0, 2)], opens = true, first = true,
    ) { a.pick("Controller", layoutNames, s.layoutMode) { s.layoutMode = it; a.updateController() } }
    val fromHearth = s.hearthLayout && HearthTheme.status == HearthTheme.Status.FOUND
    val by = "Hearth sets it. On the page Hearth, turn off Use Hearth's button layout."
    val lock = if (fromHearth) "Set in Hearth" else null
    Setting(
        FireSettingWords.LAYOUT, FireSettingWords.LAYOUT_SUB, if (fromHearth) by else "Which button confirms. If the wrong one does, switch this or use Learn the confirm button.",
        a.look.letters.value, opens = !fromHearth, locked = lock, hearth = true,
    ) { a.pick("Button layout", buttonLayoutNames, letterNames.indexOf(a.look.confirmLetter)) { s.confirmWith(letterNames[it]) } }
    Setting(
        FireSettingWords.LEARN, FireSettingWords.LEARN_SUB, if (fromHearth) by else "Press here, then press the button you use to confirm.",
        opens = !fromHearth, locked = lock, hearth = true,
    ) { a.dialog = Dlg.LearnConfirm }
    // what is printed on the button only the player can see: until somebody said so, there is no answer to show
    // Hearth's player may not have said it either: then it is asked here, also while Hearth sets the button
    val hearthSays = fromHearth && s.hearthLetter.isNotEmpty()
    val known = s.letterPrint.isNotEmpty() || hearthSays
    Setting(
        FireSettingWords.LETTER, FireSettingWords.LETTER_SUB, if (hearthSays) by else "The letter printed on the button that confirms. The hints show it.",
        if (known) a.look.confirmLetter else "Not set", opens = !hearthSays, locked = if (hearthSays) lock else null, hearth = true,
    ) { a.askLetter() }
    val ember = a.hasEmber()
    Group("Pointer")
    Setting("D-pad cursor", "Hold L1 or R1", "Hold L1 or R1 and the D-pad moves the cursor. Auto turns it on without sticks.", cursorModeNames[s.cursorMode.coerceIn(0, 2)], opens = true) {
        a.pick("D-pad cursor", cursorModeNames, s.cursorMode) { s.cursorMode = it }
    }
    Setting("Cursor speed", "Left stick", "Left stick. How far you tilt it sets the pace.", speedNames[s.cursorSpeed.coerceIn(0, 2)], opens = true) {
        a.pick("Cursor speed", speedNames, s.cursorSpeed) { s.cursorSpeed = it }
    }
    Setting("Scroll speed", "Right stick", "Right stick. How far you tilt it sets the pace. Held all the way, it gets faster and faster.", speedNames[s.scrollSpeed.coerceIn(0, 2)], opens = true, last = ember) {
        a.pick("Scroll speed", speedNames, s.scrollSpeed) { s.scrollSpeed = it }
    }
    if (!ember) {
        Group("Keyboard")
        Setting("Get Ember", "The controller keyboard in the same design", "Opens the page of Ember, a keyboard for controllers. The row goes once it is installed.", opens = true, last = true) { a.openUrlInNewTab(EMBER_PAGE) }
    }
}

@Composable
private fun SystemPage(a: MainActivity, version: String) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    Group("Updates")
    UpdateRow(a, version)
    Setting(FireUpdateWords.AUTOMATIC, FireUpdateWords.AUTOMATIC_SUB, "Looks for a newer version on GitHub when Wildfire opens or comes back, at most once a day. Nothing is installed without asking.", on = s.checkUpdates) {
        s.checkUpdates = !s.checkUpdates; if (s.checkUpdates) Updater.check(s, pressed = true); a.changed()
    }
    Setting(FireUpdateWords.TEST_VERSIONS, FireUpdateWords.TEST_VERSIONS_SUB, "Also offers versions that are still being tested.", on = s.preReleases) {
        s.preReleases = !s.preReleases
        // looks again at once; with the daily look off, what was found before is only forgotten
        if (s.checkUpdates) Updater.check(s, pressed = true) else Updater.forget(s)
        a.changed()
    }
    Setting(FireSettingWords.CHANGED, FireSettingWords.CHANGED_SUB, "What is new in the version you have. Works without the internet.", opens = true) { a.dialog = Dlg.Changes }
    Group("Backup")
    Setting("Back up now", "To ${Backup.FOLDER}", "Bookmarks, folders and settings. Saved passwords stay on this device.") { a.backupNow() }
    Setting(
        "Weekly backup", "Keeps the newest ten", "If something changed, and before every update. Back up now counts too. Older ones are deleted.",
        on = s.weeklyBackup,
    ) { s.weeklyBackup = !s.weeklyBackup; a.changed() }
    Setting("Restore", "Pick a backup file", "Picks a backup file. Its bookmarks are added, its settings replace these.", opens = true) { a.restoreBackup() }
    Group("Access")
    val access = Notifs.hasAccess(a)
    Setting(
        "Notification access", if (access) "Your notifications in the quick menu" else IN_ANDROID, "In the quick menu. Greyed out? First allow restricted settings in the app info.",
        if (access) ALLOWED else NOT_ALLOWED, opens = true, ember = access,
    ) { if (Notifs.hasAccess(a)) a.startSafe(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) else a.dialog = Dlg.Access }
    // what a website or the quick menu asks for has its row once Android was asked; the setup names the other two
    Ask.entries.sortedBy { it != Ask.BROWSER }.filter { it == Ask.BROWSER || it == Ask.NOTES || it.key in s.asked }.forEach { w ->
        key(w) {
            val on = a.allowed(w)
            val no = a.refused(w)
            Setting(w.label, if (no) IN_ANDROID else w.sub, w.about, // the default browser is a choice, no permission
                if (w == Ask.BROWSER) (if (on) "On" else "Off") else if (on) ALLOWED else NOT_ALLOWED, opens = true, ember = on) { a.askFor(w) }
        }
    }
    Group("Help")
    Setting("Show the tour", about = "Shows what the buttons do, step by step.", opens = true) { a.startTour() }
    Setting(FireSettingWords.SETUP, FireSettingWords.SETUP_SUB, "Goes through the first steps once more. Your settings stay as they are.", opens = true) { a.startSetup() }
    Setting("Diagnostic line", "Shows each button press", "Shows each button press at the bottom of the screen, and where it went. Helps to find controller problems.", on = s.diag) { s.diag = !s.diag; a.changed() }
    Group("About")
    Setting(FireAboutWords.about(FireApp.Wildfire), FireAboutWords.version(version), "What Wildfire is, whose it is and what it is based on.", opens = true) { a.dialog = Dlg.About }
    Setting(FireAboutWords.SOURCE, SOURCE, "Opens Wildfire's page on GitHub.", opens = true) { a.openUrlInNewTab("https://$SOURCE") }
    Setting(FireAboutWords.LICENCES, FireAboutWords.LICENCES_SUB, "Every part of Wildfire with its owner and the full text of its licence.", opens = true) { a.dialog = Dlg.Licences() }
    Setting("Engine", "Firefox (GeckoView)", "The version of Firefox's engine inside Wildfire.", BuildConfig.GECKO_VERSION.substringBefore('.'), acts = false, last = true)
}

/** Wildfire's start page, the page that is open, or an address to type. */
private fun MainActivity.pickHomepage() {
    val s = prefs
    val open = browser.tab?.takeIf { !it.private && !it.isStart }?.url
    val own = s.homepage.isNotEmpty() && s.homepage != open
    val options = listOfNotNull(
        Triple("Wildfire's start page", "Your bookmarks") { s.homepage = ""; changed() },
        open?.let { Triple("The open page", host(it).ifEmpty { it }) { s.homepage = it; changed() } },
        Triple("Type an address", if (own) host(s.homepage).ifEmpty { s.homepage } else null) {
            dialog = Dlg.TextEntry("Homepage", s.homepage) { typed ->
                val url = toUrl(typed, s)
                // words would be searched for: that is no page to start with
                if (url.isEmpty() || url == s.searchUrl(typed.trim())) toast("That is not an address", ok = false) else { s.homepage = url; changed() }
            }
        },
    )
    val chosen = if (s.homepage.isEmpty()) 0 else if (own) options.lastIndex else 1
    dialog = Dlg.Pick("Homepage", options.map { it.first }, chosen, options.map { it.second }) { options[it].third() }
}

/** What a row of "Access" says. */
private const val ALLOWED = "Allowed"
private const val NOT_ALLOWED = "Not allowed"
private const val IN_ANDROID = "Allow in Android settings"

private const val SOURCE = "github.com/robsretroroom/wildfire_browser"

private val downloadFolders = listOf("Internal storage", "SD card")
