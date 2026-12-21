package app.hearth.wildfire

import android.content.Context
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoView
import java.util.Date

private val PillShape = RoundedCornerShape(50)

/** Asks for the focus once the screen is drawn; quietly does nothing if the target is gone. */
private fun FocusRequester.tryFocus() { runCatching { requestFocus() } }

@Composable
fun BrowserScreen(a: MainActivity) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val tab = a.browser.tab
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                if (last != 0L) a.frame(((t - last) / 1e9f).coerceAtMost(0.05f))
                last = t
            }
        }
    }
    val full = tab?.fullscreen == true
    Box(Modifier.fillMaxSize().background(p.bg).then(if (full) Modifier else Modifier.safeDrawingPadding())) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The same scaling as Hearth and Cauldron: one layout unit is a fixed share of the SHORT side (about 1/420),
        // so text and buttons keep their physical size upright and sideways, on a handheld and on a phone. See ScaleSpec.
        val base = LocalDensity.current
        val widthPx = with(base) { maxWidth.toPx() }
        val heightPx = with(base) { maxHeight.toPx() }
        val shortDp = minOf(widthPx, heightPx) / base.density
        val ratio = (shortDp / ScaleSpec.REF_SHORT_DP).coerceIn(ScaleSpec.RATIO_MIN, ScaleSpec.RATIO_MAX)
        val pxPerUnit = base.density * ratio * ScaleSpec.FACTOR
        val compact = widthPx / pxPerUnit < ScaleSpec.COMPACT_BELOW
        CompositionLocalProvider(
            LocalDensity provides Density(pxPerUnit, 1f),
            LocalCompact provides compact,
            LocalController provides a.controller,
            LocalPress provides { key: String -> a.press(key) },
        ) {
        Column(Modifier.fillMaxSize()) {
            if (!full) TopBar(a, tab)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx -> GeckoView(ctx).also { a.geckoView = it } },
                    modifier = Modifier.fillMaxSize(),
                    update = { v ->
                        val s = tab?.session
                        if (s != null && v.session !== s) {
                            v.releaseSession()
                            v.setSession(s)
                        }
                    },
                )
                if (tab == null || tab.isStart) StartPage(a)
                if (tab != null && !tab.isStart && tab.progress < 100) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(p.surface2)) {
                        Box(Modifier.fillMaxWidth(tab.progress / 100f).height(3.dp).background(p.accent))
                    }
                }
                if (a.cursorVisible && a.overlay == Overlay.NONE && tab?.isStart == false) {
                    val d = LocalDensity.current
                    Icon(
                        Ic.CURSOR, Color.White, 26.dp,
                        modifier = Modifier.offset(with(d) { a.cursorX.toDp() } - 4.dp, with(d) { a.cursorY.toDp() } - 3.dp),
                    )
                }
            }
            if (!full && compact && !a.controller) {
                // a phone used by touch: big buttons instead of the controller's hints, as in Hearth
                TouchBar(a, tab)
            } else if (!full && a.prefs.showHints) {
                val hints = if (tab == null || tab.isStart) listOf(
                    "A" to "Open", "X" to "Search", "Y" to "Bookmarks", "SELECT" to "Menu", "START" to "Tabs",
                ) else listOf(
                    "A" to (if (a.cursorVisible) "Click" else "Open"), "B" to "Back", "X" to "Address",
                    "Y" to "Bookmarks", "SELECT" to "Menu", "START" to "Tabs",
                )
                HintBar(hints)
            }
        }

        when (a.overlay) {
            Overlay.TABS -> TabsPanel(a)
            Overlay.MENU -> QuickMenu(a)
            Overlay.BOOKMARKS -> BookmarksPanel(a)
            Overlay.ADDRESS -> AddressBar(a)
            Overlay.SETTINGS -> SettingsScreen(a)
            Overlay.LICENCES -> { SettingsScreen(a, behind = true); LicencesPopup(a) }
            Overlay.PROMPT -> PromptDialog(a)
            Overlay.NONE -> {}
        }

        a.message?.let { m ->
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 60.dp).clip(PillShape).background(p.btn).padding(horizontal = 18.dp, vertical = 10.dp)) {
                T(m, size = 14.sp)
            }
        }
        }
    }
    }
}

