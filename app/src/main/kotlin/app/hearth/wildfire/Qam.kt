package app.hearth.wildfire

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.LocalItemFocused
import app.hearth.wildfire.firelight.wildfire.fireWildfirePanel
import app.hearth.wildfire.firelight.wildfire.letterTile
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The tabs of the quick menu in their order. Which of them are there says [MainActivity.qamTabs]. */
enum class QamTab(val label: String, val icon: List<String>) {
    PAGE("This page", Icons.page), WILDFIRE("Wildfire", FireIcons.globe), QUICK("Quick settings", app.hearth.wildfire.firelight.FireIcons.switches), NOTIFICATIONS("Notifications", Icons.bell)
}

/**
 * Hearth's Quick Access Menu. Sideways: a panel from the right with the tab rail on the right edge. A phone held upright: a sheet
 * from the bottom (78% of the height) with the rail on top. It slides in and out ([MainActivity.qamSlide]); a finger pulls it shut
 * by its outer edge, touching the dark part beside it closes it. B in a list goes back to the rail, B on the rail closes.
 */
@Composable
fun QuickMenu(a: MainActivity) {
    val rail = remember { QamTab.entries.associateWith { FocusRequester() } }
    val listFirst = remember { FocusRequester() }
    FireQuickMotion(a.qamSlide, a.overlay == Overlay.MENU, LocalAnim.current)
    // the focus goes in only when the menu stands
    val stands = a.overlay == Overlay.MENU && a.qamSlide.fullyOpen
    LaunchedEffect(stands) { if (stands) listFirst.tryFocus() }
    a.qamRail = { rail[a.qamTab]?.tryFocus() }
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val tabs = a.qamTabs
    // a tab that goes away while it is open: the menu moves on to Quick settings, and the focus stays in the menu
    val tab = if (a.qamTab in tabs) a.qamTab else QamTab.QUICK
    LaunchedEffect(tab) { if (a.qamTab != tab) { a.qamTab = tab; androidx.compose.runtime.withFrameNanos { }; if (stands) listFirst.startHere() } }
    // as in Hearth's quick menu: pulls the controller in, keeps it inside, and takes it back when a row it was on disappears
    val trap = rememberTrap(hold = true) { a.dialog == null && a.overlay == Overlay.MENU && a.qamSlide.fullyOpen }
    val battery = rememberBatteryLine()
    val (title, sub) = qamHeader(a, tab, battery)
    // L1 and R1 switch the tabs, except while a slider is being changed
    val hints = a.dialogHints ?: ((if (a.sliderCancel == null) listOf("L1/R1" to "Tab") else emptyList()) + a.qamHints)
    QuickPanel(
        a.qamSlide, tabs, tab, title, sub, Notifs.items.isNotEmpty(), hints, rail, trap,
        onTab = { Sounds.tab(); a.qamTab = it; a.qamInRail = true }, onAside = { if (a.overlay == Overlay.MENU) a.close() },
        onLetGo = { open -> if (open) a.overlay = Overlay.MENU else if (a.overlay == Overlay.MENU) a.close() },
    ) {
        when (tab) {
            QamTab.PAGE -> PageTab(a, listFirst)
            QamTab.WILDFIRE -> WildfireTab(a, listFirst)
            QamTab.QUICK -> QuickTab(a, listFirst)
            QamTab.NOTIFICATIONS -> NotificationsTab(a, listFirst)
        }
    }
}

