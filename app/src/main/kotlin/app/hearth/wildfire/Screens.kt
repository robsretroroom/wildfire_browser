package app.hearth.wildfire

import app.hearth.wildfire.firelight.FireField
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import app.hearth.wildfire.firelight.FireScrim
import app.hearth.wildfire.firelight.fireSolid
import app.hearth.wildfire.firelight.FireContent
import app.hearth.wildfire.firelight.FireStillKeep
import app.hearth.wildfire.firelight.LocalFireContent
import app.hearth.wildfire.firelight.LocalFireSeeThrough
import app.hearth.wildfire.firelight.fireTitle
import app.hearth.wildfire.firelight.wildfire.FireSurface
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import app.hearth.wildfire.firelight.FireApp
import app.hearth.wildfire.firelight.FireMark
import app.hearth.wildfire.firelight.FireType
import app.hearth.wildfire.firelight.fireCaps
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import app.hearth.wildfire.firelight.FireBackdrop
import app.hearth.wildfire.firelight.FireButton
import app.hearth.wildfire.firelight.FireButtonStyle
import app.hearth.wildfire.firelight.FireDimMark
import app.hearth.wildfire.firelight.FireStateScreen
import app.hearth.wildfire.firelight.fireCameraSides
import app.hearth.wildfire.firelight.fireClearOfCamera
import app.hearth.wildfire.firelight.fireLongName
import app.hearth.wildfire.firelight.FireBarButton
import app.hearth.wildfire.firelight.FireBottomBar
import app.hearth.wildfire.firelight.FireCameraStrip
import app.hearth.wildfire.firelight.FireFocusKind
import app.hearth.wildfire.firelight.FireIcon
import app.hearth.wildfire.firelight.FireIcons
import app.hearth.wildfire.firelight.FireKeyMessage
import app.hearth.wildfire.firelight.FireMessage
import app.hearth.wildfire.firelight.FireSpec
import app.hearth.wildfire.firelight.fireFocus
import app.hearth.wildfire.firelight.fireFocusFill
import app.hearth.wildfire.firelight.fireGlass
import app.hearth.wildfire.firelight.fireInk
import app.hearth.wildfire.firelight.fireListFade
import app.hearth.wildfire.firelight.fireSideFade
import app.hearth.wildfire.firelight.FireWork
import app.hearth.wildfire.firelight.FireWorkEmber
import app.hearth.wildfire.firelight.rememberFireWork
import app.hearth.wildfire.firelight.markOnFocus
import app.hearth.wildfire.firelight.fireShowsHints
import app.hearth.wildfire.firelight.fireText
import app.hearth.wildfire.firelight.wildfire.FireWildfireHeader
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.PAGE_RADIUS
import app.hearth.wildfire.firelight.wildfire.WILDFIRE_EDGE
import app.hearth.wildfire.firelight.wildfire.fireWildfireEnd
import app.hearth.wildfire.firelight.wildfire.LocalItemFocused
import app.hearth.wildfire.firelight.wildfire.readable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoSession
import kotlin.math.abs
import kotlin.math.roundToInt

private val PillShape = RoundedCornerShape(50)
/** The violet of private tabs. */
val PrivateViolet = Color(0xFFA58BFF)

