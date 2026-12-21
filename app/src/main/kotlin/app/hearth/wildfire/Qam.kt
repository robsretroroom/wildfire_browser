package app.hearth.wildfire

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** The tabs of the quick menu, as in Hearth: the page, quick settings and notifications. */
enum class QamTab(val label: String, val icon: List<String>) {
    PAGE("Page", Icons.page), QUICK("Quick settings", Icons.quick), NOTIFICATIONS("Notifications", Icons.bell)
}

/**
 * Hearth's Quick Access Menu. Sideways: a panel from the right with the tab rail on the right edge. A phone held upright: a sheet
 * from the bottom (78% of the height) with the rail on top. Touching the dark part beside it closes it. B in a list goes back to
 * the rail, B on the rail closes.
 */
@Composable
fun QuickMenu(a: MainActivity) {
    val p = LocalPal.current
    val compact = LocalCompact.current
    val rail = remember { QamTab.entries.associateWith { FocusRequester() } }
    val listFirst = remember { FocusRequester() }
    LaunchedEffect(Unit) { listFirst.tryFocus() }
    a.qamRail = { rail[a.qamTab]?.tryFocus() }
    val veil = if (p.dark) Color.Black.copy(alpha = 0.55f) else p.bg.copy(alpha = 0.6f)
    // as in Hearth's quick menu: pulls the controller in, keeps it inside, and takes it back when a row it was on disappears
    val trap = rememberTrap(hold = true) { a.dialog == null && a.overlay == Overlay.MENU }
    BoxWithConstraints(Modifier.fillMaxSize().then(trap).background(veil).tap { a.close() }) {
        val railButtons: @Composable () -> Unit = {
            QamTab.entries.forEach { t ->
                RailButton(t, t == a.qamTab, t == QamTab.NOTIFICATIONS && Notifs.items.isNotEmpty(), rail.getValue(t)) {
                    a.qamTab = t
                    a.qamInRail = true
                }
            }
        }
        val body: @Composable (Modifier) -> Unit = { m ->
            Column(m) {
                if (!compact) Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp), horizontalArrangement = Arrangement.End) { StatusBar() }
                Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    val (title, sub) = qamHeader(a)
                    T(title, size = 22, weight = FontWeight.SemiBold, maxLines = 1)
                    if (sub.isNotEmpty()) SubLabel(sub, Modifier.padding(top = 2.dp), maxLines = 1)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (a.qamTab) {
                        QamTab.PAGE -> PageTab(a, listFirst)
                        QamTab.QUICK -> QuickTab(a, listFirst)
                        QamTab.NOTIFICATIONS -> NotificationsTab(a, listFirst)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                HintBar(a.qamHints, side = 18.dp)
            }
        }
        if (compact) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.78f)
                    .lift(16.dp, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(p.surface).solid(),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) { railButtons() }
                body(Modifier.weight(1f))
            }
        } else {
            val w = minOf(410.dp, maxWidth * 0.62f)
            Row(
                Modifier.align(Alignment.CenterEnd).width(w).fillMaxHeight()
                    .lift(16.dp, RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
                    .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)).background(p.surface).solid(),
            ) {
                body(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(64.dp).padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    railButtons()
                }
            }
        }
    }
}

private fun qamHeader(a: MainActivity): Pair<String, String> {
    val t = a.browser.tab
    return when (a.qamTab) {
        QamTab.PAGE -> "Page" to if (t == null || t.isStart) "Start page" else listOf(host(t.url), "${t.blocked} blocked").joinToString(" · ")
        QamTab.QUICK -> "Quick settings" to "Opened from Wildfire"
        QamTab.NOTIFICATIONS -> "Notifications" to when {
            !Notifs.connected -> "Needs notification access"
            Notifs.items.isEmpty() -> "Nothing new"
            else -> "${Notifs.items.size} waiting"
        }
    }
}

