package app.hearth.wildfire

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val pages = listOf(
    Ic.DESKTOP to "Appearance",
    Ic.CURSOR to "Controller",
    Ic.SHIELD to "Privacy",
    Ic.SEARCH to "Search",
    Ic.STAR to "About",
)

/** Settings: the pages on the left, as in Ember; moving onto a page shows it on the right. */
@Composable
fun SettingsScreen(a: MainActivity, behind: Boolean = false) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    var page by rememberSaveable { mutableIntStateOf(0) }
    val first = remember { FocusRequester() }
    LaunchedEffect(behind) { if (!behind) runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize().background(p.bg).clickable(remember { MutableInteractionSource() }, indication = null) {}) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Settings", Modifier.weight(1f), 24.sp, weight = FontWeight.SemiBold)
                T("Wildfire ${BuildConfig.VERSION_NAME}", size = 13.sp, color = p.sub)
            }
            val compact = LocalCompact.current
            val tab: @Composable (Int, Modifier) -> Unit = { i, m ->
                val (ic, name) = pages[i]
                FocusBox(
                    { page = i }, m.height(44.dp),
                    background = if (page == i) p.accent.copy(alpha = 0.16f) else Color.Transparent,
                    focusRequester = if (i == 0) first else null, onFocus = { page = i },
                ) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(ic, p.accent, 18.dp)
                        T(name, Modifier.padding(start = 12.dp), 15.sp, maxLines = 1)
                    }
                }
            }
            val content: @Composable (Modifier) -> Unit = { m ->
                Column(m.clip(RoundedCornerShape(18.dp)).background(p.surface).verticalScroll(rememberScrollState()).padding(6.dp)) {
                    when (page) {
                        0 -> AppearancePage(a)
                        1 -> ControllerPage(a)
                        2 -> PrivacyPage(a)
                        3 -> SearchPage(a)
                        else -> AboutPage(a)
                    }
                }
            }
            if (compact) {
                // a phone held upright: the pages in a row on top, as in Hearth's touch layout
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pages.indices.forEach { i -> tab(i, Modifier) }
                    }
                    content(Modifier.weight(1f).fillMaxWidth())
                }
            } else {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.width(190.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        pages.indices.forEach { i -> tab(i, Modifier.fillMaxWidth()) }
                    }
                    content(Modifier.weight(1f).fillMaxHeight())
                }
            }
            HintBar(listOf("A" to "Change", "B" to "Back"))
        }
    }
}

private fun MainActivity.changed() {
    updateLook()
}

private fun <T> List<T>.next(i: Int) = (i + 1) % size

@Composable
private fun AppearancePage(a: MainActivity) {
    val s = a.prefs
    SectionTitle("Theme")
    val hearth = when (HearthTheme.status) {
        HearthTheme.Status.FOUND -> "Uses Hearth's theme · own theme locked"
        HearthTheme.Status.MISSING -> if (HearthTheme.installed) "Needs Hearth 0.2.0 or newer" else "Hearth is not installed"
        HearthTheme.Status.UNKNOWN -> "Looking for Hearth…"
    }
    SettingRow("Match Hearth", hearth, toggle = s.matchHearth) { s.matchHearth = !s.matchHearth; a.changed() }
    SettingRow("Theme", value = themeNames[s.themeIndex.coerceIn(0, 2)], enabled = !s.matchHearth) { s.themeIndex = themeNames.next(s.themeIndex); a.changed() }
    SettingRow("Accent colour", value = accentNames[s.accent.coerceIn(0, accentNames.lastIndex)], enabled = !s.matchHearth) { s.accent = accentNames.next(s.accent); a.changed() }
    SectionTitle("Pages")
    SettingRow("Prefer dark sites", "Asks sites for their dark design, where they have one", toggle = s.darkSites) {
        s.darkSites = !s.darkSites; Engine.applyLook(s); a.changed()
    }
    SettingRow("Text size", "L2 and R2 change it on any page, both together reset it", value = "${s.textSize}%") { a.textSize(0) }
    SettingRow("Button hints", "The row of buttons at the bottom", toggle = s.showHints) { s.showHints = !s.showHints; a.changed() }
}