/** The bottom bar on a phone used by touch: each button does what its controller button does. */
@Composable
private fun TouchBar(a: MainActivity, tab: Tab?) {
    val p = LocalPal.current
    val items = listOf(
        Triple(Ic.BACK, "Back") { a.press("B") },
        Triple(Ic.FORWARD, "Forward") { if (tab?.canForward == true) tab.session.goForward() },
        Triple(Ic.TABS, "Tabs") { a.press("START") },
        Triple(Ic.STAR, "Bookmarks") { a.press("Y") },
        Triple(Ic.MENU, "Menu") { a.press("SELECT") },
    )
    Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (ic, label, act) ->
            val enabled = when (ic) {
                Ic.BACK -> tab?.canBack == true || tab?.fullscreen == true
                Ic.FORWARD -> tab?.canForward == true
                else -> true
            }
            FocusBox(act, Modifier.weight(1f).height(54.dp), RoundedCornerShape(14.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(ic, if (enabled) p.text else p.sub.copy(alpha = 0.5f), 22.dp)
                    T(
                        if (ic == Ic.TABS) "Tabs · ${a.browser.tabs.size}" else label, Modifier.padding(top = 3.dp), 11.sp,
                        if (enabled) p.sub else p.sub.copy(alpha = 0.5f), maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A dark layer over the page that closes the panel when touched beside it. */
@Composable
private fun Dim(a: MainActivity, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(remember { MutableInteractionSource() }, indication = null) { a.close() },
    ) { content() }
}

/** Swallows touches, so a touch on a panel does not close it. */
private fun Modifier.solid() = this.clickable(MutableInteractionSource(), indication = null) {}

@Composable
private fun TopBar(a: MainActivity, tab: Tab?) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FocusBox({ a.open(Overlay.TABS) }, Modifier.height(40.dp), PillShape, p.btn, contentAlignment = Alignment.Center) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (tab?.private == true) Ic.MASK else Ic.TABS, p.text, 18.dp)
                T("${a.browser.tabs.size}", Modifier.padding(start = 6.dp), 15.sp, weight = FontWeight.SemiBold)
            }
        }
        FocusBox({ a.open(Overlay.ADDRESS) }, Modifier.weight(1f).height(40.dp), PillShape, p.surface) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (tab == null || tab.isStart) {
                    Icon(Ic.SEARCH, p.accent, 16.dp)
                    T("Search or type an address", Modifier.padding(start = 10.dp), 15.sp, p.sub, maxLines = 1)
                } else {
                    if (tab.url.startsWith("https://")) Icon(Ic.LOCK, p.accent, 16.dp)
                    val h = host(tab.url)
                    val rest = tab.url.substringAfter("://").substringAfter('/', "").let { if (it.isEmpty()) "" else "/$it" }
                    T(h, Modifier.padding(start = 10.dp), 15.sp, p.sub, maxLines = 1)
                    T(rest, Modifier.weight(1f, fill = false), 15.sp, p.text, maxLines = 1)
                }
            }
        }
        if (tab != null && !tab.isStart) {
            Row(
                Modifier.height(30.dp).clip(PillShape).background(ShieldGreen.copy(alpha = 0.16f)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.SHIELD, ShieldGreen, 15.dp)
                T("${tab.blocked}", Modifier.padding(start = 5.dp), 13.sp, ShieldGreen, FontWeight.SemiBold)
            }
        }
        // a phone shows its own clock in its status bar
        if (!LocalCompact.current) Clock()
    }
}

@Composable
private fun Clock() {
    val ctx = LocalContext.current
    val text by produceState("") {
        while (true) {
            value = DateFormat.getTimeFormat(ctx).format(Date()) + "  " + battery(ctx)
            delay(15_000)
        }
    }
    T(text, size = 14.sp, color = LocalPal.current.sub, maxLines = 1)
}

private fun battery(ctx: Context): String {
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return ""
    val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return if (level in 0..100) "$level%" else ""
}

@Composable
private fun StartPage(a: MainActivity) {
    val p = LocalPal.current
    val first = remember { FocusRequester() }
    LaunchedEffect(a.browser.current, a.overlay) { if (a.overlay == Overlay.NONE) first.tryFocus() }
    val marks = a.prefs.bookmarks
    Column(Modifier.fillMaxSize().background(p.bg).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp)) {
        FocusBox({ a.open(Overlay.ADDRESS) }, Modifier.fillMaxWidth().height(52.dp), PillShape, p.surface, first) {
            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.SEARCH, p.accent, 20.dp)
                T("Search with ${searchNames.getOrElse(a.prefs.search) { searchNames[0] }} or type an address", Modifier.weight(1f).padding(start = 12.dp), 16.sp, p.sub, maxLines = 1)
                HintKey("X")
            }
        }
        if (a.browser.tab?.private == true) {
            Row(Modifier.padding(top = 12.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.MASK, p.sub, 18.dp)
                T("Private tab: no history, and cookies are gone when it closes", Modifier.padding(start = 8.dp), 13.sp, p.sub)
            }
        }
        SectionTitle("Bookmarks")
        if (marks.isEmpty()) {
            T("Save a page with Select › Save. It shows up here.", Modifier.padding(start = 14.dp, top = 6.dp), 14.sp, p.sub)
        }
        val cols = if (LocalCompact.current) 3 else 4
        marks.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { b -> BookmarkTile(b, Modifier.weight(1f)) { a.openUrl(b.url) } }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BookmarkTile(b: Bookmark, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val tint = accentColors[(b.url.hashCode() and 0x7fffffff) % (accentColors.size - 1)]
    FocusBox(onClick, modifier.height(92.dp), RoundedCornerShape(16.dp), p.surface, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(tint), contentAlignment = Alignment.Center) {
                T(b.title.take(1).uppercase(), size = 17.sp, color = Color(0xFF1B1409), weight = FontWeight.Bold)
            }
            T(b.title, Modifier.padding(top = 8.dp, start = 6.dp, end = 6.dp), 14.sp, weight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun TabsPanel(a: MainActivity) {
    val p = LocalPal.current
    val list = a.browser.tabs.filter { it.private == a.tabsPrivate }
    val current = a.browser.tab
    val currentFocus = remember { FocusRequester() }
    val newFocus = remember { FocusRequester() }
    LaunchedEffect(a.tabsPrivate, list.size) {
        if (current != null && current in list) currentFocus.tryFocus() else newFocus.tryFocus()
    }
    Dim(a) {
        Panel(Modifier.fillMaxWidth().solid()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("Tabs", Modifier.weight(1f), 22.sp, weight = FontWeight.SemiBold)
                    Row(Modifier.clip(PillShape).background(p.bg).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.padding(horizontal = 4.dp)) { HintKey("L2") }
                        Segment("Normal · ${a.browser.tabs.count { !it.private }}", !a.tabsPrivate) { a.tabsPrivate = false }
                        Segment("Private · ${a.browser.tabs.count { it.private }}", a.tabsPrivate) { a.tabsPrivate = true }
                        Box(Modifier.padding(horizontal = 4.dp)) { HintKey("R2") }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FocusBox({ a.newTab(a.tabsPrivate) }, Modifier.width(120.dp).height(124.dp), RoundedCornerShape(16.dp), focusRequester = newFocus, contentAlignment = Alignment.Center, onFocus = { a.focusedTab = null }) {
                        Box(Modifier.fillMaxSize().border(2.dp, p.surface2, RoundedCornerShape(16.dp)))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Ic.PLUS, p.accent, 26.dp)
                            T(if (a.tabsPrivate) "Private tab" else "New tab", Modifier.padding(top = 6.dp), 14.sp, weight = FontWeight.Medium)
                        }
                    }
                    list.forEach { t ->
                        val isCurrent = t == current
                        FocusBox(
                            { a.switchTo(t) }, Modifier.width(170.dp).height(124.dp), RoundedCornerShape(16.dp), p.btn,
                            if (isCurrent) currentFocus else null, onFocus = { a.focusedTab = t }, contentAlignment = Alignment.TopStart,
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(p.surface), contentAlignment = Alignment.Center) {
                                    T(t.label.take(1).uppercase(), size = 22.sp, color = if (isCurrent) p.accent else p.sub, weight = FontWeight.Bold)
                                }
                                T(t.label, Modifier.padding(top = 8.dp), 14.sp, weight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                                T(if (t.isStart) "Start page" else host(t.url), Modifier.padding(top = 2.dp), 12.sp, p.sub, maxLines = 1)
                            }
                        }
                    }
                }
                HintBar(listOf("A" to "Switch", "X" to "Close tab", "Y" to "New tab", "START/B" to "Hide"))
            }
        }
    }
}