@Composable
fun BrowserScreen(a: MainActivity) {
    a.composeView = androidx.compose.ui.platform.LocalView.current
    a.focusManager = androidx.compose.ui.platform.LocalFocusManager.current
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
    // typing an address happens in the header, so the header comes back over a video in full screen too
    val addressing = a.dialog is Dlg.Address
    val full = (tab?.fullscreen == true && !addressing) || a.pip
    // the keyboard is open
    val ime = WindowInsets.ime
    val screenDensity = LocalDensity.current
    val keyboardOpen by remember(ime, screenDensity) { derivedStateOf { ime.getBottom(screenDensity) > 0 } }
    // the keyboard takes the D-pad with it, also the release of a press that began before it opened
    LaunchedEffect(keyboardOpen) { a.releasePad() }
    val fire = LocalFire.current
    // where the page sits inside the screen box below, for the cursor: measured from both, as the page is inset in its sheet
    val spots = remember { PageSpots() }
    // over a web page the bars, the sides and the edge below are one frame in the plain background colour, without the warm light
    val framed = !full && tab != null && !tab.isStart
    // one for each tab, whether its bars show or not
    val work = pageWork(tab)
    val saving = downloadsWork()
    // what "See-through menus" shows of a web page, which the engine draws by itself: in memory only, and gone with the menu
    val content = remember(a) { FireContent({ a.pageSeen() }, { give -> a.pagePicture(give) }) }
    val seeThrough = a.settingsVersion.let { a.prefs.glass }
    val overPage = tab != null && !tab.isStart && a.overlay != Overlay.SETTINGS && !a.setup
    val upright = LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }
    val above = WindowInsets.displayCutout.union(WindowInsets.statusBars)
    FireBackdrop(fire) {
    Box(
        Modifier.fillMaxSize().then(if (framed) Modifier.background(fire.bg) else Modifier)
            // keep clear of the camera: upright the strip with the time and battery holds its room; for one at the side see [beside] below
            .then(if (full) Modifier else Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(if (upright) WindowInsetsSides.Bottom else WindowInsetsSides.Vertical))),
    ) {
    // measured without the keyboard: nothing changes its size, or between a phone's and a handheld's layout, when it opens
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The same scaling as Hearth and Cauldron: one layout unit is a fixed share of the SHORT side (about 1/420),
        // so text and buttons keep their physical size upright and sideways, on a handheld and on a phone. See ScaleSpec.
        val base = LocalDensity.current
        // what a camera at the side leaves
        val cut = WindowInsets.displayCutout.let { if (full) 0 else it.getLeft(base, LocalLayoutDirection.current) + it.getRight(base, LocalLayoutDirection.current) }
        val widthPx = with(base) { maxWidth.toPx() } - cut
        val heightPx = with(base) { maxHeight.toPx() }
        val shortDp = minOf(widthPx, heightPx) / base.density
        val ratio = (shortDp / ScaleSpec.REF_SHORT_DP).coerceIn(ScaleSpec.RATIO_MIN, ScaleSpec.RATIO_MAX)
        val pxPerUnit = base.density * ratio * ScaleSpec.FACTOR
        val compact = widthPx / pxPerUnit < ScaleSpec.COMPACT_BELOW
        a.compact = compact
        CompositionLocalProvider(
            // the setup shows the time only held upright
            LocalStrip provides if (compact && !full && (upright || !a.setup)) with(Density(pxPerUnit, 1f)) { maxOf(24.dp, above.getTop(this).toDp()) } else 0.dp,
            LocalCamera provides if (compact && !full && upright) with(Density(pxPerUnit, 1f)) { above.getTop(this).toDp() } else 0.dp,
            LocalFireSeeThrough provides seeThrough,
            LocalFireContent provides content,
            LocalOverPage provides overPage,
            LocalDensity provides Density(pxPerUnit, 1f),
            LocalCompact provides compact,
            LocalController provides a.controller,
            LocalTouched provides a.touched,
            LocalPress provides { key: String -> a.press(key) },
            LocalAnim provides a.animated,
            LocalHaptics provides a.prefs.haptics,
        ) {
        // the keyboard only takes room away: everything ends above it
        // a wide screen held upright, as a tablet's, has no strip: there everything starts below the camera
        Box(Modifier.fillMaxSize().then(if (!full && upright && !compact) Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top)) else Modifier).then(if (full) Modifier else Modifier.imePadding())) {
        // beside the camera, with a small gap, stand the page with its bars, Settings and the setup; what lies over them, as a menu or a window, reaches the edge
        val beside = if (full) Modifier else Modifier.fireClearOfCamera()
        val touchPhone = !fireShowsHints((widthPx / pxPerUnit).dp, a.controller)
        val hidden = a.barsGone && !full && !addressing && tab != null && !tab.isStart
        // while the keyboard is open its buttons are its own, also when typing in a web page; the touch bar's still work there
        val barAway = full || hidden || (keyboardOpen && (addressing || !touchPhone))
        val hintBar = !barAway && !touchPhone && a.prefs.showHints
        // "With the cursor": on a web page the hints lie over its lower edge, so nothing moves when they come and go
        val hintsOver = hintBar && a.prefs.hintMode == HINTS_CURSOR && tab != null && !tab.isStart
        // the bars slide over the page and it keeps its size; while something is typed or searched, and with bars that never go, it ends at them
        val sliding = framed && a.prefs.hideBars && !a.findOpen && !keyboardOpen && !addressing
        remember(sliding) { a.barsSlide.turn(sliding, a.barsGone) }
        // a bar belongs below, whether it is there right now or away
        val barBelow = touchPhone || a.prefs.showHints && a.prefs.hintMode != HINTS_CURSOR
        val hints = @Composable {
            // behind an open window the page's hints go; the window's own stand on top of its dimmed layer (WindowHints)
            val own = if (a.dialog != null) emptyList()
            // with the find bar open X and Y do nothing and B closes it: a hint is only there while its button does something
            else if (a.findOpen) findHints
            else if (tab == null || tab.isStart) startHints(a.prefs.bookmarks.isNotEmpty()) else listOf(
                "A" to (if (a.cursorVisible) "Click" else "Open"), "B" to "Back", "X" to "Address",
                "Y" to "Bookmarks", "Select" to "Menu", "Start" to "Tabs",
            )
            // the app's own button, only on a wide screen; a window and typing an address have none
            // the tab view has its own hints: the page's never stand dimmed behind it
            val shown = if (a.overlay == Overlay.TABS) emptyList() else own
            val button: (@Composable () -> Unit)? = if (compact || a.dialog != null) null else ({ DownloadsButton(saving, Downloads.progress) { a.dialog = Dlg.Downloads } })
            BrowseBar(shown, own = button)
        }
        Box(Modifier.fillMaxSize().then(beside).onGloballyPositioned { spots.screen = it; spots.place(a) }) {
        PageFrame(
            a.barsSlide, sliding, framed = framed, hidden = hidden,
            status = if (!full && compact) ({ PhoneStatus() }) else null,
            header = if (full) null else ({ TopBar(a, tab, work, addressing) { spots.address = it; spots.place(a) } }),
            slim = if (!full && !compact) ({ SlimStrip(tab, work) }) else null,
            // the find bar stands under the header, the page below it (board "Find bar")
            find = if (!full && a.findOpen) ({ FindBar(a) }) else null,
            bar = if (if (sliding) barBelow else !barAway && (touchPhone || hintBar && !hintsOver)) ({ if (touchPhone) TouchBar(a, tab) else hints() }) else null,
        ) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { spots.page = it; spots.place(a) }) {
                AndroidView(
                    factory = { ctx -> PageView(ctx, a).also { a.geckoView = it } },
                    modifier = Modifier.fillMaxSize(),
                    update = { v ->
                        val s = tab?.session
                        if (s != null && v.session !== s) {
                            v.releaseSession()
                            v.setSession(s)
                        }
                        // the page view may only hold Android's focus while a page is what the controller works on: on the start
                        // page, in the setup, the tour, a panel or a dialog it would swallow the D-pad
                        val pageOwns = tab != null && !tab.isStart && a.overlay == Overlay.NONE && !a.menuUp && a.dialog == null && !a.setup && !a.splash && !a.touring
                        if (v.isFocusable != pageOwns) {
                            v.isFocusable = pageOwns
                            v.isFocusableInTouchMode = pageOwns
                            if (!pageOwns && v.hasFocus()) v.clearFocus()
                        }
                    },
                )
                if (tab == null || tab.isStart) StartPage(a)
                // not over a video on the full screen, nor under anything that lies over the page
                else if (tab.bar.ours) PageScrollBar(a, tab, sliding, !tab.fullscreen && !addressing && a.overlay == Overlay.NONE && !a.menuUp && a.dialog == null && !a.setup && !a.splash && !a.touring)
            }
        }

        // the find bar and the tour need their hints: there they are up without the cursor. While a menu, a window or the address bar is open the page ends
        // above the bar, as with "Always": the window's own hints stand on this ground, at once, as the window does
        if (hintsOver) HintsOver(a, a.dialog != null || a.menuUp || a.overlay != Overlay.TABS && a.hintsUp || a.findOpen || a.touring, Modifier.align(Alignment.BottomCenter), slides = a.dialog == null) { hints() }

        // the cursor is drawn over the bars too: with the bars showing it can move onto their buttons and press them
        if (a.cursorVisible && a.overlay == Overlay.NONE && !a.menuUp && tab?.isStart == false) {
            val d = LocalDensity.current
            Box(Modifier.offset(with(d) { (a.pageLeft + a.cursorX).toDp() } - 5.dp, with(d) { (a.pageTop + a.cursorY).toDp() } - 3.dp)) {
                SvgIcon(Icons.cursor, size = 26.dp, color = Color.White, stroke = 1.2f, filled = true)
                SvgIcon(Icons.cursor, size = 26.dp, color = Color(0xFF14161B), stroke = 1.2f)
            }
        }

        if (a.overlay == Overlay.SETTINGS) SettingsScreen(a)
        if (a.setup) SetupScreen(a)
        spots.addressAt?.let { if (addressing) AddressScreen(a, it, if (hintBar) FireSpec.BAR else 0.dp) }
        }
        if (a.overlay == Overlay.TABS) TabsPanel(a)
        // what follows each other, solid or not, shows the page behind it, never the window before it
        if (a.menuUp || a.dialog != null) FireStillKeep(fire, overPage)
        // also while it still slides out
        if (a.menuUp) QuickMenu(a)
        // the hint bar under a dialog: the page's, or the one of Settings; the tab view's stands elsewhere, and the setup has none
        val barUnder = when {
            a.setup || a.overlay == Overlay.TABS -> false
            a.overlay == Overlay.SETTINGS -> !touchPhone
            else -> hintBar
        }
        // a page of its own (the licences, "Wildfire stopped") stands beside the camera too; a window is in the middle, and its dimmed layer reaches the edge
        Box(Modifier.fillMaxSize().then(if (a.dialog is Dlg.Licences || a.dialog is Dlg.Crash) beside else Modifier)) { DialogHost(a, if (barUnder) FireSpec.BAR else 0.dp) }
        // a page of its own has its own bar
        if (barUnder && a.dialog != null && a.dialog !is Dlg.Licences && a.dialog !is Dlg.Crash) Box(Modifier.fillMaxSize().then(beside)) {
            WindowHints(if (addressing) addressHints(a.addressOnRow, a.addressTyped) else a.dialogHints.orEmpty())
        }
        if (a.splash) SetupSplash(a)
        if (a.touring) TourOverlay(a)
        if (a.prefs.diag) DiagLine(a)

        // 12 above whatever bar is there; in the setup 12 above its buttons, which are 56 high and stand 16 above the edge. Without any bar 12 above the page's own edge
        val bare = a.overlay == Overlay.NONE && !a.menuUp && a.dialog == null && !a.setup && (barAway || !touchPhone && !hintBar)
        val place = Modifier.align(Alignment.BottomCenter).padding(bottom = (if (a.setup) SETUP_BUTTONS else if (bare) FireSpec.EDGE else FireSpec.BAR) + FireSpec.EDGE, start = 16.dp, end = 16.dp)
        val closing = a.closing
        if (closing != null) ClosingMessage(closing.b, place) else a.message?.let { m -> FireMessage(m.text, fire, place, ok = m.ok) }
        }
        }
    }
    }
    }
}