@Composable
private fun ControllerPage(a: MainActivity) {
    val s = a.prefs
    SectionTitle("Buttons")
    SettingRow("Confirm button from Hearth", if (HearthTheme.status == HearthTheme.Status.FOUND) "Uses Hearth's A/B choice · own setting locked" else "Hearth's A/B choice, once Hearth is found", toggle = s.hearthLayout) {
        s.hearthLayout = !s.hearthLayout; a.changed()
    }
    SettingRow("Confirm button", "The other one goes back", value = if (a.look.confirmRight) "B (right)" else "A (bottom)", enabled = !s.hearthLayout) {
        s.confirmRight = !s.confirmRight; a.changed()
    }
    SectionTitle("Pointer")
    SettingRow("D-pad cursor", "Hold L1 or R1 · Auto turns it on without sticks", value = cursorModeNames[s.cursorMode.coerceIn(0, 2)]) {
        s.cursorMode = cursorModeNames.next(s.cursorMode); a.changed()
    }
    SettingRow("Cursor speed", "Left stick · tilt sets the pace", value = speedNames[s.cursorSpeed.coerceIn(0, 2)]) {
        s.cursorSpeed = speedNames.next(s.cursorSpeed); a.changed()
    }
    SettingRow("Scroll speed", "Right stick · tilt sets the pace", value = speedNames[s.scrollSpeed.coerceIn(0, 2)]) {
        s.scrollSpeed = speedNames.next(s.scrollSpeed); a.changed()
    }
}

@Composable
private fun PrivacyPage(a: MainActivity) {
    val s = a.prefs
    SectionTitle("Blocking")
    val ub = when (Engine.adBlocker) {
        true -> "On"
        false -> "Not running"
        null -> "Starting…"
    }
    SettingRow("Ad blocker", "uBlock Origin, built in", value = ub) {}
    SettingRow("Tracking protection", "Firefox's protection against trackers and fingerprinting", value = protectionNames[s.protection.coerceIn(0, 1)]) {
        s.protection = protectionNames.next(s.protection); Engine.applyProtection(s); a.changed()
    }
    SectionTitle("Data")
    SettingRow("Clear data on exit", "Cookies, site data, cache and open tabs when Wildfire closes", toggle = s.clearOnExit) {
        s.clearOnExit = !s.clearOnExit; a.changed()
    }
    SettingRow("Clear browsing data now", "Cookies, site data and cache of every site") {
        Engine.clearData()
        a.toast("Browsing data cleared")
    }
}

@Composable
private fun SearchPage(a: MainActivity) {
    val s = a.prefs
    SectionTitle("Search")
    SettingRow("Search engine", "Used when what you type is not an address", value = searchNames[s.search.coerceIn(0, searchNames.lastIndex)]) {
        s.search = searchNames.next(s.search); a.changed()
    }
}

@Composable
private fun AboutPage(a: MainActivity) {
    SectionTitle("Wildfire")
    SettingRow("Version", value = BuildConfig.VERSION_NAME + if (BuildConfig.UPDATE_NAME.isNotEmpty()) " “${BuildConfig.UPDATE_NAME}”" else "") {}
    SettingRow("Engine", "Firefox (GeckoView)", value = BuildConfig.GECKO_VERSION.substringBefore('.')) {}
    SettingRow("Licences", "Wildfire is free software under the GPL-3.0") { a.open(Overlay.LICENCES) }
    SettingRow("Source code", "github.com/robsretroroom/wildfire_browser") {
        a.browser.open("https://github.com/robsretroroom/wildfire_browser", private = false)
        a.close()
    }
    T("Copyright © 2026 Paul Ghimboasa", Modifier.padding(14.dp), 12.sp, LocalPal.current.sub)
}

/** The notices, then Wildfire's licence, then the MPL of Firefox's engine. The build copies all three from the repo into the app. */
private fun licenceTexts(ctx: Context): List<String> {
    fun read(name: String) = runCatching { ctx.assets.open(name).bufferedReader().use { it.readText() }.trimEnd() }.getOrDefault("")
    return licenceParagraphs(read("NOTICE.md") + "\n\n\n\n" + read("LICENSE") + "\n\n\n\n" + read("MPL-2.0.txt"))
}

/** The licence texts over the settings, as in Hearth, Cauldron and Ember. Up and down scroll, B closes. */
@Composable
fun LicencesPopup(a: MainActivity) {
    val p = LocalPal.current
    val texts = remember { licenceTexts(a) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 120.dp.toPx() }
    val close = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { close.requestFocus() } }
    DisposableEffect(step) {
        a.licencesScroll = { dir -> scope.launch { list.animateScrollBy(dir * step) } }
        onDispose { a.licencesScroll = null }
    }
    Box(
        Modifier.fillMaxSize().background(Color(0xB3000000)).clickable(remember { MutableInteractionSource() }, indication = null) {}.padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Panel(Modifier.widthIn(max = 644.dp).fillMaxWidth().fillMaxHeight(), radius = 20.dp) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                T("Licences", size = 22.sp, weight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(texts) { T(it, Modifier.fillMaxWidth(), 13.sp, p.sub, lineHeight = 16.sp) }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("Close", primary = true, focusRequester = close) { a.close() }
                    Spacer(Modifier.weight(1f))
                    HintBar(listOf("B" to "Close"), Modifier.widthIn(max = 200.dp).heightIn(min = 36.dp))
                }
            }
        }
    }
}