@Composable
private fun Segment(label: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    FocusBox(onClick, Modifier.height(40.dp), PillShape, if (on) p.accent else Color.Transparent, contentAlignment = Alignment.Center) {
        T(label, Modifier.padding(horizontal = 14.dp), 14.sp, if (on) p.onAccent else p.text, FontWeight.Medium, 1)
    }
}

@Composable
private fun QuickMenu(a: MainActivity) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val t = a.browser.tab
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.tryFocus() }
    val page = t != null && !t.isStart
    val saved = page && a.prefs.bookmarks.any { it.url == t?.url }
    Dim(a) {
        Panel(Modifier.align(Alignment.CenterEnd).fillMaxHeight().widthIn(max = 360.dp).fillMaxWidth(if (LocalCompact.current) 0.92f else 0.55f).solid(), radius = 0.dp) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("Quick menu", Modifier.weight(1f), 20.sp, weight = FontWeight.SemiBold)
                    if (page) T(host(t!!.url), size = 12.sp, color = p.sub, maxLines = 1)
                }
                Spacer(Modifier.height(10.dp))
                val actions = listOf(
                    Triple(Ic.BACK, "Back") { if (t?.canBack == true) { t.session.goBack(); a.close() } },
                    Triple(Ic.FORWARD, "Forward") { if (t?.canForward == true) { t.session.goForward(); a.close() } },
                    Triple(Ic.RELOAD, "Reload") { if (page) { t!!.session.reload(); a.close() } },
                    Triple(Ic.STAR, if (saved) "Saved" else "Save") { a.toggleBookmark() },
                    Triple(Ic.DESKTOP, if (t?.desktop == true) "Mobile" else "Desktop") { if (page) { a.browser.setDesktop(t!!, !t.desktop); a.close() } },
                    Triple(Ic.SHARE, "Share") { a.share() },
                    Triple(Ic.MASK, "Private") { a.newTab(true) },
                    Triple(Ic.GEAR, "Settings") { a.open(Overlay.SETTINGS) },
                )
                actions.chunked(4).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { c, (ic, label, act) ->
                            FocusBox(act, Modifier.weight(1f).height(62.dp), RoundedCornerShape(14.dp), p.btn, if (r == 0 && c == 0) first else null, contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(ic, if (ic == Ic.STAR && saved) Color(0xFFF2D14B) else p.text, 20.dp, filled = ic == Ic.STAR && saved)
                                    T(label, Modifier.padding(top = 4.dp), 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Text size", Modifier.weight(1f), 15.sp)
                    RoundButton("−") { a.textSize(-10) }
                    T("${a.prefs.textSize}%", Modifier.width(58.dp).padding(horizontal = 4.dp), 15.sp, p.accent, FontWeight.Medium)
                    RoundButton("+") { a.textSize(10) }
                }
                SettingRow("Prefer dark sites", "Asks sites for their dark design", toggle = a.prefs.darkSites) {
                    a.prefs.darkSites = !a.prefs.darkSites
                    Engine.applyLook(a.prefs)
                    a.settingsVersion++
                }
                if (page) {
                    SettingRow("Blocked on this page", if (Engine.adBlocker == true) "Trackers, plus ads by uBlock Origin" else "Trackers", value = "${t!!.blocked}") {}
                }
                Spacer(Modifier.weight(1f))
                HintBar(listOf("A" to "Select", "SELECT/B" to "Close"))
            }
        }
    }
}

@Composable
private fun RoundButton(label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    FocusBox(onClick, Modifier.size(40.dp), PillShape, p.btn, contentAlignment = Alignment.Center) { T(label, size = 18.sp, weight = FontWeight.Medium) }
}