/** The quick menu from its data alone, so the pictures can draw it too: the panel, its round tabs, the header, the rows and the hints. */
@Composable
fun QuickPanel(
    slide: FireQuickSlide, tabs: List<QamTab>, tab: QamTab, title: String, sub: String, waiting: Boolean, hints: List<Pair<String, String>>, rail: Map<QamTab, FocusRequester>,
    trap: Modifier, onTab: (QamTab) -> Unit, onAside: () -> Unit, onLetGo: (open: Boolean) -> Unit,
    status: @Composable () -> Unit = { StatusBar() }, rows: @Composable ColumnScope.() -> Unit,
) {
    val fire = LocalFire.current
    val compact = LocalCompact.current
    BoxWithConstraints(Modifier.fillMaxSize().then(trap)) {
        // the dark behind it fades along; it lies beside the panel, never around it
        Box(Modifier.fillMaxSize().drawBehind { drawRect(fire.scrim, alpha = 1f - slide.away) }.tap(onAside))
        val railButtons: @Composable () -> Unit = {
            tabs.forEach { t -> RailButton(t, t == tab, t == QamTab.NOTIFICATIONS && waiting, rail.getValue(t)) { onTab(t) } }
        }
        val body: @Composable (Modifier) -> Unit = { m ->
            // beside the round tabs the same room on both sides: 18 from the handle, and 18 to the buttons (8 here, 10 in their bar)
            val start = if (compact) 18.dp else FireQuickSpec.CONTENT_START
            val end = if (compact) 18.dp else FireQuickSpec.ROOM - 10.dp
            Column(m) {
                if (!compact) Row(Modifier.fillMaxWidth().padding(start = start, end = end, top = 16.dp), horizontalArrangement = Arrangement.End) { status() }
                Column(Modifier.padding(start = start, end = end, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(title, style = fireTitle(FireType.CARD_TITLE, fire.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotEmpty()) BasicText(sub, style = fireText(FireType.SMALL, fire.sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val scroll = key(tab) { rememberScrollState() }
                Column(
                    Modifier.weight(1f).fillMaxWidth().fireListFade(scroll).verticalScroll(scroll)
                        .padding(start = start, end = end, top = 12.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = rows,
                )
                HintBar(hints, side = end)
            }
        }
        val place = if (compact) Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.78f)
        else Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(minOf(FireQuickSpec.PANEL_WIDTH, maxWidth * 0.62f))
        Box(place.fireQuickPlace(slide, compact).testTag("quick menu")) {
            if (compact) Column(Modifier.fillMaxSize().fireWildfirePanel(fire, true).solid()) {
                // the row of tabs counts as part of the edge: the menu can be pulled down by it
                Row(
                    Modifier.fillMaxWidth().fireQuickPull(slide, true, onLetGo).padding(start = 12.dp, end = 12.dp, top = FireQuickSpec.TABS_TOP, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) { railButtons() }
                body(Modifier.weight(1f))
            } else Row(Modifier.fillMaxSize().fireWildfirePanel(fire, false).solid()) {
                body(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(64.dp).padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    railButtons()
                }
            }
            FireQuickGrip(slide, compact, fire, onLetGo)
        }
    }
}

private fun qamHeader(a: MainActivity, tab: QamTab, battery: String): Pair<String, String> {
    val t = a.browser.tab
    return tab.label to when (tab) {
        QamTab.PAGE -> if (t == null) "" else listOf(host(t.url), "${t.blocked} blocked").joinToString(" · ")
        QamTab.WILDFIRE -> downloadsLine(Downloads.items.count { it.state == DState.RUNNING })
        QamTab.QUICK -> battery
        QamTab.NOTIFICATIONS -> if (Notifs.items.isEmpty()) "Nothing new" else "${Notifs.items.size} waiting"
    }
}

/** The line under "Wildfire" in the quick menu. */
fun downloadsLine(running: Int): String = when (running) {
    0 -> "Nothing is downloading"
    1 -> "1 download running"
    else -> "$running downloads running"
}

/** "On battery" or "Charging, full in 40 min", looked at every 10 seconds. */
@Composable
private fun rememberBatteryLine(): String {
    val ctx = LocalContext.current
    var line by remember { mutableStateOf(batteryLine(ctx)) }
    LaunchedEffect(Unit) { while (true) { delay(10_000); line = batteryLine(ctx) } }
    return line
}

private fun batteryLine(ctx: Context): String {
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val charging = bm?.isCharging == true
    return batteryLine(charging, if (charging) bm?.computeChargeTimeRemaining() ?: -1L else -1L)
}

/** [left]: how long until it is full, in milliseconds, or less than 1 when Android does not know. */
fun batteryLine(charging: Boolean, left: Long): String = when {
    !charging -> "On battery"
    left > 0 -> "Charging, full in ${(left / 60000).coerceAtLeast(1)} min"
    else -> "Charging"
}

/** The hints of the row that has the focus. X does something only in the notifications: elsewhere nothing is left for it to act on. */
private fun menuHints(vararg hints: Pair<String, String>, remove: (() -> Unit)? = null) {
    MainActivity.instance?.let { it.qamInRail = false; it.qamHints = hints.toList() }
    MainActivity.removeFocused = remove
}

/** A round tab button: glass, tinted with the accent when it is the open tab. */
@Composable
private fun RailButton(t: QamTab, active: Boolean, dot: Boolean, focus: FocusRequester, onClick: () -> Unit) {
    val fire = LocalFire.current
    Box {
        FocusBox(onClick, Modifier.size(44.dp), CircleShape, LocalPal.current.btn, focus, contentAlignment = Alignment.Center,
            restLook = if (active) Modifier.background(fire.accent.copy(alpha = 0.22f), CircleShape) else null,
            onFocus = { menuHints("A" to "Open", "B" to "Close"); MainActivity.instance?.qamInRail = true }) {
            FireIcon(t.icon, if (LocalItemFocused.current) fire.onFocusAccent else if (active) fire.accent else fire.sub, size = 20.dp, stroke = 2f, label = t.label)
        }
        if (dot) FireEmberDot(true, fire, Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 5.dp))
    }
}

/** Hearth's quick-menu row, the kit's: an icon, a title, an optional line under it, an [ember] for on and off, a value or an arrow on the right. */
@Composable
fun QRow(
    title: String, sub: String? = null, value: String? = null, icon: List<String>? = null, chevron: Boolean = false,
    ember: Boolean? = null, focusRequester: FocusRequester? = null, onClick: () -> Unit,
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    FocusBox(onClick, Modifier.fillMaxWidth(), focusRequester = focusRequester, plain = true, onFocus = { menuHints("A" to "Select", "B" to "Back") }) {
        val on = LocalItemFocused.current
        FireQuickRow(title, fire, on, icon = icon, sub = sub, ember = ember, animate = anim, trailing = {
            val c = fireInk(on, fire.onFocusSub, fire.sub, anim)
            Row(Modifier.widthIn(max = 170.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (value != null) BasicText(value, Modifier.weight(1f, fill = false), style = fireText(FireType.BUTTON, c), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (chevron) BasicText("\u203A", style = fireText(FireType.BUTTON, c), maxLines = 1)
            }
        })
    }
}

// ---- This page ----

/** What can be done with the open page; it is there only while one is open. The focus starts on Reload. */
@Composable
internal fun PageTab(a: MainActivity, first: FocusRequester) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val tab = a.browser.tab ?: return
    val saved = a.prefs.bookmarks.any { it.url == tab.url }
    PageTiles(
        tab.loading, saved, tab.canBack, tab.canForward, first,
        onReload = { if (tab.loading) tab.session.stop() else tab.session.reload(); a.close() }, onBookmark = { a.toggleBookmark() },
        onBack = { tab.session.goBack(); a.close() }, onForward = { tab.session.goForward(); a.close() },
    )
    tab.app?.let { (name, intent) ->
        QRow("Open in $name", "This page has its own app", icon = Icons.app) { a.leaveMenu(); runCatching { a.startActivity(intent) }.onFailure { a.toast("$name could not open it", ok = false) } }
    }
    QRow("Find in page", if (!a.touched) "Or hold ${LocalLook.current.xLetter} on the page" else null, icon = Icons.find) { a.leaveMenu(); a.openFind() }
    QRow("Reader view", "The text of the page, without the rest", icon = Icons.reader) { a.leaveMenu(); a.readerView() }
    ZoomRow(tab.zoom, !a.touched) { a.zoomTo(tab, it) }
    QRow(
        if (tab.translated) "Show the original" else "Translate page",
        if (tab.translated) null else "On this device, nothing is sent anywhere",
        tab.pageLang?.let { langName(it) }, Icons.translate,
    ) { a.close(); a.browser.translate(tab, a::toast) }
    QRow("Desktop site", "Remembered for ${host(tab.url)}", if (tab.desktop) "On" else "Off", Icons.desktop, ember = tab.desktop) { a.browser.setDesktop(tab, !tab.desktop); a.close() }
    if (a.hasGamepad()) {
        QRow("Controller to the page", "For web games. Hold Select to get it back", if (a.prefs.isPad(host(tab.url))) "On" else "Off", Icons.pad, ember = a.prefs.isPad(host(tab.url))) {
            a.setPad(tab, !a.prefs.isPad(host(tab.url))); a.close()
        }
    }
    QRow("Share", icon = FireIcons.share) { a.share() }
    QRow("Add to home screen", icon = Icons.home) { a.addShortcut() }
}

// ---- Wildfire ----

/** What belongs to all of Wildfire, not only to a page. Settings comes first, and the focus starts there. */
@Composable
internal fun WildfireTab(a: MainActivity, first: FocusRequester) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val running = Downloads.items.count { it.state == DState.RUNNING }
    WildfireRows(running, a.prefs.textSize, first) { row ->
        when (row) {
            WildfireRow.SETTINGS -> { a.leaveMenu(); a.openSettings() }
            WildfireRow.BOOKMARKS -> { a.leaveMenu(); a.dialog = Dlg.Bookmarks }
            WildfireRow.HISTORY -> { a.leaveMenu(); a.dialog = Dlg.History }
            WildfireRow.DOWNLOADS -> { a.leaveMenu(); a.dialog = Dlg.Downloads }
            WildfireRow.PRIVATE -> a.newTab(true)
            WildfireRow.TEXT -> a.dialog = Dlg.Pick("Text size", textSizes.map { "$it%" }, textSizes.indexOf(a.prefs.textSize)) { i -> a.setTextSize(textSizes[i]) }
        }
    }
}

enum class WildfireRow { SETTINGS, BOOKMARKS, HISTORY, DOWNLOADS, PRIVATE, TEXT }

@Composable
fun WildfireRows(running: Int, textSize: Int, first: FocusRequester? = null, onRow: (WildfireRow) -> Unit) {
    QRow("Settings", icon = Icons.settings, chevron = true, focusRequester = first) { onRow(WildfireRow.SETTINGS) }
    QRow("Bookmarks", icon = Icons.bookmark, chevron = true) { onRow(WildfireRow.BOOKMARKS) }
    QRow("History", icon = Icons.history, chevron = true) { onRow(WildfireRow.HISTORY) }
    QRow("Downloads", if (running > 0) "$running running" else null, icon = FireIcons.download, chevron = true) { onRow(WildfireRow.DOWNLOADS) }
    QRow("New private tab", "No history, cookies go when it closes", icon = Icons.mask) { onRow(WildfireRow.PRIVATE) }
    QRow("Text size", "Of every page", "$textSize%", Icons.text) { onRow(WildfireRow.TEXT) }
}

// ---- This page, its parts ----

/** What is used most: Reload (or Stop loading), Bookmark with its state, Back and Forward. One that can do nothing is greyed. */
@Composable
fun PageTiles(
    loading: Boolean, saved: Boolean, back: Boolean, forward: Boolean, first: FocusRequester?,
    onReload: () -> Unit, onBookmark: () -> Unit, onBack: () -> Unit, onForward: () -> Unit,
) {
    val reload = @Composable { m: Modifier -> ActTile(if (loading) Icons.close else Icons.reload, if (loading) "Stop loading" else "Reload", true, m, first, onReload) }
    val bookmark = @Composable { m: Modifier -> Tile(Icons.bookmark, "Bookmark", if (saved) "Saved" else "Not saved", saved, m, onBookmark) }
    val toBack = @Composable { m: Modifier -> ActTile(Icons.back, "Back", back, m, null, onBack) }
    val toForward = @Composable { m: Modifier -> ActTile(FireIcons.forward, "Forward", forward, m, null, onForward) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // all four stand in one row, so that the next row is in view, wherever their words fit; else two by two
        val lines = if (fourFit((maxWidth - 30.dp) / 4)) listOf(listOf(reload, bookmark, toBack, toForward)) else listOf(listOf(reload, bookmark), listOf(toBack, toForward))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            lines.forEach { line -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { line.forEach { it(Modifier.weight(1f)) } } }
        }
    }
}

/**
 * Whether the words of the four fit in tiles [wide] each: no word is cut or broken, a name has two lines at most. It counts what a tile can say later
 * too (Stop loading, Not saved), so nothing moves when a page starts or ends loading.
 */
@Composable
private fun fourFit(wide: Dp): Boolean {
    val measure = rememberTextMeasurer()
    val density = LocalDensity.current
    val name = fireText(FireType.BUTTON, Color.Black, FontWeight.SemiBold)
    val tile = fireText(FireType.QUICK, Color.Black, FontWeight.SemiBold)
    val state = fireText(FireType.CAPS, Color.Black)
    return remember(wide, density, name, tile, state) {
        fun width(words: String, style: TextStyle) = with(density) { measure.measure(words, style, maxLines = 1).size.width.toDp() }
        // what the kit's row and tile leave beside the icon: 16 at each side, 18 and 12; 14 at each side, 20 and 12, with larger letters less air
        val row = wide - 62.dp
        val toggle = wide - (if (density.fontScale > 1f) 46.dp else 60.dp)
        listOf("Reload", "Stop", "loading", "Back", "Forward").all { width(it, name) <= row } &&
            width("Bookmark", tile) <= toggle && listOf("Saved", "Not saved").all { width(it, state) + 12.dp <= toggle }
    }
}

/** A tile that does something and has no state: the kit's row, as high as [Tile]; its name may take two lines, so it stands in the row's free place. Greyed it can have the focus, but A does nothing. */
@Composable
private fun ActTile(icon: List<String>, title: String, enabled: Boolean, modifier: Modifier, focusRequester: FocusRequester?, onClick: () -> Unit) {
    FocusBox(
        onClick, modifier.then(if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.4f }), focusRequester = focusRequester, enabled = enabled, plain = true,
        onFocus = { if (enabled) menuHints("A" to "Select", "B" to "Back") else menuHints("B" to "Back") },
    ) {
        val fire = LocalFire.current
        val on = LocalItemFocused.current
        val anim = LocalAnim.current
        FireQuickRow("", fire, on, Modifier.height(fireTileHeight()), animate = anim, trailing = {}, leading = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                // as the kit draws them in this row
                FireIcon(icon, fireInk(on, fire.onFocusAccent, fire.text, anim), size = 18.dp, stroke = 2f)
                BasicText(title, style = fireText(FireType.BUTTON, fireInk(on, fire.onFocus, fire.text, anim), FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        })
    }
}

/** The page's zoom: − and + beside the level, as L2 and R2 do on the controller. A greyed button does nothing, so it has no hint. */
@Composable
fun ZoomRow(zoom: Float, controller: Boolean, onZoom: (Float) -> Unit) {
    val fire = LocalFire.current
    @Composable fun part(enabled: Boolean, to: Float) = rememberFocusItem(
        { onZoom(to) }, enabled = enabled, onFocus = { if (enabled) menuHints("A" to "Select", "B" to "Back") else menuHints("B" to "Back") },
    )
    val less = part(zoom > 1.01f, (zoom / 1.25f).coerceAtLeast(1f))
    val more = part(zoom < 4.99f, (zoom * 1.25f).coerceAtMost(5f))
    val grey = Modifier.graphicsLayer { alpha = 0.4f }
    FireQuickRow("Zoom", fire, false, icon = Icons.zoom, sub = if (controller) "L2 and R2 on the page" else "Or pinch", trailing = {
        FireStepper(
            "${(zoom * 100).roundToInt()}%", fire, minusModifier = if (zoom > 1.01f) less.modifier else grey.then(less.modifier),
            plusModifier = if (zoom < 4.99f) more.modifier else grey.then(more.modifier), minusFocused = less.focused, plusFocused = more.focused,
        )
    })
}

/** "de" → "German", in the phone's language. */
fun langName(tag: String): String = runCatching { java.util.Locale.forLanguageTag(tag).getDisplayLanguage(java.util.Locale.getDefault()) }
    .getOrNull()?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() } ?: tag

// ---- Quick settings ----

@Composable
private fun QuickTab(a: MainActivity, first: FocusRequester) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    @Suppress("UNUSED_VARIABLE") val t = tick
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    SliderRow(Icons.sun, "Brightness", a.brightness(), first, { a.sliderCancel = it }) { a.setBrightness(it) }
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    SliderRow(Icons.volume, "Volume", am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max, null, { a.sliderCancel = it }) { v ->
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, (v * max + 50) / 100, 0) }
    }
    // two in a row, as in Hearth
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val wifi = wifiState(ctx)
        Tile(Icons.wifi, "Wi-Fi", wifi ?: "Off", wifi != null, Modifier.weight(1f)) {
            a.startSafe(Intent(Settings.Panel.ACTION_WIFI))
        }
        val bt = bluetoothOn(ctx)
        Tile(Icons.bluetooth, "Bluetooth", if (bt) "On" else "Off", bt, Modifier.weight(1f)) { a.startSafe(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val dnd = nm != null && nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        Tile(Icons.moon, "Do not disturb", if (dnd) "On" else "Off", dnd, Modifier.weight(1f)) {
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(if (dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                tick++
            } else {
                // no message: Android's own screen opens over it at once
                a.startSafe(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
        val locked = a.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED
        Tile(Icons.rotate, "Rotation lock", if (locked) "On" else "Off", locked, Modifier.weight(1f)) {
            a.requestedOrientation = if (locked) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_LOCKED
            tick++
        }
    }
    val awake = a.keepAwake
    Tile(Icons.eye, "Keep awake", if (awake) "On" else "Off", awake, Modifier.fillMaxWidth()) {
        a.keepAwake = !awake
        if (a.keepAwake) a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tick++
    }
    QRow("Android settings", icon = Icons.phone, chevron = true) { a.startSafe(Intent(Settings.ACTION_SETTINGS)) }
}

private fun wifiState(ctx: Context): String? {
    val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return null
    val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
    if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) return "Connected"
    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
    return if (runCatching { wm?.isWifiEnabled == true }.getOrDefault(false)) "On" else null
}

private fun bluetoothOn(ctx: Context): Boolean =
    runCatching { ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)

/** Hearth's quick-settings tile, the kit's: a lit ember for on, a coal for off. */
@Composable
fun Tile(icon: List<String>, title: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FocusBox(onClick, modifier, plain = true, onFocus = { menuHints("A" to "Select", "B" to "Back") }) {
        FireToggleTile(icon, title, sub, on, LocalFire.current, LocalItemFocused.current, Modifier.fillMaxWidth(), animate = LocalAnim.current)
    }
}

/**
 * Hearth's slider card. A starts changing it, left and right move it in steps of 5, A keeps the new value, B puts the old one
 * back ([onCancel] gets what does that). While it is being changed it has a handle. A finger can tap or drag the track.
 */
@Composable
fun SliderRow(icon: List<String>, title: String, start: Int, focus: FocusRequester?, onCancel: ((() -> Unit)?) -> Unit, onChange: (Int) -> Unit) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    var value by remember { mutableIntStateOf(start.coerceIn(0, 100)) }
    var editing by remember { mutableStateOf(false) }
    var before by remember { mutableIntStateOf(value) }
    fun set(v: Int) { value = v.coerceIn(0, 100); onChange(value) }
    fun stop() { editing = false; onCancel(null); menuHints("A" to "Change", "B" to "Back") }
    val here = focus ?: remember { FocusRequester() }
    FocusBox(
        {
            // a finger only selects the row: it changes the value on the bar, and would have no way to confirm
            if (MainActivity.instance?.byFinger == true) here.tryFocus()
            else if (!editing) {
                before = value; editing = true
                onCancel { set(before); stop() }
                menuHints("\u25C0\u25B6" to "Change", "A" to "Confirm", "B" to "Cancel")
            }
        },
        Modifier.fillMaxWidth().heightIn(min = 60.dp).onPreviewKeyEvent { e ->
            if (!editing) return@onPreviewKeyEvent false
            val down = e.type == KeyEventType.KeyDown
            when (e.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { if (down) { Sounds.step(value > 0); set(value - 5) }; true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { if (down) { Sounds.step(value < 100); set(value + 5) }; true }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> true
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { if (!down) { Sounds.select(); stop() }; true }
                else -> false
            }
        },
        RoundedCornerShape(18.dp), LocalPal.current.btn, here, onFocus = { menuHints("A" to "Change", "B" to "Back") },
    ) {
        val on = LocalItemFocused.current
        val p = LocalPal.current
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            FireIcon(icon, fireInk(on, fire.onFocusAccent, fire.text, anim), size = 20.dp, stroke = 2f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row {
                    BasicText(title, Modifier.weight(1f), style = fireText(FireType.HINT, p.text, FontWeight.SemiBold), maxLines = 1)
                    BasicText(if (editing) "$value%  ·  ${LocalLook.current.confirmLetter} to confirm" else "$value%", style = fireText(FireType.HINT, if (editing) p.accent else p.sub, FontWeight.SemiBold), maxLines = 1)
                }
                BoxWithConstraints(
                    Modifier.fillMaxWidth().height(22.dp)
                        .pointerInput(Unit) { detectTapGestures { o -> set((o.x / size.width * 100).roundToInt()) } }
                        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> set((change.position.x / size.width * 100).roundToInt()) } },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    FireBarTrack(value / 100f, fire, p.sub.copy(alpha = 0.25f))
                    if (editing) Box(
                        Modifier.offset(x = (maxWidth - 18.dp) * (value / 100f)).size(18.dp).clip(CircleShape).background(fire.accent).border(3.dp, fire.focusFill, CircleShape),
                    )
                }
            }
        }
    }
}

// ---- Notifications ----

@Composable
private fun NotificationsTab(a: MainActivity, first: FocusRequester) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    var focusUsed = false
    fun req(): FocusRequester? = if (!focusUsed) { focusUsed = true; first } else null
    Notifs.media?.let { m -> MediaCard(m, req()) }
    Notifs.items.forEach { n ->
        NotifRow(n, req(), onDismiss = { Notifs.dismiss(n.key) }) { if (!Notifs.open(a, n)) a.toast("${n.app} could not be opened", ok = false); a.leaveMenu() }
    }
    if (Notifs.items.isNotEmpty()) {
        HButton({ Sounds.back(); Notifs.clearAll() }, Modifier.fillMaxWidth().height(44.dp), label = "Clear all", icon = Icons.close, onFocus = { menuHints("A" to "Clear all", "B" to "Back") })
    } else if (Notifs.media == null) {
        MenuText("No notifications")
    }
}