/** Where no step back is left: another press closes Wildfire. After B ([b]) it shows the letter printed on it, after Android's back only words. */
@Composable
fun ClosingMessage(b: Boolean, modifier: Modifier = Modifier) {
    val fire = LocalFire.current
    if (b) FireKeyMessage("Press", fire, modifier, key = LocalLook.current.backLetter, after = "again to close Wildfire")
    else FireKeyMessage("Go back again to close Wildfire", fire, modifier)
}

/** How far the setup's large buttons reach up from the lower edge. */
private val SETUP_BUTTONS = 72.dp

/**
 * The screen box, the page and the header's address bar, to give MainActivity the screen's size and the page's place
 * inside it (screenW, screenH, pageLeft, pageTop), and AddressScreen the address bar's ([addressAt], in pixels).
 */
private class PageSpots {
    var screen: androidx.compose.ui.layout.LayoutCoordinates? = null
    var page: androidx.compose.ui.layout.LayoutCoordinates? = null
    var address: androidx.compose.ui.layout.LayoutCoordinates? = null
    var addressAt by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    private var slid = false
    fun place(a: MainActivity) {
        val s = screen ?: return
        // the screen as it is now, without the keyboard's part: how far the cursor can go
        a.screenW = s.size.width.toFloat()
        a.screenH = s.size.height.toFloat()
        if (s.isAttached) s.positionInRoot().let { a.rootLeft = it.x; a.rootTop = it.y }
        address?.let { if (s.isAttached && it.isAttached) addressAt = s.localBoundingBoxOf(it, clipBounds = false) }
        val p = page ?: return
        if (!s.isAttached || !p.isAttached) return
        val at = s.localPositionOf(p, androidx.compose.ui.geometry.Offset.Zero)
        // the page glides under the header: the cursor stays where it is on the screen
        val slides = a.barsSlide.on
        if (slides && slid) a.cursorY += a.pageTop - at.y
        slid = slides
        a.pageLeft = at.x
        a.pageTop = at.y
    }
}

/**
 * The page with its bars. [sliding]: the page keeps its size and the bars slide over it, as [slide] says; its round corners go along with them.
 * Else it stands between the bars: below the [header] or, [hidden], the [slim] strip, and above the [bar] or the edge. [framed]: a web page
 * in Firelight's sheet, 12 from the sides with round corners; without it the start page, and a video in full screen when there is no bar
 * at all. The page is always the same one in all of them, so the web view is never made anew.
 */
@Composable
internal fun PageFrame(
    slide: BarsSlide, sliding: Boolean, framed: Boolean, hidden: Boolean,
    status: (@Composable () -> Unit)?, header: (@Composable () -> Unit)?, slim: (@Composable () -> Unit)?, find: (@Composable () -> Unit)?, bar: (@Composable () -> Unit)?,
    page: @Composable () -> Unit,
) {
    val leaves by remember(slide) { derivedStateOf { slide.out > 0f } }
    val gone by remember(slide) { derivedStateOf { slide.out >= 1f } }
    androidx.compose.ui.layout.Layout(
        content = {
            Box(Modifier.layoutId("page")) { page() }
            // what the bars leave of it, for the tour
            Box(Modifier.layoutId("seen").tourTarget("page"))
            if (status != null) Box(Modifier.layoutId("status")) { status() }
            if (header != null && !(if (sliding) gone else hidden)) Box(Modifier.layoutId("header")) { header() }
            if (slim != null && (if (sliding) leaves else hidden)) Box(Modifier.layoutId("slim")) { slim() }
            if (find != null) Box(Modifier.layoutId("find")) { find() }
            if (bar != null && !(sliding && gone)) Box(Modifier.layoutId("bar")) { bar() }
        },
        modifier = Modifier.fillMaxSize(),
    ) { parts, c ->
        val w = c.maxWidth; val h = c.maxHeight
        val across = androidx.compose.ui.unit.Constraints(minWidth = w, maxWidth = w, maxHeight = h)
        fun part(id: String) = parts.firstOrNull { it.layoutId == id }
        val statusAt = part("status")?.measure(across)
        val headerAt = part("header")?.measure(across)
        val slimAt = part("slim")?.measure(across)
        val findAt = part("find")?.measure(across)
        val barAt = part("bar")?.measure(across)
        val edge = if (framed) WILDFIRE_EDGE.roundToPx() else 0
        val above = statusAt?.height ?: 0
        val high = if (header != null) FireSpec.HEADER.roundToPx() else 0
        val strip = if (slim != null) SLIM_STRIP.roundToPx() else 0
        val low = if (bar != null) FireSpec.BAR.roundToPx() else edge
        val top = if (sliding) above + strip else above + (if (hidden) strip else high) + (findAt?.height ?: 0)
        if (sliding) slide.measured(density, top, above + high - top, low - edge, h - edge)
        fun size(height: Int) = androidx.compose.ui.unit.Constraints.fixed((w - 2 * edge).coerceAtLeast(0), height.coerceAtLeast(0))
        val pageAt = part("page")!!.measure(size(if (sliding) h - edge - top else h - low - top))
        val seenTop = if (sliding) above + high else top
        val seenAt = part("seen")!!.measure(size(h - low - seenTop))
        val round = PAGE_RADIUS.toPx()
        layout(w, h) {
            val y = if (sliding) slide.pageTop.roundToInt() else top
            pageAt.placeWithLayer(edge, y) {
                clip = framed
                shape = if (sliding) Seen(slide.seenTop - y, slide.seenEnd - y, round) else if (framed) RoundedCornerShape(round) else androidx.compose.ui.graphics.RectangleShape
            }
            seenAt.place(edge, seenTop)
            slimAt?.placeWithLayer(0, above) { alpha = if (sliding) (slide.out * 2f - 1f).coerceIn(0f, 1f) else 1f }
            if (headerAt != null) {
                val at = if (sliding) (slide.seenTop - high).roundToInt() else above
                headerAt.placeWithLayer(0, at) {
                    // on a phone it goes behind the time, on a handheld it makes room for the strip: first it fades, then the strip comes, so the two never lie over each other
                    if (sliding && slide.out > 0f) { if (strip > 0) alpha = (1f - slide.out * 2f).coerceIn(0f, 1f) else { clip = true; shape = Seen((above - at).toFloat(), high.toFloat(), 0f) } }
                }
            }
            findAt?.place(0, above + (if (hidden) strip else high))
            barAt?.place(0, if (sliding) (h - low * (1f - slide.out)).roundToInt() else h - low)
            statusAt?.place(0, 0)
        }
    }
}