@Composable
private fun RailButton(t: QamTab, active: Boolean, dot: Boolean, focus: FocusRequester, onClick: () -> Unit) {
    val p = LocalPal.current
    FocusBox(onClick, Modifier.size(44.dp), CircleShape, if (active) p.accent else p.btn, focus, contentAlignment = Alignment.Center,
        onFocus = { MainActivity.instance?.let { it.qamInRail = true; it.qamHints = listOf("A" to "Open", "B" to "Close") } }) {
        SvgIcon(t.icon, size = 22.dp, color = if (active) p.onAccent else p.sub)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(9.dp).clip(CircleShape).background(if (active) p.onAccent else p.accent))
    }
}

/** Hearth's quick-menu row: an icon, a title, an optional line under it, a value or an arrow on the right. */
@Composable
fun QRow(
    title: String, sub: String? = null, value: String? = null, icon: List<String>? = null, chevron: Boolean = false,
    danger: Boolean = false, focusRequester: FocusRequester? = null, enabled: Boolean = true, onClick: () -> Unit,
) {
    val p = LocalPal.current
    val fg = if (danger) Color.White else if (enabled) p.text else p.sub
    val faint = if (danger) Color.White.copy(alpha = 0.8f) else p.sub
    FocusBox(
        onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), RoundedCornerShape(14.dp), if (danger) Danger else p.btn, focusRequester,
        onFocus = { MainActivity.instance?.let { it.qamInRail = false; it.qamHints = listOf("A" to "Select", "B" to "Back") } },
        enabled = enabled,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) SvgIcon(icon, size = 20.dp, color = fg)
            Column(Modifier.weight(1f)) {
                T(title, size = 15, color = fg, weight = FontWeight.Medium, maxLines = 1)
                if (sub != null) T(sub, size = 12, color = faint, maxLines = 2)
            }
            if (value != null) T(value, size = 13, color = faint, maxLines = 1)
            if (chevron) SvgIcon(Icons.chevron, size = 16.dp, color = faint)
        }
    }
}

// ---- Page ----

@Composable
private fun PageTab(a: MainActivity, first: FocusRequester) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val t = a.browser.tab
    val page = t != null && !t.isStart
    QRow("Wildfire settings", icon = Icons.settings, chevron = true, focusRequester = first) { a.close(); a.openSettings() }
    t?.app?.let { (name, intent) ->
        QRow("Open in $name", "This page has its own app", icon = Icons.app) { a.close(); runCatching { a.startActivity(intent) }.onFailure { a.toast("$name could not open it") } }
    }
    if (page) {
        val tab = t!!
        if (tab.canBack) QRow("Back", icon = Icons.back) { tab.session.goBack(); a.close() }
        if (tab.canForward) QRow("Forward", icon = Icons.forward) { tab.session.goForward(); a.close() }
        if (tab.loading) QRow("Stop loading", icon = Icons.close) { tab.session.stop(); a.close() }
        else QRow("Reload", icon = Icons.reload) { tab.session.reload(); a.close() }
        val saved = a.prefs.bookmarks.any { it.url == tab.url }
        QRow(if (saved) "Remove from bookmarks" else "Save to bookmarks", icon = Icons.star) { a.toggleBookmark() }
        QRow("Find in page", if (a.controller) "Or hold X on the page" else null, icon = Icons.find) { a.close(); a.openFind() }
        QRow("Reader view", "The text of the page, without the rest", icon = Icons.reader) { a.close(); a.readerView() }
        ZoomRow(a, tab)
        QRow(
            if (tab.translated) "Show the original" else "Translate page",
            if (tab.translated) null else "On this device, nothing is sent anywhere",
            tab.pageLang?.let { langName(it) }, Icons.translate,
        ) { a.close(); a.browser.translate(tab) { a.toast(it) } }
        QRow("Desktop site", "Remembered for ${host(tab.url)}", if (tab.desktop) "On" else "Off", Icons.desktop) { a.browser.setDesktop(tab, !tab.desktop); a.close() }
        if (a.hasGamepad()) {
            QRow("Controller to the page", "For web games. Hold Select to get it back", if (a.prefs.isPad(host(tab.url))) "On" else "Off", Icons.pad) {
                a.setPad(tab, !a.prefs.isPad(host(tab.url))); a.close()
            }
        }
        QRow("Share", icon = Icons.share) { a.share() }
        QRow("Add to home screen", icon = Icons.home) { a.addShortcut() }
    }
    QRow("New private tab", "No history, cookies go when it closes", icon = Icons.mask) { a.newTab(true) }
    QRow("History", icon = Icons.history, chevron = true) { a.close(); a.dialog = Dlg.History }
    val running = Downloads.items.count { it.state == DState.RUNNING }
    QRow("Downloads", if (running > 0) "$running running" else null, icon = Icons.download, chevron = true) { a.close(); a.dialog = Dlg.Downloads }
    QRow("Text size", "Of every page", "${a.prefs.textSize}%", Icons.text) {
        a.dialog = Dlg.Pick("Text size", textSizes.map { "$it%" }, textSizes.indexOf(a.prefs.textSize)) { i -> a.setTextSize(textSizes[i]) }
    }
}

/** The page's zoom: − and + beside the level, as L2 and R2 do on the controller. */
@Composable
private fun ZoomRow(a: MainActivity, tab: Tab) {
    val p = LocalPal.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(p.btn).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SvgIcon(Icons.zoom, size = 20.dp)
        Column(Modifier.weight(1f)) {
            T("Zoom", size = 15, weight = FontWeight.Medium, maxLines = 1)
            T(if (a.controller) "L2 and R2 on the page" else "Or pinch", size = 12, color = p.sub, maxLines = 1)
        }
        val hints = { a.qamInRail = false; a.qamHints = listOf("A" to "Select", "B" to "Back") }
        HButton({ a.zoomTo(tab, (tab.zoom / 1.25f).coerceAtLeast(1f)) }, icon = Icons.minus, enabled = tab.zoom > 1.01f, onFocus = hints)
        T("${(tab.zoom * 100).roundToInt()}%", Modifier.widthIn(min = 48.dp), 15, weight = FontWeight.Medium, maxLines = 1)
        HButton({ a.zoomTo(tab, (tab.zoom * 1.25f).coerceAtMost(5f)) }, icon = Icons.plus, enabled = tab.zoom < 4.99f, onFocus = hints)
    }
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
    SliderRow(a, Icons.sun, "Brightness", a.brightness(), first) { a.setBrightness(it) }
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    SliderRow(a, Icons.volume, "Volume", am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max, null) { v ->
        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, (v * max + 50) / 100, 0) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val wifi = wifiState(ctx)
        Tile(Icons.wifi, "Wi-Fi", wifi ?: "Off", wifi != null, Modifier.weight(1f)) {
            a.startSafe(if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        val bt = bluetoothOn(ctx)
        Tile(Icons.bluetooth, "Bluetooth", if (bt) "On" else "Off", bt, Modifier.weight(1f)) { a.startSafe(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val dnd = nm != null && nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        Tile(Icons.moon, "Do not disturb", if (dnd) "On" else "Off", dnd, Modifier.weight(1f)) {
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(if (dnd) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                tick++
            } else {
                a.toast("Allow Wildfire to change Do not disturb")
                a.startSafe(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val locked = a.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED
        Tile(Icons.rotate, "Rotation", if (locked) "Locked" else "Auto", locked, Modifier.weight(1f)) {
            a.requestedOrientation = if (locked) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_LOCKED
            tick++
        }
        Tile(Icons.theme, "Theme", if (a.prefs.matchHearth) "From Hearth" else themeNames[a.prefs.themeIndex.coerceIn(0, 3)], false, Modifier.weight(1f)) {
            if (a.prefs.matchHearth) a.toast("Match Hearth is on: Hearth sets the theme")
            else { a.prefs.themeIndex = (a.prefs.themeIndex + 1) % themeNames.size; a.updateLook() }
        }
        val awake = a.keepAwake
        Tile(Icons.eye, "Keep awake", if (awake) "On" else "Off", awake, Modifier.weight(1f)) {
            a.keepAwake = !awake
            if (a.keepAwake) a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else a.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    BatteryCard(ctx)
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

/** Hearth's quick-settings tile: accent when on. */
@Composable
private fun Tile(icon: List<String>, title: String, sub: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val fg = if (on) p.onAccent else p.text
    FocusBox(onClick, modifier.height(104.dp), RoundedCornerShape(14.dp), if (on) p.accent else p.btn, contentAlignment = Alignment.TopStart,
        onFocus = { MainActivity.instance?.let { it.qamInRail = false; it.qamHints = listOf("A" to "Select", "B" to "Back") } }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SvgIcon(icon, size = 20.dp, color = fg)
            T(title, size = 13, color = fg, weight = FontWeight.SemiBold, maxLines = 2)
            T(sub, size = 12, color = fg.copy(alpha = 0.78f), maxLines = 1)
        }
    }
}

/**
 * Hearth's slider card. A starts changing it, left and right move it in steps of 5, A keeps the new value, B puts the old one
 * back. A finger can tap or drag the track.
 */
@Composable
private fun SliderRow(a: MainActivity, icon: List<String>, title: String, start: Int, focus: FocusRequester?, onChange: (Int) -> Unit) {
    val p = LocalPal.current
    var value by remember { mutableIntStateOf(start.coerceIn(0, 100)) }
    var editing by remember { mutableStateOf(false) }
    var before by remember { mutableIntStateOf(value) }
    fun set(v: Int) { value = v.coerceIn(0, 100); onChange(value) }
    FocusBox(
        { if (!editing) { before = value; editing = true; a.sliderCancel = { set(before); editing = false } } },
        Modifier.fillMaxWidth().heightIn(min = 60.dp).onPreviewKeyEvent { e ->
            if (!editing) return@onPreviewKeyEvent false
            val down = e.type == KeyEventType.KeyDown
            when (e.nativeKeyEvent.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { if (down) set(value - 5); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { if (down) set(value + 5); true }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> true
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { if (!down) { editing = false; a.sliderCancel = null }; true }
                else -> false
            }
        },
        RoundedCornerShape(14.dp), p.btn, focus,
        onFocus = { MainActivity.instance?.let { it.qamInRail = false; it.qamHints = listOf("A" to "Change", "B" to "Back") } },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SvgIcon(icon, size = 22.dp)
            Column(Modifier.weight(1f)) {
                Row {
                    T(title, Modifier.weight(1f), 14, weight = FontWeight.Medium, maxLines = 1)
                    T(if (editing) "$value%  ·  A to confirm" else "$value%", size = 13, color = if (editing) p.accent else p.sub, maxLines = 1)
                }
                BoxWithConstraints(
                    Modifier.fillMaxWidth().height(24.dp)
                        .pointerInput(Unit) { detectTapGestures { o -> set((o.x / size.width * 100).roundToInt()) } }
                        .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> set((change.position.x / size.width * 100).roundToInt()) } },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val frac = value / 100f
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.line))
                    Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.accent))
                    val knob = if (editing) 20.dp else 16.dp
                    Box(
                        Modifier.offset(x = (maxWidth - knob) * frac).size(knob).clip(CircleShape).background(p.btn)
                            .border(2.dp, p.accent, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryCard(ctx: Context) {
    val p = LocalPal.current
    val level = batteryLevel(ctx)
    val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val charging = bm?.isCharging == true
    val left = if (charging && Build.VERSION.SDK_INT >= 28) bm?.computeChargeTimeRemaining() ?: -1L else -1L
    val text = when {
        !charging -> "On battery"
        left > 0 -> "Charging · full in ${(left / 60000).coerceAtLeast(1)} min"
        else -> "Charging"
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.btn).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SvgIcon(Icons.battery, size = 20.dp)
        if (level >= 0) T("$level%", size = 18, weight = FontWeight.SemiBold)
        SubLabel(text, maxLines = 1)
    }
}

// ---- Notifications ----

@Composable
private fun NotificationsTab(a: MainActivity, first: FocusRequester) {
    val ctx = LocalContext.current
    if (!Notifs.hasAccess(ctx) || !Notifs.connected) {
        SubLabel("Wildfire can show the notifications of your other apps here, as Hearth does. Nothing is stored or sent anywhere.", size = 14)
        if (Build.VERSION.SDK_INT >= 33) {
            QRow("Allow restricted settings", "Android 13 and newer: App info › ⋮ › Allow restricted settings", icon = Icons.lock, focusRequester = first) {
                a.startSafe(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
            }
        }
        QRow("Turn on Wildfire", "Notification access, in Android's settings", icon = Icons.bell, chevron = true,
            focusRequester = if (Build.VERSION.SDK_INT >= 33) null else first) {
            a.startSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        return
    }
    var focusUsed = false
    fun req(): FocusRequester? = if (!focusUsed) { focusUsed = true; first } else null
    Notifs.media?.let { m -> MediaCard(m, req()) }
    Notifs.items.forEach { n -> NotifRow(a, n, req()) }
    if (Notifs.items.isNotEmpty()) {
        HButton({ Notifs.clearAll() }, Modifier.fillMaxWidth().height(44.dp), label = "Clear all", kind = Kind.Danger)
    } else if (Notifs.media == null) {
        SubLabel("No notifications", Modifier.padding(6.dp), 15)
    }
}

private val iconCache = HashMap<String, ImageBitmap?>()

@Composable
private fun appIcon(pkg: String): ImageBitmap? {
    val ctx = LocalContext.current
    return remember(pkg) {
        iconCache.getOrPut(pkg) { runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
}

@Composable
private fun NotifRow(a: MainActivity, n: NItem, focus: FocusRequester?) {
    val p = LocalPal.current
    var drag by remember(n.key) { mutableFloatStateOf(0f) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val width = constraints.maxWidth.toFloat()
            FocusBox(
                { if (!Notifs.open(a, n)) a.toast("${n.app} could not be opened"); a.close() },
                Modifier.fillMaxWidth().heightIn(min = 56.dp).offset { IntOffset(drag.roundToInt(), 0) }
                    .pointerInput(n.key) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (kotlin.math.abs(drag) > width * 0.4f) Notifs.dismiss(n.key) else drag = 0f },
                            onDragCancel = { drag = 0f },
                        ) { _, d -> drag += d }
                    },
                RoundedCornerShape(14.dp), p.btn, focus,
                onFocus = { MainActivity.instance?.let { it.qamInRail = false; it.qamHints = listOf("A" to "Open", "X" to "Dismiss", "B" to "Back") }; MainActivity.removeFocused = { Notifs.dismiss(n.key) } },
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val icon = appIcon(n.pkg)
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(p.surface2), contentAlignment = Alignment.Center) {
                        if (icon != null) Image(icon, null, Modifier.size(32.dp))
                        else T(n.app.take(1).uppercase(), size = 14, weight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Row {
                            T(n.app, Modifier.weight(1f), 11, p.sub, maxLines = 1)
                            T(android.text.format.DateUtils.getRelativeTimeSpanString(n.whenMs, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(), size = 11, color = p.sub, maxLines = 1)
                        }
                        T(if (n.hidden) "Contents hidden" else n.title, Modifier.padding(top = 2.dp), 13, weight = FontWeight.SemiBold, maxLines = 1)
                        if (!n.hidden && n.text.isNotBlank()) T(n.text, size = 12, color = p.sub, maxLines = 2)
                    }
                }
            }
        }
        HButton({ Notifs.dismiss(n.key) }, icon = Icons.close,
            onFocus = { MainActivity.instance?.let { it.qamInRail = false; it.qamHints = listOf("A" to "Dismiss", "B" to "Back") } })
    }
}

@Composable
private fun MediaCard(m: MediaInfo, focus: FocusRequester?) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.btn).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val art = m.art
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(p.surface2)) {
            if (art != null) Image(remember(art) { art.asImageBitmap() }, null, Modifier.size(52.dp))
        }
        Column(Modifier.weight(1f)) {
            T(m.title, size = 15, weight = FontWeight.Medium, maxLines = 1)
            SubLabel(listOf(m.artist, m.app).filter { it.isNotBlank() }.joinToString(" · "), size = 12, maxLines = 1)
        }
        HButton({ Notifs.previous() }, icon = Icons.prev)
        HButton({ Notifs.playPause() }, icon = if (m.playing) Icons.pause else Icons.play, kind = Kind.Primary, focusRequester = focus)
        HButton({ Notifs.next() }, icon = Icons.next)
    }
}