/** A line of text between the rows. */
@Composable
private fun MenuText(text: String) = BasicText(text, style = fireText(FireType.SMALL, LocalFire.current.sub))

private val iconCache = HashMap<String, ImageBitmap?>()

@Composable
private fun appIcon(pkg: String): ImageBitmap? {
    val ctx = LocalContext.current
    return remember(pkg) {
        iconCache.getOrPut(pkg) { runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
}

/** "now" in the first minute, then "5 minutes ago", in the phone's language. */
fun ago(whenMs: Long, now: Long = System.currentTimeMillis()): String =
    if (now - whenMs < 60_000L) "now"
    else android.text.format.DateUtils.getRelativeTimeSpanString(whenMs, now, android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()

/** A notification and the round X beside it. A opens it, X or a swipe dismisses it. */
@Composable
fun NotifRow(n: NItem, focus: FocusRequester?, onDismiss: () -> Unit, onOpen: () -> Unit) {
    var drag by remember(n.key) { mutableFloatStateOf(0f) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val width = constraints.maxWidth.toFloat()
            FocusBox(
                onOpen,
                Modifier.fillMaxWidth().heightIn(min = 56.dp).offset { IntOffset(drag.roundToInt(), 0) }
                    .pointerInput(n.key) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (kotlin.math.abs(drag) > width * 0.4f) { Sounds.back(); onDismiss() } else drag = 0f },
                            onDragCancel = { drag = 0f },
                        ) { _, d -> drag += d }
                    },
                RoundedCornerShape(18.dp), LocalPal.current.btn, focus,
                onFocus = { menuHints("A" to "Open", "X" to "Dismiss", "B" to "Back", remove = onDismiss) },
            ) {
                // dark on the cream of focus
                val p = LocalPal.current
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val icon = appIcon(n.pkg)
                    val (tile, letter) = letterTile(p, LocalFire.current)
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).then(if (icon == null) Modifier.background(tile) else Modifier), contentAlignment = Alignment.Center) {
                        if (icon != null) Image(icon, null, Modifier.size(32.dp))
                        else BasicText(n.app.take(1).uppercase(), style = fireText(FireType.HINT, letter, FontWeight.Bold))
                    }
                    Column(Modifier.weight(1f)) {
                        Row {
                            BasicText(n.app, Modifier.weight(1f), style = fireText(FireType.CAPS, p.sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(ago(n.whenMs), style = fireText(FireType.CAPS, p.sub), maxLines = 1)
                        }
                        BasicText(if (n.hidden) "Contents hidden" else n.title, style = fireText(FireType.HINT, p.text, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!n.hidden && n.text.isNotBlank()) BasicText(n.text, style = fireText(FireType.SMALL, p.sub), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        HButton({ Sounds.back(); onDismiss() }, icon = Icons.close, onFocus = { menuHints("A/X" to "Dismiss", "B" to "Back", remove = onDismiss) })
    }
}

/** What is playing, in the look of Hearth's card. The focus starts on play and pause. */
@Composable
private fun MediaCard(m: MediaInfo, focus: FocusRequester?) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(m) { while (m.playing) { now = SystemClock.elapsedRealtime(); delay(1000) } }
    val gone = if (m.playing) ((now - m.at).coerceAtLeast(0) * m.speed).toLong() else 0L
    MediaView(m, if (m.dur > 0) (m.pos + gone).coerceIn(0L, m.dur) else 0L, focus, { Notifs.previous() }, { Notifs.playPause() }, { Notifs.next() })
}

/** The music card from its data alone, so the pictures can draw it too: the app, the title, how far it is ([pos]) and the three buttons. */
@Composable
fun MediaView(m: MediaInfo, pos: Long, focus: FocusRequester?, onPrevious: () -> Unit, onPlay: () -> Unit, onNext: () -> Unit) {
    val fire = LocalFire.current
    val small = fireText(FireType.CAPS, fire.sub)
    Column(Modifier.fillMaxWidth().fireGlass(fire, RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(fire.bg), contentAlignment = Alignment.Center) {
                val art = m.art
                if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else FireIcon(FireIcons.music, fire.sub, size = 24.dp)
            }
            Column(Modifier.weight(1f)) {
                Row {
                    BasicText(m.app, Modifier.weight(1f), style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(if (m.playing) "Now playing" else "Paused", Modifier.padding(start = 8.dp), style = small, maxLines = 1)
                }
                BasicText(m.title, style = fireText(FireType.HINT, fire.text, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (m.artist.isNotBlank()) BasicText(m.artist, style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (m.dur > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(clock(pos), style = small, maxLines = 1)
            FireBarTrack(pos.toFloat() / m.dur, fire, fire.text.copy(alpha = 0.16f), Modifier.weight(1f), height = 4.dp)
            BasicText(clock(m.dur), style = small, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            MediaKey(FireIcons.previous, "Back", onClick = onPrevious)
            MediaKey(if (m.playing) FireIcons.pause else playIcon, if (m.playing) "Pause" else "Play", main = true, focus = focus, onClick = onPlay)
            MediaKey(FireIcons.next, "Next", onClick = onNext)
        }
    }
}

/** A round button of the music card. The [main] one, play and pause, is in the accent without the focus; with it, every one is cream. */
@Composable
private fun MediaKey(icon: List<String>, label: String, main: Boolean = false, focus: FocusRequester? = null, onClick: () -> Unit) {
    val fire = LocalFire.current
    FocusBox(
        onClick, Modifier.size(if (main) 46.dp else 44.dp), CircleShape, LocalPal.current.btn, focus, { menuHints("A" to "Select", "B" to "Back") }, Alignment.Center,
        restLook = if (main) Modifier.background(fire.accent, CircleShape) else null,
    ) {
        FireIcon(icon, if (main) fireInk(LocalItemFocused.current, fire.onFocus, fire.onAccent, LocalAnim.current) else LocalPal.current.text, size = if (main) 20.dp else 18.dp, stroke = 2f, label = label)
    }
}

// Hearth's play icon of the music card, slimmer than the kit's
private val playIcon = listOf("M8 5l11 7-11 7z")

/** 65000 → "1:05". */
private fun clock(ms: Long): String = (ms / 1000).coerceAtLeast(0).let { s -> "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }
