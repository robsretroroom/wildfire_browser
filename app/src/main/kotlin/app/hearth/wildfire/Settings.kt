package app.hearth.wildfire

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Hearth's settings groups: each page has a name and sits under a heading. */
val settingsGroups = listOf(
    "Look" to listOf("Appearance", "Layout"),
    "Browsing" to listOf("Search", "Privacy", "Sites"),
    "Device" to listOf("Controls", "Sound and vibration"),
    "About" to listOf("Updates and info"),
)
val settingsPages = settingsGroups.flatMap { it.second }

/**
 * Settings, as in Hearth: a text-only list of pages under headings, and the chosen page on a half-transparent panel beside it.
 * L1 and R1 switch pages. On a phone held upright the list comes first and the chosen page opens on its own.
 */
@Composable
fun SettingsScreen(a: MainActivity) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val compact = LocalCompact.current
    val page = a.settingsPage
    val navFocus = remember { settingsPages.map { FocusRequester() } }
    val bodyFirst = remember { FocusRequester() }
    LaunchedEffect(a.settingsDetail, compact) {
        if (compact && a.settingsDetail) bodyFirst.tryFocus() else navFocus[page].tryFocus()
    }
    Box(Modifier.fillMaxSize().background(p.bg).clickable(remember { MutableInteractionSource() }, indication = null) {}) {
        Column(Modifier.fillMaxSize()) {
            val side = if (compact) 16.dp else 28.dp
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = side), verticalAlignment = Alignment.CenterVertically) {
                HButton({ a.settingsBack() }, icon = Icons.back)
                Spacer(Modifier.width(12.dp))
                T(if (compact && a.settingsDetail) settingsPages[page] else "Settings", Modifier.weight(1f), 26, weight = FontWeight.SemiBold, maxLines = 1)
                if (!compact) StatusBar()
            }
            val nav: @Composable (Modifier) -> Unit = { m ->
                Column(m.verticalScroll(rememberScrollState())) {
                    var n = 0
                    settingsGroups.forEach { (group, names) ->
                        SectionTitle(group)
                        names.forEach { name ->
                            val i = n++
                            val selected = !compact && i == page
                            FocusBox(
                                { a.settingsPage = i; if (compact) a.settingsDetail = true else bodyFirst.tryFocus() },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp), selected = selected, focusRequester = navFocus[i],
                                onFocus = { if (!compact) a.settingsPage = i },
                            ) {
                                T(name, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), 17, if (selected) p.accent else p.text, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            val body: @Composable (Modifier) -> Unit = { m ->
                Column(m.clip(RoundedCornerShape(16.dp)).background(p.surface.copy(alpha = 0.5f)).verticalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    SettingsPage(a, settingsPages[page], bodyFirst)
                    Spacer(Modifier.height(12.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = side)) {
                if (compact) {
                    if (a.settingsDetail) body(Modifier.fillMaxSize().padding(bottom = 16.dp)) else nav(Modifier.fillMaxSize())
                } else {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        nav(Modifier.width(230.dp).fillMaxHeight())
                        body(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            HintBar(listOf("A" to "Select", "B" to "Back", "L1/R1" to "Page"))
        }
    }
}

private fun MainActivity.changed() = updateLook()

@Composable
private fun SettingsPage(a: MainActivity, name: String, first: FocusRequester) {
    val s = a.prefs
    fun pick(title: String, options: List<String>, current: Int, set: (Int) -> Unit) {
        a.dialog = Dlg.Pick(title, options, current) { set(it); a.changed() }
    }
    when (name) {
        "Appearance" -> {
            SectionTitle("Theme")
            val hearth = when (HearthTheme.status) {
                HearthTheme.Status.FOUND -> "Uses Hearth's colours · own theme locked"
                HearthTheme.Status.MISSING -> if (HearthTheme.installed) "Needs Hearth 0.2.0 or newer" else "Hearth is not installed"
                HearthTheme.Status.UNKNOWN -> "Looking for Hearth…"
            }
            SettingRow("Match Hearth", hearth, toggle = s.matchHearth, focusRequester = first) { s.matchHearth = !s.matchHearth; a.changed() }
            SettingRow("Theme", value = themeNames[s.themeIndex.coerceIn(0, 2)], enabled = !s.matchHearth) {
                pick("Theme", themeNames, s.themeIndex) { s.themeIndex = it }
            }
            SettingRow("Accent colour", value = accentNames[s.accent.coerceIn(0, accentNames.lastIndex)], enabled = !s.matchHearth) {
                pick("Accent colour", accentNames, s.accent) { s.accent = it }
            }
            SectionTitle("Pages")
            SettingRow("Prefer dark sites", "Asks sites for their dark design, where they have one", toggle = s.darkSites) {
                s.darkSites = !s.darkSites; Engine.applyLook(s); a.changed()
            }
            SettingRow("Text size", "L2 and R2 change it on any page, both together reset it", value = "${s.textSize}%") {
                pick("Text size", textSizes.map { "$it%" }, textSizes.indexOf(s.textSize)) { a.setTextSize(textSizes[it]) }
            }
            SectionTitle("Motion")
            SettingRow("Animations", "The focused item grows a little", toggle = s.animations) { s.animations = !s.animations; a.changed() }
        }
        "Layout" -> {
            SectionTitle("Screen")
            SettingRow("Controls layout", "Auto shows the hints with a controller and the touch bar without one", value = layoutNames[s.layoutMode.coerceIn(0, 2)], focusRequester = first) {
                pick("Controls layout", layoutNames, s.layoutMode) { s.layoutMode = it; a.updateController() }
            }
            SettingRow("Hide bars while scrolling", "Scrolling down gives the page the whole screen, scrolling up brings the bars back", toggle = s.hideBars) {
                s.hideBars = !s.hideBars; a.barsHidden = false; a.changed()
            }
            SettingRow("Button hints", "The row of buttons at the bottom", toggle = s.showHints) { s.showHints = !s.showHints; a.changed() }
            SettingRow("Picture-in-picture", "A video in full screen goes on in a small window when you leave Wildfire", toggle = s.pip) { s.pip = !s.pip; a.changed() }
        }
        "Search" -> {
            SectionTitle("Search")
            SettingRow("Search engine", "Used when what you type is not an address", value = searchNames[s.search.coerceIn(0, searchNames.lastIndex)], focusRequester = first) {
                pick("Search engine", searchNames, s.search) { s.search = it }
            }
            val hasSuggest = suggestUrls.getOrNull(s.search) != null
            SettingRow(
                "Search suggestions",
                if (hasSuggest) "Asks ${searchNames[s.search]} for suggestions while you type. Never in private tabs" else "${searchNames[s.search]} has none",
                toggle = s.suggestions && hasSuggest, enabled = hasSuggest,
            ) { s.suggestions = !s.suggestions; a.changed() }
        }
        "Privacy" -> {
            SectionTitle("Blocking")
            val ub = when (Engine.adBlocker) { true -> "On"; false -> "Not running"; null -> "Starting…" }
            SettingRow("Ad blocker", "uBlock Origin, built in", value = ub, focusRequester = first) {}
            SettingRow("Tracking protection", "Firefox's protection against trackers and fingerprinting", value = protectionNames[s.protection.coerceIn(0, 1)]) {
                pick("Tracking protection", protectionNames, s.protection) { s.protection = it; Engine.applyProtection(s) }
            }
            SectionTitle("Data")
            SettingRow("History", "${History.items.size} pages", chevron = true) { a.dialog = Dlg.History }
            SettingRow("Clear data on exit", "Cookies, site data, cache, history and open tabs when Wildfire closes", toggle = s.clearOnExit) {
                s.clearOnExit = !s.clearOnExit; a.changed()
            }
            SettingRow("Clear browsing data now", "Cookies, site data, cache and history of every site") {
                a.dialog = Dlg.Confirm("Clear browsing data?", "Cookies, site data, cache and history of every site. You are signed out of every site.", "Clear", danger = true) {
                    Engine.clearData(); History.clear(); a.toast("Browsing data cleared")
                }
            }
        }
        "Sites" -> {
            SectionTitle("Links")
            SettingRow("Default browser", "Open links from other apps in Wildfire", chevron = true, focusRequester = first) { a.askDefaultBrowser() }
            SettingRow("Open in apps", "Offers the app of a page, such as a video app, in the quick menu", toggle = s.openInApps) { s.openInApps = !s.openInApps; a.changed() }
            SectionTitle("Saved for sites")
            val desktop = s.hostSet(s.desktopHosts).sorted()
            val pad = s.hostSet(s.padHosts).sorted()
            if (desktop.isEmpty() && pad.isEmpty()) SubLabel("Desktop site and Controller to the page are remembered for each site. They show up here.", Modifier.padding(14.dp))
            desktop.forEach { h -> SettingRow(h, "Desktop site · press to forget", value = "On") { s.setDesktop(h, false); a.changed() } }
            pad.forEach { h -> SettingRow(h, "Controller to the page · press to forget", value = "On") { s.setPad(h, false); a.changed() } }
        }
        "Controls" -> {
            SectionTitle("Buttons")
            SettingRow("Confirm button from Hearth", if (HearthTheme.status == HearthTheme.Status.FOUND) "Uses Hearth's A/B choice · own setting locked" else "Hearth's A/B choice, once Hearth is found", toggle = s.hearthLayout, focusRequester = first) {
                s.hearthLayout = !s.hearthLayout; a.changed()
            }
            SettingRow("Confirm button", "The other one goes back. B (right) is the Nintendo layout", value = if (a.look.confirmRight) "B (right)" else "A (bottom)", enabled = !s.hearthLayout) {
                s.confirmRight = !s.confirmRight; a.changed()
            }
            SectionTitle("Pointer")
            SettingRow("D-pad cursor", "Hold L1 or R1 · Auto turns it on without sticks", value = cursorModeNames[s.cursorMode.coerceIn(0, 2)]) {
                pick("D-pad cursor", cursorModeNames, s.cursorMode) { s.cursorMode = it }
            }
            SettingRow("Cursor speed", "Left stick · tilt sets the pace", value = speedNames[s.cursorSpeed.coerceIn(0, 2)]) {
                pick("Cursor speed", speedNames, s.cursorSpeed) { s.cursorSpeed = it }
            }
            SettingRow("Scroll speed", "Right stick · tilt sets the pace", value = speedNames[s.scrollSpeed.coerceIn(0, 2)]) {
                pick("Scroll speed", speedNames, s.scrollSpeed) { s.scrollSpeed = it }
            }
        }
        "Sound and vibration" -> {
            SectionTitle("Sound")
            SettingRow("UI sounds", "The same sounds as Hearth, at the system's volume for touch sounds", toggle = s.sounds, focusRequester = first) {
                s.sounds = !s.sounds; Sounds.enabled = s.sounds; a.changed()
            }
            SettingRow("Sound style", value = soundNames[s.soundStyle.coerceIn(0, 2)], enabled = s.sounds) {
                pick("Sound style", soundNames, s.soundStyle) { s.soundStyle = it; Sounds.style = it; Sounds.select() }
            }
            SectionTitle("Vibration")
            SettingRow("Vibrate when moving", "A short tick when the focus moves", toggle = s.haptics) { s.haptics = !s.haptics; a.changed() }
        }
        "Updates and info" -> {
            SectionTitle("Wildfire")
            val upd = Updater.available
            if (upd != null) SettingRow("Version $upd is available", "Opens the release page on GitHub", chevron = true, focusRequester = first) { a.openUrlInNewTab(Updater.page) }
            SettingRow("Version", value = BuildConfig.VERSION_NAME + if (BuildConfig.UPDATE_NAME.isNotEmpty()) " “${BuildConfig.UPDATE_NAME}”" else "", focusRequester = if (upd == null) first else null) {}
            SettingRow("Check for updates", "Looks for a newer version on GitHub once a day. Nothing is installed by itself", toggle = s.checkUpdates) {
                s.checkUpdates = !s.checkUpdates; if (s.checkUpdates) Updater.check(force = true); a.changed()
            }
            SettingRow("Check now") { Updater.check(force = true); a.toast("Looking for a newer version…") }
            SettingRow("Engine", "Firefox (GeckoView)", value = BuildConfig.GECKO_VERSION.substringBefore('.')) {}
            SettingRow("Show the tour again", chevron = true) { a.startTour() }
            SettingRow("Licences", "Wildfire is free software under the GPL-3.0", chevron = true) { a.dialog = Dlg.Licences }
            SettingRow("Source code", "github.com/robsretroroom/wildfire_browser", chevron = true) { a.openUrlInNewTab("https://github.com/robsretroroom/wildfire_browser") }
            T("Copyright © 2026 Paul Ghimboasa", Modifier.padding(14.dp), 12, LocalPal.current.sub)
        }
    }
}

/** Asks Android to make Wildfire the browser for links. */
fun MainActivity.askDefaultBrowser() {
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
            if (rm.isRoleHeld(RoleManager.ROLE_BROWSER)) { toast("Wildfire is already the default browser"); return }
            @Suppress("DEPRECATION") runCatching { startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER), 7) }.onSuccess { return }
        }
    }
    startSafe(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
}