/** The slim strip's height. */
private val SLIM_STRIP = 28.dp

/** The part of something from [top] to [end], in pixels, with [round] corners. */
private class Seen(private val top: Float, private val end: Float, private val round: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: Density) =
        androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(0f, top, size.width, maxOf(top, end), androidx.compose.ui.geometry.CornerRadius(round)))
}

/** Android's status bar is hidden: on a phone Wildfire shows the time and battery in Firelight's strip beside the camera. */
@Composable
fun PhoneStatus() {
    val (time, battery) = rememberClock()
    FireCameraStrip(time, battery, LocalFire.current, Modifier.underWindow(strip = true))
}

/** While the bars are hidden on a handheld: the site and the clock in a slim strip. */
@Composable
private fun SlimStrip(tab: Tab?, work: FireWork?) = SlimStripView(tab?.url ?: "", tab?.private == true, rememberClock().first, work)

@Composable
internal fun SlimStripView(url: String, private: Boolean, time: String, work: FireWork? = null) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().height(SLIM_STRIP).padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        if (private) { SvgIcon(Icons.mask, size = 14.dp, color = PrivateViolet); Spacer(Modifier.width(6.dp)) }
        // the lock's place is always kept: the ember takes it while a page loads, and the site never moves
        Box(Modifier.size(13.dp), contentAlignment = Alignment.Center) {
            if (work != null) FireWorkEmber(work, LocalFire.current, animate = LocalAnim.current)
            else if (url.startsWith("https://")) SvgIcon(Icons.lock, size = 13.dp, color = p.sub)
        }
        Spacer(Modifier.width(6.dp))
        T(host(url), Modifier.weight(1f), FireType.SMALL, p.sub, maxLines = 1)
        T(time, size = FireType.SMALL, color = p.sub, maxLines = 1)
    }
}

@Composable
private fun TopBar(a: MainActivity, tab: Tab?, work: FireWork?, addressing: Boolean, onAddressAt: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit) {
    BrowseTop(
        tabs = a.browser.tabs.size,
        url = tab?.url,
        isStart = tab == null || tab.isStart,
        private = tab?.private == true,
        blocked = tab?.blocked,
        loading = tab?.loading == true,
        work = work,
        onTabs = { a.openTabs() },
        onAddress = { a.dialog = Dlg.Address },
        onMenu = { a.openMenu() },
        onReload = { if (tab != null) { if (tab.loading) tab.session.stop() else tab.session.reload() } },
        ownField = if (addressing) !a.addressOnRow else null,
        onAddressAt = onAddressAt,
    )
}

/**
 * The browser's header, Firelight's (board "Wildfire — Browsing"): the tabs button with the number of tabs, the address
 * bar with the site, the blocked count and, on a handheld, Reload or Stop, the quick menu button and the clock. Each is
 * the same focus stop as before, with its tour target; only the drawing is the kit's. [time] and [battery] only for
 * pictures. [ownField], not null while an address is typed: AddressView's field lies over the address bar, with the focus
 * or (false) without it. [onAddressAt] tells where the address bar stands.
 */
@Composable
fun BrowseTop(
    tabs: Int,
    url: String?,
    isStart: Boolean,
    private: Boolean,
    blocked: Int?,
    loading: Boolean,
    work: FireWork?,
    onTabs: () -> Unit,
    onAddress: () -> Unit,
    onMenu: () -> Unit,
    onReload: () -> Unit,
    time: String? = null,
    battery: Int? = null,
    ownField: Boolean? = null,
    onAddressAt: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit = {},
) {
    val compact = LocalCompact.current
    val upright = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    val clock = rememberClock()
    val tabsItem = rememberFocusItem(onTabs)
    val addressItem = rememberFocusItem(onAddress)
    val reloadItem = rememberFocusItem(onReload)
    val menuItem = rememberFocusItem(onMenu)
    val focus = when {
        tabsItem.focused -> "tabs"
        reloadItem.focused -> "reload"
        addressItem.focused -> "address"
        menuItem.focused -> "menu"
        else -> null
    }
    val u = url ?: ""
    val rest = u.substringAfter("://").substringAfter('/', "").let { if (it.isEmpty()) "" else "/$it" }
    FireWildfireHeader(
        LocalFire.current,
        tabs = tabs,
        host = if (isStart) "" else host(u),
        path = if (isStart) "" else rest,
        // an upright phone has no room for the blocked count beside "Private": it stays in the quick menu
        blocked = if (isStart || (private && compact && upright)) null else blocked,
        loading = loading,
        work = work,
        time = time ?: clock.first,
        battery = if (time != null) battery else clock.second,
        focus = focus,
        editing = ownField != null,
        ownField = ownField,
        animate = LocalAnim.current,
        modifierOf = { key ->
            when (key) {
                "tabs" -> Modifier.tourTarget("tabs").then(tabsItem.modifier)
                "address" -> Modifier.tourTarget("address").onGloballyPositioned(onAddressAt).then(addressItem.modifier)
                "reload" -> reloadItem.modifier
                "menu" -> Modifier.tourTarget("menu").then(menuItem.modifier)
                else -> Modifier
            }
        },
        isPrivate = private,
        // reload, or stop while loading, inside the address bar: a touch target on a handheld too
        reload = if (!compact && !isStart) loading else null,
        // on a phone Stop is in the bar below
        plainStop = false,
        // turned where the menu comes from below, on 4:3 and square too
        quickIcon = if (compact) FireIcons.quickMenuUpright else FireIcons.quickMenu,
        // on a phone the clock is in the strip beside the camera
        status = !compact,
        side = if (compact) 16.dp else 28.dp,
        placeholder = if (isStart) "Search or type an address" else null,
    )
}