@Composable
private fun BookmarksPanel(a: MainActivity) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val marks = a.prefs.bookmarks
    val first = remember { FocusRequester() }
    LaunchedEffect(marks.size) { first.tryFocus() }
    Dim(a) {
        Panel(Modifier.align(Alignment.Center).widthIn(max = 520.dp).fillMaxWidth(0.9f).fillMaxHeight(0.86f).solid()) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                T("Bookmarks", size = 22.sp, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (marks.isEmpty()) T("No bookmarks yet. Save a page with Select › Save.", Modifier.padding(14.dp), 14.sp, p.sub)
                    marks.forEachIndexed { i, b ->
                        FocusBox({ a.openUrl(b.url) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), focusRequester = if (i == 0) first else null, onFocus = { a.focusedBookmark = b }) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Ic.STAR, p.accent, 18.dp)
                                Column(Modifier.padding(start = 12.dp)) {
                                    T(b.title, size = 16.sp, maxLines = 1)
                                    T(host(b.url), size = 12.sp, color = p.sub, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                HintBar(listOf("A" to "Open", "X" to "Remove", "Y/B" to "Close"))
            }
        }
    }
}

@Composable
private fun AddressBar(a: MainActivity) {
    val p = LocalPal.current
    val t = a.browser.tab
    val start = if (t == null || t.isStart) "" else t.url
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.tryFocus(); keyboard?.show() }
    Dim(a) {
        Panel(Modifier.fillMaxWidth().padding(10.dp).solid()) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).height(48.dp).clip(PillShape).background(p.bg).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ic.SEARCH, p.accent, 18.dp)
                        Box(Modifier.weight(1f).padding(start = 10.dp)) {
                            if (value.text.isEmpty()) T("Search with ${searchNames.getOrElse(a.prefs.search) { searchNames[0] }} or type an address", size = 16.sp, color = p.sub, maxLines = 1)
                            BasicTextField(
                                value, { value = it },
                                Modifier.fillMaxWidth().focusRequester(focus),
                                textStyle = TextStyle(color = p.text, fontSize = 16.sp),
                                singleLine = true,
                                cursorBrush = SolidColor(p.accent),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                                keyboardActions = KeyboardActions(onGo = { a.go(value.text) }),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Pill("Go", primary = true) { a.go(value.text) }
                }
                HintBar(listOf("B" to "Close"))
            }
        }
    }
}

@Composable
private fun PromptDialog(a: MainActivity) {
    val p = LocalPal.current
    val (_, prompt) = a.prompt ?: return
    val first = remember(prompt) { FocusRequester() }
    LaunchedEffect(prompt) { first.tryFocus() }
    Dim(a) {
        Panel(Modifier.align(Alignment.Center).widthIn(max = 460.dp).fillMaxWidth(0.9f).heightIn(max = 420.dp).solid()) {
            Column(Modifier.padding(18.dp)) {
                if (prompt.title.isNotBlank()) T(prompt.title, size = 18.sp, weight = FontWeight.SemiBold, maxLines = 2)
                when (prompt) {
                    is PagePrompt.Message -> {
                        T(prompt.text, Modifier.padding(vertical = 12.dp).heightIn(max = 260.dp).verticalScroll(rememberScrollState()), 15.sp, lineHeight = 20.sp)
                        Pill("OK", primary = true, focusRequester = first) { a.answerPrompt(null) }
                    }
                    is PagePrompt.Question -> {
                        T(prompt.text, Modifier.padding(vertical = 12.dp).heightIn(max = 260.dp).verticalScroll(rememberScrollState()), 15.sp, lineHeight = 20.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Pill("OK", primary = true, focusRequester = first) { a.answerPrompt(true) }
                            Pill("Cancel") { a.answerPrompt(false) }
                        }
                    }
                    is PagePrompt.Choice -> {
                        val sel = prompt.options.indexOfFirst { it.selected && it.enabled }.let { if (it < 0) prompt.options.indexOfFirst { o -> o.enabled } else it }
                        Column(Modifier.padding(top = 8.dp).verticalScroll(rememberScrollState())) {
                            prompt.options.forEachIndexed { i, o ->
                                if (o.heading) {
                                    SectionTitle(o.label)
                                } else {
                                    FocusBox({ if (o.enabled) a.answerPrompt(o) }, Modifier.fillMaxWidth().heightIn(min = 44.dp), focusRequester = if (i == sel) first else null) {
                                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(10.dp).clip(PillShape).background(if (o.selected) p.accent else Color.Transparent))
                                            T(o.label, Modifier.padding(start = 10.dp), 15.sp, if (o.enabled) p.text else p.sub, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