/** The hints of the start page. Without a bookmark the button "Type an address" is there. */
fun startHints(bookmarks: Boolean): List<Pair<String, String>> =
    listOf("A" to (if (bookmarks) "Open" else "Select"), "X" to "Address", "Y" to "Bookmarks", "Select" to "Menu", "Start" to "Tabs")

/**
 * The hint bar of web pages, a part of the frame round them: Wildfire's [own] button at the left, the hints at the right,
 * the same in a normal and in a private tab.
 */
@Composable
fun BrowseBar(hints: List<Pair<String, String>>, own: (@Composable () -> Unit)? = null) {
    val fire = LocalFire.current
    // each hint drawn Wildfire's way, with its tour target and its word to tap; the bar places and drops them
    FireBottomBar(fire, fireHints(hints), side = if (LocalCompact.current) 16.dp else 28.dp, band = false, item = { HintOf(it) }) {
        own?.invoke()
    }
}

/**
 * The hints over the lower edge of a web page ([HINTS_CURSOR]), sliding in from below while [up]: a part of the frame, in its plain colour.
 * [slides] false: there at once, under a window. The page behind keeps its size; the bar brings the page's two round corners with it.
 */
@Composable
internal fun HintsOver(a: MainActivity, up: Boolean, modifier: Modifier, slides: Boolean = true, hints: @Composable () -> Unit) {
    val away by animateFloatAsState(if (up) 0f else 1f, tween(if (slides && LocalAnim.current) 180 else 0), label = "hints")
    val height = with(LocalDensity.current) { FireSpec.BAR.toPx() }
    // the page ends above the lower edge of the screen, so less of it lies under the hints
    val onPage = height - with(LocalDensity.current) { WILDFIRE_EDGE.toPx() }
    SideEffect { a.hintsOver = if (up) onPage else 0f }
    DisposableEffect(Unit) { onDispose { a.hintsOver = 0f } }
    if (away < 1f) Box(modifier.offset { IntOffset(0, (height * away).roundToInt()) }.fireWildfireEnd(LocalFire.current).solid()) { hints() }
}

/** The ember for the page in [tab], one for each tab. A file it saves is no page: with that it starts anew, so it neither lights up nor goes out. */
@Composable
internal fun pageWork(tab: Tab?): FireWork? = androidx.compose.runtime.key(tab, tab?.files) { rememberFireWork(tab?.loading == true, tab?.failed == true) }

/** The ember of the downloads: while files load, and for a moment how they ended. Nothing when they were paused, wait or were taken off the list. */
@Composable
internal fun downloadsWork(): FireWork? {
    val running = Downloads.running
    val ended = Downloads.ended
    val work = rememberFireWork(running, ended == false)
    return if (running || ended != null) work else null
}

/** Wildfire's own button in the bar: only the icon, or while files load the ember with the percent of all together. It opens the downloads. */
@Composable
fun DownloadsButton(work: FireWork?, progress: Float?, onClick: () -> Unit) {
    val item = rememberFocusItem(onClick)
    FireBarButton("Downloads", FireIcons.download, LocalFire.current, item.focused, item.modifier, short = true, work = work, progress = progress, animate = LocalAnim.current)
}

/**
 * The bottom bar on a phone used by touch: Back, Forward, Reload and Bookmarks, a part of the frame round the page. Only the item being
 * pressed (or reached with the D-pad) gets a pill, so a dimmed Back or Forward reads as an unused spot, not a broken button.
 */
@Composable
private fun TouchBar(a: MainActivity, tab: Tab?) {
    val page = tab != null && !tab.isStart
    TouchBarView(
        loading = tab?.loading == true, canBack = tab?.canBack == true || tab?.fullscreen == true, canForward = tab?.canForward == true, page = page,
        onBack = { a.press("B") },
        onForward = { if (tab?.canForward == true) tab.session.goForward() },
        onReload = { if (tab != null && page) { if (tab.loading) tab.session.stop() else tab.session.reload() } },
        onBookmarks = { a.dialog = Dlg.Bookmarks },
    )
}

/** What [TouchBar] draws, from its data alone, so the pictures can draw it too. [page]: a web page is open, not the start page. */
@Composable
fun TouchBarView(
    loading: Boolean, canBack: Boolean, canForward: Boolean, page: Boolean,
    onBack: () -> Unit, onForward: () -> Unit, onReload: () -> Unit, onBookmarks: () -> Unit,
) {
    FireBottomBar(LocalFire.current, emptyList(), side = 16.dp, band = false) {
        // the items share the width, up to the bar's side
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BarItem(Modifier.weight(1f), "Back", Icons.arrowLeft, canBack) { onBack() }
            BarItem(Modifier.weight(1f), "Forward", Icons.arrowRight, canForward) { onForward() }
            BarItem(Modifier.weight(1f), if (loading) "Stop" else "Reload", if (loading) Icons.close else Icons.reload, page) { onReload() }
            BarItem(Modifier.weight(1f).tourTarget("bookmarks"), "Bookmarks", Icons.bookmark, true) { onBookmarks() }
        }
    }
}

/** One item of the phone's bottom bar: an icon over its word; a quiet pill while pressed, the focus while reached with the D-pad. */
@Composable
private fun BarItem(modifier: Modifier, label: String, icon: List<String>, enabled: Boolean, onClick: () -> Unit) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val lit = pressed && enabled && !focused
    val shape = PillShape
    Box(
        modifier.height(48.dp)
            .fireFocus(focused && enabled, FireFocusKind.Dense, 24.dp, fire, anim)
            .clip(shape)
            .fireFocusFill(focused && enabled, fire, shape, anim, if (lit) Modifier.fireGlass(fire, shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(source, indication = null) { if (enabled) { Sounds.select(); onClick() } },
        contentAlignment = Alignment.Center,
    ) {
        val ink = fireInk(focused && enabled, fire.onFocus, if (lit) fire.text else fire.sub, anim)
        Column(Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.35f }, horizontalAlignment = Alignment.CenterHorizontally) {
            FireIcon(icon, fireInk(focused && enabled, fire.onFocus, fire.text, anim), size = 22.dp)
            BasicText(label, Modifier.padding(top = 2.dp), style = fireText(FireType.CAPS, ink), maxLines = 1)
        }
    }
}

// ---- start page ----

@Composable
private fun StartPage(a: MainActivity) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val compact = LocalCompact.current
    val first = remember { FocusRequester() }
    LaunchedEffect(a.browser.current, a.overlay, a.menuUp, a.dialog, a.prefs.bookmarks.isEmpty()) { if (a.overlay == Overlay.NONE && !a.menuUp && a.dialog == null && !a.touring) first.tryFocus() }
    // after the tour the first bookmark has the focus, as on every start page: once its card has left the screen
    var toured by remember { mutableStateOf(false) }
    LaunchedEffect(a.touring) {
        if (a.touring) { toured = true; return@LaunchedEffect }
        if (!toured) return@LaunchedEffect
        toured = false
        first.tryFocus()
        delay(160)
        if (a.overlay == Overlay.NONE && a.dialog == null && !a.touring) first.tryFocus()
    }
    StartPageView(
        bookmarks = a.prefs.bookmarks,
        private = a.browser.tab?.private == true,
        compact = compact,
        first = first,
        open = { a.openUrl(it.url) },
        onType = { a.dialog = Dlg.Address },
        hold = { b -> a.dialog = Dlg.Confirm("Remove ${b.title}?", "It is taken off the start page and the bookmarks.", "Remove", danger = true) { a.removeBookmark(b) } },
    )
}

/** What a private tab says on its start page. */
@Composable
private fun PrivateLine(modifier: Modifier) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    SvgIcon(Icons.mask, size = 18.dp, color = PrivateViolet)
    T("Private: nothing is kept when you close it", Modifier.padding(start = 8.dp), FireType.SMALL, LocalPal.current.sub)
}

/**
 * The start page, Firelight's (board "Wildfire — New tab"): on the room itself, Wildfire's logo, then the saved
 * bookmarks as glass tiles that grow on focus, five to a row (three on a phone). Without a bookmark it is the kit's empty page,
 * with the button "Type an address" ([onType]), which has the focus.
 */
@Composable
fun StartPageView(
    bookmarks: List<Bookmark>,
    private: Boolean,
    compact: Boolean,
    first: FocusRequester,
    open: (Bookmark) -> Unit,
    hold: (Bookmark) -> Unit,
    onType: () -> Unit = {},
) {
    val p = LocalPal.current
    val fire = LocalFire.current
    var at by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var room by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    // the page view under it must never show: the theme's background is always there, and on it the room is drawn again, lined up
    // with the one behind the whole screen (its size is only known once everything is laid out)
    Box(Modifier.fillMaxSize().clipToBounds().background(fire.bg).onGloballyPositioned { at = it.positionInRoot(); room = it.findRootCoordinates().size }) {
        FireBackdrop(
            fire,
            Modifier.layout { m, c ->
                val pl = m.measure(androidx.compose.ui.unit.Constraints.fixed(room.width.coerceAtLeast(1), room.height.coerceAtLeast(1)))
                // it takes the page's place, not its own larger size: Compose would centre that and shift the light
                layout(c.maxWidth, c.maxHeight) { pl.place(-at.x.roundToInt(), -at.y.roundToInt()) }
            },
        )
        if (bookmarks.isEmpty()) {
            Column(Modifier.fillMaxSize()) {
                if (private) PrivateLine(Modifier.align(Alignment.CenterHorizontally).padding(top = FireSpec.EDGE))
                FireStateScreen(
                    "No bookmarks yet", "Save a page with Bookmark in the quick menu.", fire, Modifier.weight(1f), mark = { FireDimMark(FireApp.Wildfire, fire) },
                ) {
                    val type = rememberFocusItem(onType, first)
                    FireButton("Type an address", fire, type.focused, type.modifier, style = FireButtonStyle.Primary, animate = LocalAnim.current)
                }
            }
            return@Box
        }
        val list = rememberScrollState()
        Column(
            Modifier.fillMaxSize().fireListFade(list).verticalScroll(list)
                .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = FireSpec.EDGE),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FireMark(FireApp.Wildfire, fire, if (compact) 64.dp else 80.dp, label = null)
            if (private) PrivateLine(Modifier.padding(top = 10.dp))
            val cols = if (compact) 3 else 5
            Column(Modifier.widthIn(max = (cols * 180 + (cols - 1) * 24).dp).fillMaxWidth()) {
                BasicText("Bookmarks".uppercase(), Modifier.padding(start = 6.dp, top = 18.dp, bottom = 4.dp), style = fireCaps(fire.sub))
                bookmarks.chunked(cols).forEachIndexed { r, row ->
                    // tiles grow on focus: FireSpec.GAP between them, FireSpec.EDGE above and below a row
                    Row(Modifier.fillMaxWidth().padding(vertical = FireSpec.EDGE), horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                        row.forEachIndexed { c, b ->
                            val i = r * cols + c
                            FocusBox(
                                { open(b) }, Modifier.weight(1f).height(104.dp), RoundedCornerShape(20.dp), p.btn,
                                if (i == 0) first else null, contentAlignment = Alignment.Center,
                                onLongClick = { hold(b) }, kind = FireFocusKind.Grow,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    SiteIcon(host(b.url), b.title, 40.dp)
                                    T(b.title, Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp).fireLongName(LocalItemFocused.current, LocalAnim.current), FireType.HINT, weight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

// ---- tabs ----

@Composable
private fun TabsPanel(a: MainActivity) {
    val compact = LocalCompact.current
    val list = a.browser.tabs.filter { it.private == a.tabsPrivate }
    val current = a.browser.tab
    val reqs = remember { HashMap<Tab, FocusRequester>() }
    fun req(t: Tab) = reqs.getOrPut(t) { FocusRequester() }
    val newFocus = remember { FocusRequester() }
    // a card's X has the focus: A closes that tab
    var onX by remember { mutableStateOf(false) }
    // after a tab closes, the card that takes its place gets the focus
    var refocus by remember { mutableIntStateOf(-1) }
    fun closeAt(t: Tab) {
        refocus = list.indexOf(t)
        a.browser.close(t)
    }
    LaunchedEffect(a.tabsPrivate, list.size) {
        val target = when {
            refocus >= 0 -> list.getOrNull(refocus.coerceAtMost(list.lastIndex))
            current != null && current in list -> current
            else -> null
        }
        refocus = -1
        onX = false
        if (target != null) req(target).tryFocus() else newFocus.tryFocus()
    }
    val trap = rememberTrap(hold = true) { a.dialog == null && a.overlay == Overlay.TABS }
    val normal = a.browser.tabs.count { !it.private }
    val private = a.browser.tabs.count { it.private }
    fun face(t: Tab) = TabFace(t.label, if (t.isStart) "Start page" else host(t.url), t.thumb, t.isStart, t.private, t.url)
    TabsFrame(
        compact = compact,
        count = "$normal open, $private private",
        trap = trap,
        close = { a.close() },
        segments = {
            Segment("Normal · $normal", !a.tabsPrivate) { a.showPrivate(false) }
            Segment("Private · $private", a.tabsPrivate) { a.showPrivate(true) }
        },
    ) {
        val newCard: @Composable (Modifier) -> Unit = { m ->
            NewTabCard(if (a.tabsPrivate) "Private tab" else "New tab", m, newFocus, compact, onFocus = { a.focusedTab = null; onX = false; MainActivity.removeFocused = null }) { a.newTab(a.tabsPrivate) }
        }
        if (compact) {
            // a phone: two columns that scroll down, the X in each card's corner; a card swiped sideways closes
            val all: List<Tab?> = listOf<Tab?>(null) + list
            val down = rememberScrollState()
            Column(Modifier.weight(1f, fill = false).fireListFade(down).verticalScroll(down).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                all.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                        row.forEach { t ->
                            if (t == null) newCard(Modifier.weight(1f))
                            else TabCard(
                                face(t), t, t == current, req(t), Modifier.weight(1f), below = false, prev = null, next = null, onX = { onX = it },
                                onCardFocus = { a.focusedTab = t }, onSwitch = { a.switchTo(t) },
                            ) { closeAt(t) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            // a handheld: one row; left and right go card to card, down reaches the X under a card
            val across = rememberScrollState()
            val reach = with(LocalDensity.current) { SIDE_FADE.toPx() }
            CompositionLocalProvider(LocalFocusAir provides SIDE_AIR) { Row(
                Modifier.fillMaxWidth().edgeAir(horizontal = true)
                    .fireSideFade({ (across.value / reach).coerceIn(0f, 1f) }, { ((across.maxValue - across.value) / reach).coerceIn(0f, 1f) })
                    .horizontalScroll(across).edgeAirInside(horizontal = true).padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP),
            ) {
                newCard(Modifier.width(TAB_NEW_W))
                list.forEachIndexed { i, t ->
                    val prev = if (i == 0) newFocus else req(list[i - 1])
                    val next = list.getOrNull(i + 1)?.let { req(it) }
                    TabCard(
                        face(t), t, t == current, req(t), Modifier.width(TAB_CARD_W), below = true, prev = prev, next = next, onX = { onX = it },
                        onCardFocus = { a.focusedTab = t }, onSwitch = { a.switchTo(t) },
                    ) { closeAt(t) }
                }
            } }
        }
        // only the shoulder button that leads to the other list: R1 to private tabs, L1 back to normal ones
        val other = if (a.tabsPrivate) ("L1" to "Normal tabs") else ("R1" to "Private tabs")
        // on a card's X, A and X do the same: one hint, "A X Close tab"
        val closeHint = if (onX) listOf("A/X" to "Close tab") else listOf("A" to "Switch", "X" to "Close tab")
        HintBar(closeHint + listOf("Y" to "New tab", other, "B" to "Hide"), side = 0.dp)
        if (compact && !a.controller) Spacer(Modifier.height(12.dp))
    }
}

/** How wide a tab card and the New tab card are on a handheld, where the cards stand in one row. */
val TAB_CARD_W = 200.dp
val TAB_NEW_W = 140.dp

/** What a tab card shows: the page's title and site, its picture, and whether it is the start page or private. */
data class TabFace(val title: String, val host: String, val thumb: androidx.compose.ui.graphics.ImageBitmap?, val isStart: Boolean, val private: Boolean, val url: String = "")

/**
 * The tab view, Firelight's (board "Wildfire — Tabs"): the dimmed page, and the solid panel sliding down from the top
 * with "Tabs" in the serif, how many are open, Normal and Private, then [content] (the cards and the hints). A tap on
 * the dimmed page closes it: the tap is on the dimmed layer beside the panel, never around it.
 */
@Composable
fun TabsFrame(
    compact: Boolean,
    count: String,
    trap: Modifier,
    close: () -> Unit,
    segments: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fire = LocalFire.current
    // the panel reaches the edge, its content keeps clear of a camera at the side
    val sides = fireCameraSides()
    val dir = LocalLayoutDirection.current
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    Box(Modifier.fillMaxSize().then(trap)) {
        FireScrim(fire, Modifier.tap { close() })
        Column(
            // on a phone the page always shows below it, however many tabs there are: a tap there closes it
            Modifier.padding(bottom = if (compact && !LocalController.current) 64.dp else 0.dp).fillMaxWidth().fireSolid(fire, shape).solid()
                .padding(start = (if (compact) 16.dp else 28.dp) + sides.calculateStartPadding(dir), end = (if (compact) 16.dp else 28.dp) + sides.calculateEndPadding(dir), top = if (compact) maxOf(24.dp, LocalStrip.current) + 16.dp else 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("Tabs", style = fireTitle(FireType.DIALOG_TITLE, fire.text), maxLines = 1)
                    BasicText(count, Modifier.padding(top = 2.dp), style = fireText(FireType.SMALL, fire.sub), maxLines = 1)
                }
                Row(Modifier.fireGlass(fire, PillShape).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, content = segments)
            }
            content()
        }
    }
}

/** Normal or Private: the shown one is a quiet pill; focused, it takes Firelight's focus like every other stop. */
@Composable
fun Segment(label: String, on: Boolean, onClick: () -> Unit) {
    val fire = LocalFire.current
    FocusBox(
        onClick, Modifier.height(32.dp), PillShape, Color.Transparent, contentAlignment = Alignment.Center,
        restLook = if (on) Modifier.background(fire.text.copy(alpha = 0.14f), PillShape) else Modifier,
    ) {
        val p = LocalPal.current
        T(label, Modifier.padding(horizontal = 14.dp), FireType.SMALL, if (on) p.text else p.sub, FontWeight.SemiBold, maxLines = 1)
    }
}

/** The New tab card: a dashed outline and a plus, as on the board; it grows on focus like the tab cards. */
@Composable
fun NewTabCard(label: String, modifier: Modifier, focus: FocusRequester, compact: Boolean, onFocus: () -> Unit, onClick: () -> Unit) {
    val fire = LocalFire.current
    val line = fire.line
    FocusBox(
        onClick, modifier.height(tabCardHeight(compact)), RoundedCornerShape(20.dp), Color.Transparent, focus,
        onFocus = onFocus, contentAlignment = Alignment.Center, kind = FireFocusKind.Grow,
        restLook = Modifier.background(fire.glass, RoundedCornerShape(20.dp)).drawBehind {
            drawRoundRect(line.copy(alpha = 0.9f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
        },
    ) {
        val p = LocalPal.current
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SvgIcon(Icons.plus, size = 24.dp, color = p.text)
            T(label, Modifier.padding(top = 10.dp), FireType.HINT, p.text, FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A tab card's height: the picture, the title row and the padding. */
fun tabCardHeight(compact: Boolean) = if (compact) 150.dp else 182.dp

/** A tab: a picture of the page, the site's icon, title and address, and an X. Swiping it away closes it too. */
@Composable
fun TabCard(
    face: TabFace, key: Any, isCurrent: Boolean, cardFocus: FocusRequester, modifier: Modifier,
    below: Boolean, prev: FocusRequester?, next: FocusRequester?, onX: (Boolean) -> Unit,
    onCardFocus: () -> Unit, onSwitch: () -> Unit, close: () -> Unit,
) {
    val fire = LocalFire.current
    var drag by remember(key) { mutableFloatStateOf(0f) }
    val xFocus = remember { FocusRequester() }
    val compact = !below
    val cardH = tabCardHeight(compact)
    BoxWithConstraints(modifier) {
        // a phone swipes a card sideways, a handheld row swipes it up
        val sideways = !below
        val limit = with(LocalDensity.current) { (if (sideways) maxWidth else cardH).toPx() } * 0.4f
        val moved = Modifier.offset { if (sideways) IntOffset(drag.roundToInt(), 0) else IntOffset(0, drag.roundToInt()) }
        val focusCard: @Composable () -> Unit = {
            FocusBox(
                onSwitch,
                Modifier.fillMaxWidth().height(cardH).then(moved)
                    .focusProperties { if (below) down = xFocus else right = xFocus }
                    .pointerInput(key) {
                        if (sideways) detectHorizontalDragGestures(onDragEnd = { if (abs(drag) > limit) { Sounds.back(); close() } else drag = 0f }, onDragCancel = { drag = 0f }) { _, d -> drag += d }
                        else detectVerticalDragGestures(onDragEnd = { if (drag < -limit) { Sounds.back(); close() } else drag = 0f }, onDragCancel = { drag = 0f }) { _, d -> drag = (drag + d).coerceAtMost(0f) }
                    },
                RoundedCornerShape(20.dp), LocalPal.current.btn, cardFocus,
                onFocus = { onCardFocus(); onX(false); MainActivity.removeFocused = close },
                contentAlignment = Alignment.TopStart, kind = FireFocusKind.Grow, surface = FireSurface.Solid,
            ) {
                val p = LocalPal.current
                // the current tab's title is in the accent, on the solid card and on the cream of focus
                val onCard = LocalItemFocused.current
                val mine = readable(p.accent, if (onCard) fire.focusFill else fire.solid, p.text)
                Column(Modifier.padding(10.dp)) {
                    // without a picture: a quiet area in the card's own ink, dark on the cream of focus, so it is seen there too
                    Box(
                        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(p.text.copy(alpha = if (onCard) 0.10f else 0.06f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val thumb = face.thumb
                        when {
                            thumb != null -> Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                            // the start page of a private tab shows the private mask, a normal one Wildfire's logo
                            face.isStart && face.private -> SvgIcon(Icons.mask, size = 34.dp, color = if (onCard) readable(PrivateViolet, fire.focusFill, p.text) else PrivateViolet)
                            face.isStart -> FireMark(FireApp.Wildfire, if (onCard) fire.markOnFocus() else fire, 52.dp, label = null)
                            else -> T(face.title.take(1).uppercase(), size = FireType.TILE_NAME, color = if (isCurrent) mine else p.sub, weight = FontWeight.SemiBold)
                        }
                    }
                    Row(Modifier.padding(top = 10.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!face.isStart) { SiteIcon(host(face.url), face.title, 22.dp); Spacer(Modifier.width(10.dp)) }
                        Column(Modifier.weight(1f)) {
                            T(face.title, Modifier.fireLongName(onCard, LocalAnim.current), FireType.HINT, color = if (isCurrent) mine else p.text, weight = FontWeight.SemiBold, maxLines = 1)
                            T(face.host, size = FireType.CAPS, color = p.sub, maxLines = 1)
                        }
                    }
                }
            }
        }
        val xButton: @Composable (Modifier) -> Unit = { m ->
            FocusBox(
                { Sounds.back(); close() }, m.size(if (below) 36.dp else 32.dp), CircleShape, LocalPal.current.btn, xFocus, contentAlignment = Alignment.Center,
                onFocus = { onCardFocus(); onX(true); MainActivity.removeFocused = close },
                surface = FireSurface.Solid,
            ) {
                SvgIcon(Icons.close, size = 15.dp, color = LocalPal.current.text, stroke = 2.4f, label = "Close tab")
            }
        }
        if (below) {
            // the X centered under the card: up goes back to it, left and right go on to the neighbouring cards
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                focusCard()
                Spacer(Modifier.height(10.dp))
                xButton(Modifier.focusProperties {
                    up = cardFocus
                    if (prev != null) left = prev
                    if (next != null) right = next
                })
            }
        } else {
            // a phone: the X in the card's corner; right from the card reaches it, left goes back
            focusCard()
            xButton(Modifier.align(Alignment.TopEnd).padding(10.dp).then(moved).focusProperties { left = cardFocus })
        }
    }
}

// ---- find in page ----

@Composable
private fun FindBar(a: MainActivity) {
    val p = LocalPal.current
    val tab = a.browser.tab ?: return
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.tryFocus() }
    fun show(r: GeckoSession.FinderResult?) {
        result = when {
            r == null -> ""
            r.total == 0 -> "Not found"
            else -> "${r.current} of ${r.total}"
        }
    }
    LaunchedEffect(text) {
        if (text.isEmpty()) { tab.session.finder.clear(); result = ""; return@LaunchedEffect }
        tab.session.finder.find(text, 0).accept({ show(it) }, { })
    }
    FindBarView(
        text = text, onText = { text = it }, result = result, field = field,
        onSearch = { tab.session.finder.find(null, 0).accept({ show(it) }, { }) },
        onPrevious = { tab.session.finder.find(null, GeckoSession.FINDER_FIND_BACKWARDS).accept({ show(it) }, { }) },
        onNext = { tab.session.finder.find(null, 0).accept({ show(it) }, { }) },
        onClose = { a.closeFind() },
    )
}

/** The hints while the find bar is open. */
val findHints = listOf("A" to "Select", "B" to "Close", "Select" to "Menu", "Start" to "Tabs")

/**
 * The find bar, Firelight's (board "Find bar"): a solid bar at the top of the page, the shared field ("Find in page"),
 * "3 of 12", up and down, and Close. The field is Wildfire's own text field, unseen, over the kit's FireField, which
 * draws it; the same four focus stops as before, in the same order.
 */
@Composable
fun FindBarView(
    text: String,
    onText: (String) -> Unit,
    result: String,
    field: FocusRequester,
    onSearch: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val fire = LocalFire.current
    var typing by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(fire.bg)
            .solid().padding(horizontal = if (LocalCompact.current) 16.dp else 28.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f)) {
            FireField(text, "Find in page", fire, typing, Modifier.fillMaxWidth(), height = 40.dp, textSize = FireType.BODY.value, animate = LocalAnim.current)
            BasicTextField(
                text, onText, Modifier.matchParentSize().focusRequester(field).onFocusChanged { typing = it.isFocused },
                textStyle = TextStyle(color = Color.Transparent, fontSize = FireType.BODY), singleLine = true, cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            )
        }
        if (result.isNotEmpty()) BasicText(result, style = fireText(FireType.HINT, fire.sub, FontWeight.SemiBold), maxLines = 1)
        HButton(onPrevious, icon = Icons.up, says = "Previous match")
        HButton(onNext, icon = Icons.down, says = "Next match")
        HButton(onClose, label = "Close")
    }
}


/** The diagnostic line at the very bottom: the last button press and where it went. Settings › System turns it off. */
@Composable
private fun DiagLine(a: MainActivity) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
        Box(Modifier.fillMaxWidth().background(LocalFire.current.solid).padding(horizontal = 8.dp, vertical = 4.dp)) {
            val page = a.browser.tab?.takeIf { !it.isStart }
            T(a.diagLine + (page?.let { "\n" + it.bar.says() } ?: ""), size = FireType.CAPS, color = LocalFire.current.text, maxLines = if (page != null) 4 else 3)
        }
    }
}
