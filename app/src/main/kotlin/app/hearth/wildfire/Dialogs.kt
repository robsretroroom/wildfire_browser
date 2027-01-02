package app.hearth.wildfire

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.scrollBy
import android.view.KeyEvent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.letterTile
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** One row of the small menu of a held link or picture. */
class MenuItem(val label: String, val icon: List<String>, val action: () -> Unit)

/** What opens over everything else, as Hearth's dialogs. B or a touch beside it closes it. */
sealed class Dlg {
    class Pick(val title: String, val options: List<String>, val selected: Int, val subs: List<String?> = emptyList(), /** See-through, with "See-through menus". Not for a list that moves something, nor for one that follows a window for pressing a button. */ val glass: Boolean = true, val onPick: (Int) -> Unit) : Dlg()
    class Confirm(
        val title: String, val message: String, val yes: String, val no: String = "Cancel", val danger: Boolean = false,
        val onNo: () -> Unit = {},
        /** The focus starts on the way out: something would be gone for good, or a website brought the question up. */
        val safe: Boolean = true,
        val onYes: () -> Unit,
    ) : Dlg()
    /** What can be done with one thing that was held, such as a link, beside where it was held ([at], in the window; null where that is not known). */
    class Menu(val title: String, val items: List<MenuItem>, val at: Offset?) : Dlg()
    /** "Share": the apps that take the address [text]. [name] and [detail] say what it is, [site] is its host, [picture] the address of a picture. [apps] is null until they are found. */
    class Share(val text: String, val name: String, val detail: String, val site: String, val picture: Boolean, val private: Boolean) : Dlg() {
        var apps by mutableStateOf<List<ShareApp>?>(null)
        /** The window is closed: no more icons are read. */
        @Volatile var gone = false
    }
    /** The page of licences. [open]: the one whose text has the page to itself, on a narrow screen; -1 for the list. */
    class Licences : Dlg() { var open by mutableIntStateOf(-1) }
    /** What Wildfire is, whose, and what it is based on. */
    object About : Dlg()
    /** Typing an address: not a box, but the header itself (AddressScreen). */
    object Address : Dlg()
    object Bookmarks : Dlg()
    object History : Dlg()
    object Downloads : Dlg()
    /** Waits for the button that should confirm, as in Hearth. */
    object LearnConfirm : Dlg()
    /** How the notifications of other apps come into the quick menu: the two steps in Android's settings. */
    object Access : Dlg()
    class Prompt(val tab: Tab, val prompt: PagePrompt) : Dlg()
    /** A line of text to type, such as a folder's name. */
    class TextEntry(val title: String, val value: String, val ok: String = "OK", val onDone: (String) -> Unit) : Dlg()
    object Passwords : Dlg()
    /** A value from 0 to 100 on a slider. [live] gets it while it moves, and null when the dialog closes: back to what is saved. */
    class Slider(val title: String, val value: Int, val live: (Int?) -> Unit, val onSave: (Int) -> Unit) : Dlg()
    /** A new version: what changed, Later and Update. */
    object Update : Dlg()
    /** What is new in the version that is installed. */
    object Changes : Dlg()
    /** What went wrong the last time Wildfire closed by itself. */
    class Crash(val report: String) : Dlg()
}

/** The open dialog. [bar] is how high the hint bar under it is: a window with a list ends above it (0 when there is none). */
@Composable
fun DialogHost(a: MainActivity, bar: Dp = 0.dp) {
    when (val d = a.dialog) {
        null -> {}
        is Dlg.Pick -> PickDialog(a, bar, d)
        is Dlg.Confirm -> ConfirmDialog(a, bar, d)
        is Dlg.Menu -> MenuView(d.title, d.items.map { it.label to it.icon }, d.at, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }) { i -> a.dialog = null; d.items[i].action() }
        is Dlg.Share -> ShareDialog(a, bar, d)
        is Dlg.Licences -> LicencesDialog(a, d)
        is Dlg.About -> AboutDialog(a, bar)
        is Dlg.Address -> {} // in the header: AddressScreen, drawn by BrowserScreen
        is Dlg.Bookmarks -> BookmarksDialog(a, bar)
        is Dlg.History -> HistoryDialog(a, bar)
        is Dlg.Downloads -> DownloadsDialog(a, bar)
        is Dlg.LearnConfirm -> LearnConfirmDialog(a, bar)
        is Dlg.Access -> AccessDialog(a, bar)
        is Dlg.Prompt -> PromptDialog(a, bar, d)
        is Dlg.TextEntry -> TextEntryDialog(a, bar, d)
        is Dlg.Passwords -> PasswordsDialog(a, bar)
        is Dlg.Slider -> SliderDialog(a, d, bar)
        is Dlg.Update -> UpdateDialog(a, bar)
        is Dlg.Changes -> ChangesDialog(a, bar)
        is Dlg.Crash -> CrashDialog(a, d, bar)
    }
}

/** The hints of every window with buttons, whatever the words on them are: B does what the way out does. */
internal val WINDOW_HINTS = listOf("A" to "Select", "B" to "Back")

/** The hint of a window with one button: the word on it. B closes it too. */
internal fun oneHint(word: String) = listOf("A" to word)

/**
 * A dialog, the kit's: the dimmed layer and the solid card in the middle, ending [bar] above the bottom (the hint bar) and below the camera's strip, the focus
 * inside. It comes from its data alone, so the pictures can draw it too. What stands
 * above the buttons gives way to them, so a long text or a list in [content] takes `weight(1f, fill = false)` and scrolls. The focus starts on [first].
 */
@Composable
fun DialogFrame(
    title: String, bar: Dp, trap: Modifier, first: FocusRequester, hints: List<Pair<String, String>>, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit,
    text: String? = null, buttonsTop: Dp = 24.dp, maxWidth: Dp = FireDialogSpec.MAX_WIDTH, tight: Boolean = false, glass: Boolean = false, content: (@Composable ColumnScope.() -> Unit)? = null, buttons: @Composable RowScope.() -> Unit,
) {
    val fire = LocalFire.current
    SideEffect { onHints(hints) }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        // in here, where the card is: from outside it would ask before the card is there
        LaunchedEffect(title) { first.tryFocus() }
        Dimmed(bar) { onClose() }
        FireDialogCard(
            title, fire, Modifier.align(Alignment.Center).belowTime().then(if (tight) CloserWhenLow else Modifier).solid(),
            text = text, maxWidth = maxWidth, buttonsTop = buttonsTop, content = content, buttons = buttons, glass = glass, overContent = LocalOverPage.current, animate = LocalAnim.current,
        )
    }
}

/** How far the time in the header of a wide screen reaches down, less the 12 a window keeps anyway. */
internal val TIME_ROOM = 28.dp

/** Less height than this is left only above a keyboard: there a window takes all of it, so what it asks can be read. */
private val LOW = 300.dp

/**
 * The dimmed layer behind a window or a small menu ([light]). It covers the whole screen, also the [bar] below the window, so no lighter strip
 * stays there; a tap closes only above the bar, where [WindowHints] stand. It lies behind the window, never around it.
 */
@Composable
internal fun BoxScope.Dimmed(bar: Dp, light: Boolean = false, onClose: () -> Unit) {
    val fire = LocalFire.current
    val all = Modifier.layout { m, c ->
        val p = m.measure(c.copy(minHeight = 0, maxHeight = c.maxHeight + bar.roundToPx()))
        layout(p.width, c.maxHeight) { p.place(0, 0) }
    }
    if (light) FireMenuScrim(fire, null, null, all) else FireScrim(fire, all)
    Box(Modifier.fillMaxSize().tap(onClose))
}

/** The hints of the open window, on top of its dimmed layer: bright, without a ground of their own. A tap beside them does nothing. */
@Composable
internal fun BoxScope.WindowHints(hints: List<Pair<String, String>>) =
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(FireSpec.BAR).solid()) { BrowseBar(hints) }

/** A window ends below the time, so it never looks out half above it: below the strip where there is one. On a wide screen only a high window moves for it, every other one stays in the middle.
 * [over]: one that is too high for that, or a list that is [long] enough to scroll, begins at the top instead, over the time, but below a camera. */
@Composable
internal fun Modifier.belowTime(over: Boolean = false, long: () -> Boolean = { false }): Modifier {
    val strip = LocalStrip.current
    val camera = LocalCamera.current
    if (over) return layout { m, c ->
        if (!c.hasBoundedHeight || (strip == 0.dp && c.maxHeight < LOW.roundToPx())) return@layout m.measure(c).let { layout(it.width, it.height) { it.place(0, 0) } }
        val free = camera.roundToPx()
        val p = m.measure(c.copy(minHeight = 0, maxHeight = (c.maxHeight - free).coerceAtLeast(0)))
        val middle = if (strip > 0.dp) strip.roundToPx().let { it + (c.maxHeight - it - p.height) / 2 } else (c.maxHeight - p.height) / 2
        val time = if (strip > 0.dp) strip.roundToPx() else TIME_ROOM.roundToPx()
        layout(p.width, c.maxHeight) { p.place(0, if (middle >= time && !long()) middle else free) }
    }
    return if (strip > 0.dp) padding(top = strip) else layout { m, c ->
        val room = TIME_ROOM.roundToPx()
        if (!c.hasBoundedHeight || c.maxHeight < LOW.roundToPx()) return@layout m.measure(c).let { layout(it.width, it.height) { it.place(0, 0) } }
        val p = m.measure(c.copy(minHeight = 0, maxHeight = (c.maxHeight - room).coerceAtLeast(0)))
        if ((c.maxHeight - p.height) / 2 >= room) layout(p.width, p.height) { p.place(0, 0) } else layout(p.width, c.maxHeight) { p.place(0, room) }
    }
}

/** Where little height is left, as sideways above a keyboard, a card stands 6 from the upper and lower edge in place of 12. */
private val CloserWhenLow = Modifier.layout { m, c ->
    val more = if (c.hasBoundedHeight && c.maxHeight < LOW.roundToPx()) 6.dp.roundToPx() else 0
    val p = m.measure(c.copy(minHeight = 0, maxHeight = if (c.hasBoundedHeight) c.maxHeight + 2 * more else c.maxHeight))
    layout(p.width, p.height - 2 * more) { p.place(0, -more) }
}

/** A button of a dialog: the main action in the accent, everything else quiet. */
@Composable
private fun DialogButton(label: String, main: Boolean = false, focusRequester: FocusRequester? = null, onFocus: (() -> Unit)? = null, onClick: () -> Unit) {
    val item = rememberFocusItem(onClick, focusRequester, onFocus)
    FireButton(label, LocalFire.current, item.focused, item.modifier, style = if (main) FireButtonStyle.Accent else FireButtonStyle.Quiet, animate = LocalAnim.current)
}

/** A text of any length: it scrolls inside the dialog, with the soft fade. */
@Composable
private fun ColumnScope.LongText(text: String, modifier: Modifier = Modifier.weight(1f, fill = false)) {
    val scroll = rememberScrollState()
    BasicText(text, modifier.fireListFade(scroll).verticalScroll(scroll), style = fireText(FireType.BODY, LocalFire.current.sub))
}

/** A text up to this length stands under the title, as in the kit; a longer one, as a web page may send, scrolls. */
private const val SHORT = 160

/** The text field of a dialog for Android's keyboard, the kit's. It starts with its text selected, so typing replaces it. */
@Composable
private fun DialogField(value: String, onValue: (String) -> Unit, focus: FocusRequester, onDone: () -> Unit) {
    val fire = LocalFire.current
    val view = androidx.compose.ui.platform.LocalView.current
    val filled = remember { value.isNotEmpty() }
    var on by remember { mutableStateOf(false) }
    // the kit's field takes only the text: what selects all of it are the keys a keyboard has for it, Home and then Shift with End
    LaunchedEffect(on) {
        if (!on || !filled) return@LaunchedEffect
        // the field needs its first frames before it knows where its line ends, and one after every key
        repeat(3) { withFrameNanos {} }
        for ((code, shift) in listOf(KeyEvent.KEYCODE_MOVE_HOME to 0, KeyEvent.KEYCODE_MOVE_END to (KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON))) {
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) view.dispatchKeyEvent(KeyEvent(0, 0, action, code, 0, shift))
            withFrameNanos {}
        }
    }
    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(fire.accent, fire.accent.copy(alpha = 0.35f))) {
        FireTypeField(
            value, "", fire, onValue, Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { on = it.isFocused }, icon = null,
            keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { onDone() }),
        )
    }
}

/** One line of a list to choose from. A [heading] only names the ones after it. */
class Choice(val label: String, val chosen: Boolean, val enabled: Boolean = true, val heading: Boolean = false, val sub: String? = null)

/** A list to choose one from, under a [text] or without: the kit's rows, a lit ember on the current choice and a coal on the others; no embers where nothing is current. The focus starts there, or on the first one. */
@Composable
fun PickView(
    title: String, options: List<Choice>, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, text: String? = null, glass: Boolean = false, onPick: (Int) -> Unit,
) {
    val first = remember { FocusRequester() }
    // a greyed one can have the focus, but A does nothing on it
    var works by remember { mutableStateOf(true) }
    val start = startOf(options)
    DialogFrame(
        title, bar, trap, first, if (works) WINDOW_HINTS else WINDOW_HINTS.drop(1), onHints, onClose, text = text, buttonsTop = 0.dp, glass = glass,
        content = { ChoiceRows(options, start, first, several = false, coals = options.any { it.chosen }, onFocus = { works = options[it].enabled }, onPick = onPick) },
    ) {}
}

/** Where the focus starts: on the first chosen one that is not greyed, else on the first that is not. -1: all are greyed. */
private fun startOf(options: List<Choice>) =
    options.indexOfFirst { it.chosen && it.enabled }.let { if (it < 0) options.indexOfFirst { o -> o.enabled && !o.heading } else it }

/** The rows of a list to choose from. [several]: more than one can be chosen. [coals]: a row that is not chosen shows a coal. */
@Composable
private fun ColumnScope.ChoiceRows(options: List<Choice>, start: Int, first: FocusRequester, several: Boolean, coals: Boolean = true, onFocus: (Int) -> Unit, onPick: (Int) -> Unit) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // where every row and heading stands in the list, with the 8 above the first one; known once they are placed
    val spots = remember { arrayOfNulls<RowSpot>(options.size) }
    var placed by remember { mutableStateOf(false) }
    val top = with(density) { 8.dp.roundToPx() }
    // how high the list may be, so that its lower edge cuts through a row: only that shows that more follow. New when the screen is turned
    val turned = LocalConfiguration.current.screenHeightDp
    var at by remember { mutableIntStateOf(start) }
    RestingEdge(scroll) {
        val here = spots.filterNotNull().map { RowSpot(it.top - scroll.value, it.end - scroll.value, it.heading) }
        if (here.size < spots.size) 0 else edgeShift(here, scroll.viewportSize, here.getOrNull(at), scroll.value, scroll.maxValue - scroll.value, density)
    }
    var most by remember(turned) { mutableStateOf(Dp.Unspecified) }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(turned) {
        snapshotFlow { placed }.first { it }
        if (opened) withFrameNanos {}
        val high = listCut(scroll.viewportSize, spots.filterNotNull(), density)
        if (high < scroll.viewportSize) most = with(density) { high.toDp() }
        // the focus alone does not bring a choice far down into view: when it comes, the rows have no place yet
        val end = if (opened) null else spots.getOrNull(start)?.end
        opened = true
        if (end != null) (end + with(density) { NEXT_ROW.roundToPx() } - high).let {
            if (it > scroll.value) {
                if (high < scroll.viewportSize) snapshotFlow { scroll.viewportSize }.first { v -> v <= high }
                scroll.scrollTo(it)
            }
        }
    }
    CompositionLocalProvider(LocalFocusAir provides NEXT_ROW) { Column(
        // 12 wider than the card's content on both sides, so the glow of a focused row is not cut off
        Modifier.weight(1f, fill = false).heightIn(max = most).fillMaxWidth().edgeAir(horizontal = true).fireListFade(scroll)
            .verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, o ->
            val spot = Modifier.onPlaced {
                val y = it.positionInParent().y.roundToInt() + top
                spots[i] = RowSpot(y, y + it.size.height, o.heading)
                if (i == options.lastIndex) placed = true
            }
            if (o.heading) BasicText(o.label.uppercase(), spot.padding(start = 16.dp, top = 10.dp, bottom = 4.dp), style = fireCaps(fire.sub))
            else {
                val item = rememberFocusItem({ onPick(i) }, if (i == start) first else null, onFocus = { at = i; onFocus(i) }, enabled = o.enabled)
                val says = if (several) Modifier.semantics { toggleableState = ToggleableState(o.chosen) } else Modifier
                FireRow(
                    o.label, fire, item.focused, spot.then(says).then(item.modifier).graphicsLayer { alpha = if (o.enabled || item.focused) 1f else FireSpec.LOCKED_ALPHA },
                    sub = o.sub, ember = if (o.chosen) true else if (coals) false else null, animate = anim,
                )
            }
        }
    } }
}

/** The room above and below the row with the focus: the next one shows in it, and fades out at the edge of the list. */
internal val NEXT_ROW = 36.dp

/** Where a row or a [heading] of a list starts and ends, in pixels from the top of the list. */
class RowSpot(val top: Int, val end: Int, val heading: Boolean)

/**
 * How high a list of [spots] may be in a window with room for [room] pixels, so that the lower edge goes through the words of a row and
 * never through the empty room between two: there nothing would show that more follow. All of [room] when the last row fits.
 */
fun listCut(room: Int, spots: List<RowSpot>, density: androidx.compose.ui.unit.Density): Int {
    if (spots.isEmpty() || spots.last().end <= room) return room
    var best = 0
    spots.indices.forEach { i ->
        val cut = cutOf(spots, i, density)
        if (cut.first <= room) best = maxOf(best, minOf(room, cut.last))
    }
    return if (best > 0) best else room
}

/** Where the lower edge may cut through row [i]: through its words, or anywhere from a heading to the words of the row under it. */
private fun cutOf(spots: List<RowSpot>, i: Int, density: androidx.compose.ui.unit.Density): IntRange = with(density) {
    fun from(x: RowSpot) = if (x.heading) x.top + 20.dp.roundToPx() else (x.top + x.end) / 2 + 1.dp.roundToPx()
    val s = spots[i]
    from(s)..(if (s.heading && i < spots.lastIndex) from(spots[i + 1]) else s.end - 11.dp.roundToPx())
}

/**
 * How far a list that stands still has to move (below 0: back) so that its lower edge goes through the words of a row while more follow, or
 * 0. [spots] are its rows from the upper edge of the list, [room] is its height, [above] and [below] are what lies beyond it. The row
 * with the [focus] stays clear of the soft edge; where that can't be, nothing moves. A row that is out of sight does not count.
 */
fun edgeShift(spots: List<RowSpot>, room: Int, focus: RowSpot?, above: Int, below: Int, density: androidx.compose.ui.unit.Density): Int {
    if (below <= 0 || spots.isEmpty()) return 0
    val cuts = spots.indices.map { cutOf(spots, it, density) }
    if (cuts.any { room in it }) return 0
    val air = with(density) { FireSpec.LIST_AIR.roundToPx() }
    val seen = focus?.takeIf { it.top >= 0 && it.end <= room }
    fun clear(by: Int) = seen == null || ((seen.top - by >= air || above + by <= 0) && (seen.end - by <= room - air || below - by <= 0))
    val on = cuts.filter { it.first > room }.minOfOrNull { it.first - room }?.coerceAtMost(below)
    val back = cuts.filter { it.last < room }.maxOfOrNull { it.last - room }?.coerceAtLeast(-above)
    return listOfNotNull(on, back).filter(::clear).minByOrNull { kotlin.math.abs(it) } ?: 0
}

/** Moves [list] by [shift] each time it comes to rest: after a step of the D-pad, and when a finger lets go. */
@Composable
internal fun RestingEdge(list: androidx.compose.foundation.gestures.ScrollableState, shift: () -> Int) {
    val anim = LocalAnim.current
    val now by androidx.compose.runtime.rememberUpdatedState(shift)
    LaunchedEffect(list) {
        var moved = false
        snapshotFlow { list.isScrollInProgress }.collect { moving ->
            if (moving) { moved = true; return@collect }
            if (!moved) return@collect
            moved = false
            val by = now().toFloat()
            // [moved] stays as it is: its own movement is not looked at again
            if (by != 0f) { if (anim) list.animateScrollBy(by) else list.scrollBy(by) }
        }
    }
}

/**
 * A list where several can be chosen: a lit ember on the chosen ones, a coal on the others. A press turns one, and the window stays
 * open until "Done" (Start too) or "Cancel". The focus starts as in [PickView], and on "Cancel" when every entry is greyed.
 */
@Composable
fun SeveralView(
    title: String, options: List<Choice>, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onDone: () -> Unit, onTurn: (Int) -> Unit,
) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    // it stays where it was at the beginning, whatever is chosen after
    val start = remember { startOf(options) }
    /** The row with the focus, or -1 on the buttons. */
    var at by remember { mutableIntStateOf(start) }
    val now = options.getOrNull(at)
    val press = if (now == null) "Select" else if (!now.enabled) null else if (now.chosen) "Unselect" else "Select"
    DialogFrame(
        title, bar, trap, first, listOfNotNull(press?.let { "A" to it }, "Start" to "Done", "B" to "Cancel"), onHints, onClose, buttonsTop = 16.dp,
        content = { ChoiceRows(options, start, first, several = true, onFocus = { at = it }, onPick = onTurn) },
    ) {
        BasicText("${options.count { it.chosen }} selected", Modifier.weight(1f), style = fireText(FireType.BODY, fire.sub), maxLines = 1)
        DialogButton("Cancel", focusRequester = if (start < 0) first else null, onFocus = { at = -1 }) { onClose() }
        DialogButton("Done", main = true, onFocus = { at = -1 }) { onDone() }
    }
}

@Composable
private fun PickDialog(a: MainActivity, bar: Dp, d: Dlg.Pick) =
    PickView(d.title, d.options.mapIndexed { i, o -> Choice(o, i == d.selected, sub = d.subs.getOrNull(i)) }, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }, glass = d.glass) { i -> a.dialog = null; d.onPick(i) }

/**
 * A question: the way out first, then the main action in the accent, at the bottom right. The focus starts on the way out with [safe]: most of
 * Wildfire's questions delete or replace something, or a website brought them up.
 */
@Composable
fun ConfirmView(
    title: String, message: String, yes: String, no: String, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onNo: () -> Unit, safe: Boolean = true, onYes: () -> Unit,
) {
    val first = remember(title) { FocusRequester() }
    DialogFrame(
        title, bar, trap, first, WINDOW_HINTS, onHints, onNo, text = message.takeIf { it.isNotEmpty() && it.length <= SHORT },
        content = if (message.length > SHORT) ({ LongText(message) }) else null,
    ) {
        DialogButton(no, focusRequester = if (safe) first else null) { onNo() }
        DialogButton(yes, main = true, focusRequester = if (safe) null else first) { onYes() }
    }
}

@Composable
private fun ConfirmDialog(a: MainActivity, bar: Dp, d: Dlg.Confirm) =
    ConfirmView(d.title, d.message, d.yes, d.no, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }, d.safe) { a.dialog = null; if (d.danger) Sounds.back(); d.onYes() }

/** Something to type, with a question above it when a page asks one. */
@Composable
fun TypeView(
    title: String, question: String, start: String, ok: String, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onDone: (String) -> Unit,
) {
    val first = remember { FocusRequester() }
    var value by remember { mutableStateOf(start) }
    DialogFrame(
        title, bar, trap, first, listOf("A" to "Select", "B" to "Cancel"), onHints, onClose, buttonsTop = if (question.isBlank()) 24.dp else 12.dp, tight = true,
        content = {
            // a long question scrolls on its own, so the field and the buttons stay in view above the keyboard; a line of it always shows
            if (question.isNotBlank()) LongText(question, Modifier.weight(1f, fill = false).padding(bottom = 6.dp))
            DialogField(value, { value = it }, first) { onDone(value) }
        },
    ) {
        DialogButton("Cancel") { onClose() }
        DialogButton(ok, main = true) { onDone(value) }
    }
}

@Composable
private fun TextEntryDialog(a: MainActivity, bar: Dp, d: Dlg.TextEntry) = key(d) {
    TypeView(d.title, "", d.value, d.ok, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }) { typed ->
        val v = typed.trim()
        if (v.isNotEmpty()) { a.dialog = null; d.onDone(v) }
    }
}

// ---- lists ----

/**
 * A site's own icon in its own colours, or its first letter on one warm tone when it has none. The tone and the letter come
 * from [LocalPal], Firelight's colours, so they follow the accent and Light, and turn dark on the cream of a focused item ([letterTile]).
 */
@Composable
fun SiteIcon(host: String, label: String, size: Dp) {
    val p = LocalPal.current
    val icon = if (host.isEmpty()) null else favicon(host)
    val (tile, letter) = letterTile(p, LocalFire.current)
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(if (icon != null) Color.White else tile), contentAlignment = Alignment.Center) {
        if (icon != null) Image(icon, null, Modifier.size(size * 0.8f).clip(RoundedCornerShape(size * 0.18f)))
        else T(label.take(1).uppercase(), size = (size.value * 0.46f).toInt().coerceAtLeast(10).sp, color = letter, weight = FontWeight.Bold)
    }
}

// ---- what pages ask ----

@Composable
private fun PromptDialog(a: MainActivity, bar: Dp, d: Dlg.Prompt) = key(d.prompt) {
    val prompt = d.prompt
    val title = prompt.title.ifBlank { host(d.tab.url) }
    val trap = rememberTrap(a.dialog)
    val onHints = rememberHintsOf(a)
    when (prompt) {
        is PagePrompt.Message -> MessageView(title, prompt.text, bar, trap, onHints) { a.answerPrompt(null) }
        is PagePrompt.Question -> ConfirmView(title, prompt.text, "OK", "Cancel", bar, trap, onHints, { a.answerPrompt(false) }) { a.answerPrompt(true) }
        is PagePrompt.TextInput -> TypeView(title, prompt.text, prompt.value, "OK", bar, trap, onHints, { a.answerPrompt(null) }) { a.answerPrompt(it) }
        is PagePrompt.Choice -> PickView(title, prompt.options.map { Choice(it.label, it.selected, it.enabled, it.heading) }, bar, trap, onHints, { a.closeDialog() }) { i -> a.answerPrompt(prompt.options[i]) }
        is PagePrompt.Several -> SeveralView(
            title, prompt.options.mapIndexed { i, o -> Choice(o.label, prompt.isOn(i), o.enabled, o.heading) }, bar, trap, onHints,
            { a.closeDialog() }, { a.answerPrompt(true) },
        ) { prompt.turn(it) }
    }
}

/** What a page says: one button, B does the same. */
@Composable
fun MessageView(title: String, text: String, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit) {
    val first = remember { FocusRequester() }
    DialogFrame(
        title, bar, trap, first, oneHint("OK"), onHints, onClose, text = text.takeIf { it.isNotEmpty() && it.length <= SHORT },
        content = if (text.length > SHORT) ({ LongText(text) }) else null,
    ) { DialogButton("OK", focusRequester = first) { onClose() } }
}

/**
 * The kit's window for a value from 0 to 100. The focus starts on the bar: left and right change it in steps of 5 and stay there, A is Done. Cancel, B and
 * a tap beside it bring the old one back. A finger changes it while it moves and hears one sound when it lets go.
 */
@Composable
fun SliderView(title: String, start: Int, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onLive: (Int) -> Unit, onClose: () -> Unit, onDone: (Int) -> Unit) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    var value by remember { mutableIntStateOf(start.coerceIn(0, 100)) }
    var onBar by remember { mutableStateOf(true) }
    fun put(to: Int) { if (to != value) { value = to; onLive(to) } }
    // a finger on the number beside the bar only selects it: the bar follows a finger, and Done stands below
    val slider = rememberFocusItem({ if (MainActivity.instance?.byFinger != true) onDone(value) }, first, onFocus = { onBar = true })
    val cancel = rememberFocusItem(onClose, onFocus = { onBar = false })
    val done = rememberFocusItem({ onDone(value) }, onFocus = { onBar = false })
    DisposableEffect(onBar) { MainActivity.sideways = onBar; onDispose { MainActivity.sideways = false } }
    val hints = fireSliderHints(onBar).map { it.key to it.label }
    SideEffect { onHints(hints) }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        LaunchedEffect(title) { first.tryFocus() }
        Dimmed(bar) { onClose() }
        FireSliderDialog(
            title, value, 0, 100, 5, fireSliderWord(value, "%"), fire, Modifier.align(Alignment.Center).belowTime().solid(),
            barFocused = slider.focused, cancelFocused = cancel.focused, doneFocused = done.focused,
            barModifier = Modifier.onPreviewKeyEvent { e ->
                val by = when (e.nativeKeyEvent.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -5; KeyEvent.KEYCODE_DPAD_RIGHT -> 5; else -> 0 }
                // heard at the new volume, step by step
                if (by != 0 && e.type == KeyEventType.KeyDown) { val old = value; put((value + by).coerceIn(0, 100)); Sounds.step(value != old) }
                by != 0
            }.then(slider.modifier),
            cancelModifier = cancel.modifier, doneModifier = done.modifier, animate = LocalAnim.current, onSlide = { put(it) }, onLetGo = { Sounds.select() },
        )
    }
}

// ---- what can be done with a held link or picture ----

/** The kit's small menu, with a light dimming. It stands beside [at] (in the window) where there is room, on a narrow screen and without a place in the middle. */
@Composable
fun MenuView(
    title: String, rows: List<Pair<String, List<String>>>, at: Offset?, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onPick: (Int) -> Unit,
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val first = remember { FocusRequester() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val top = maxOf(LocalStrip.current, TIME_ROOM)
    val beside = at?.takeIf { !LocalCompact.current }
    SideEffect { onHints(WINDOW_HINTS) }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap).onGloballyPositioned { origin = it.positionInRoot() }) {
        LaunchedEffect(Unit) { first.tryFocus() }
        Dimmed(bar, light = true) { onClose() }
        val place = if (beside == null) Modifier.align(Alignment.Center).belowTime().padding(FireSpec.EDGE) else Modifier.align(Alignment.TopStart).layout { m, c ->
            val edge = FireSpec.EDGE.roundToPx()
            val least = edge + top.roundToPx()
            val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxHeight = (c.maxHeight - least - edge).coerceAtLeast(0)))
            val spot = beside - origin
            val right = spot.x.roundToInt() + edge
            val x = if (right + p.width + edge <= c.maxWidth) right else spot.x.roundToInt() - edge - p.width
            layout(p.width, p.height) {
                p.place(x.coerceIn(edge, maxOf(edge, c.maxWidth - p.width - edge)), spot.y.roundToInt().coerceIn(least, maxOf(least, c.maxHeight - p.height - edge)))
            }
        }
        FirePopupMenu(fire, place.solid(), overContent = true, animate = anim) {
            BasicText(
                title, Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp), style = fireTitle(FireType.MENU_TITLE, fire.text),
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            FireMenuRows(rows.size) { i ->
                val item = rememberFocusItem({ onPick(i) }, if (i == 0) first else null)
                FireRow(rows[i].first, fire, item.focused, item.modifier, icon = rows[i].second, animate = anim)
            }
        }
    }
}

@Composable
private fun SliderDialog(a: MainActivity, d: Dlg.Slider, bar: Dp) {
    DisposableEffect(d) { onDispose { d.live(null) } }
    SliderView(d.title, d.value, bar, rememberTrap(a.dialog), rememberHintsOf(a), { d.live(it) }, { a.closeDialog() }) { v -> a.dialog = null; d.onSave(v) }
}

// ---- updates ----

/** The kit's dialog of a new version. The focus starts on Update; Later, B and a tap beside it only close it. */
@Composable
fun UpdateView(update: FireUpdate, notes: FireUpdateNotes, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onUpdate: () -> Unit) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    SideEffect { onHints(WINDOW_HINTS) }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        LaunchedEffect(Unit) { first.tryFocus() }
        Dimmed(bar) { onClose() }
        val later = rememberFocusItem(onClose)
        val go = rememberFocusItem(onUpdate, first)
        FireUpdateDialog(
            update, notes, fire, Modifier.align(Alignment.Center).belowTime().solid(), laterFocused = later.focused, updateFocused = go.focused,
            laterModifier = later.modifier, updateModifier = go.modifier, animate = LocalAnim.current,
        )
    }
}

@Composable
private fun UpdateDialog(a: MainActivity, bar: Dp) =
    UpdateView(Updater.state(BuildConfig.VERSION_NAME), fireUpdateNotes(Updater.notes), bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }) {
        a.dialog = null
        Updater.install(a, a::toast, a::backupThenUpdate) { go ->
            a.dialog = Dlg.Confirm("Let Wildfire install updates?", "Android asks for it once. Turn on Wildfire on the next screen, then the update goes on by itself.", "Continue", "Not now", safe = false) { go() }
        }
    }

// ---- what changed ----

/** What the changelog says of [version], without its heading; "" when it is not in there. */
fun changesOf(changelog: String, version: String): String =
    changelog.replace("\r", "").split('\n').dropWhile { it.trim() != "## $version" }.drop(1).takeWhile { !it.startsWith("## ") }.joinToString("\n").trim()

@Composable
private fun ChangesDialog(a: MainActivity, bar: Dp) {
    val notes = remember {
        val all = runCatching { a.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() } }.getOrDefault("")
        fireUpdateNotes(changesOf(all, BuildConfig.VERSION_NAME), most = 20)
    }
    ChangesView(BuildConfig.VERSION_NAME, notes, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.dialogScroll = it }) { a.closeDialog() }
}

/** The kit's dialog of the installed version, without the internet. Close keeps the focus; up and down scroll ([onScroller] gets what does that). */
@Composable
fun ChangesView(version: String, notes: FireUpdateNotes, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onScroller: (((Int) -> Unit)?) -> Unit, onClose: () -> Unit) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val first = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { 80.dp.toPx() }
    SideEffect { onHints(oneHint("Close")) }
    DisposableEffect(step, anim) {
        onScroller { dir -> scope.launch { if (anim) scroll.animateScrollBy(dir * step) else scroll.scrollBy(dir * step) } }
        onDispose { onScroller(null) }
    }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        LaunchedEffect(Unit) { first.tryFocus() }
        Dimmed(bar) { onClose() }
        val close = rememberFocusItem(onClose, first)
        FireChangesDialog(
            "Wildfire", version, notes, fire, Modifier.align(Alignment.Center).belowTime().solid(), name = BuildConfig.UPDATE_NAME,
            closeFocused = close.focused, closeModifier = close.modifier, animate = anim, scroll = scroll,
        )
    }
}

// ---- about ----

/** The kit's window "About Wildfire". Close keeps the focus; up and down scroll where the screen is too low ([onScroller] gets what does that). */
@Composable
fun AboutView(version: String, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onScroller: (((Int) -> Unit)?) -> Unit, onClose: () -> Unit) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    val scroll = rememberScrollState()
    SideEffect { onHints(oneHint("Close")) }
    ScrollBySteps(scroll, 80.dp, onScroller)
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        LaunchedEffect(Unit) { first.tryFocus() }
        Dimmed(bar) { onClose() }
        FireAboutDialog(
            FireApp.Wildfire, version, "A web browser for handhelds, made for a controller.", fire, Modifier.align(Alignment.Center).belowTime().solid(),
            basedOn = listOf("Based on GeckoView, Firefox\u2019s engine, by Mozilla. With uBlock Origin by Raymond Hill and contributors."), scroll = scroll,
        ) { DialogButton("Close", focusRequester = first) { onClose() } }
    }
}

@Composable
private fun AboutDialog(a: MainActivity, bar: Dp) =
    AboutView(BuildConfig.VERSION_NAME, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.dialogScroll = it }) { a.closeDialog() }

/** Gives [onScroller] what moves [scroll] one [step] up (-1) or down (1), and takes it back when the text goes. */
@Composable
internal fun ScrollBySteps(scroll: androidx.compose.foundation.ScrollState, step: Dp, onScroller: (((Int) -> Unit)?) -> Unit) {
    val anim = LocalAnim.current
    val scope = rememberCoroutineScope()
    val px = with(LocalDensity.current) { step.toPx() }
    DisposableEffect(scroll, px, anim) {
        onScroller { dir -> scope.launch { if (anim) scroll.animateScrollBy(dir * px) else scroll.scrollBy(dir * px) } }
        onDispose { onScroller(null) }
    }
}

@Composable
private fun LearnConfirmDialog(a: MainActivity, bar: Dp) = LearnConfirmView(bar, rememberTrap(a.dialog), rememberHintsOf(a)) { a.closeDialog() }

/** The next A or B is the answer here, so there is no hint for either, and Cancel has no focus: a finger presses it, and Start does the same. */
@Composable
fun LearnConfirmView(bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit) {
    val none = remember { FocusRequester() }
    DialogFrame(
        "Press the button you use to confirm", bar, trap, none, emptyList(), onHints, onClose,
        // it takes the focus and shows nothing, so the D-pad reaches nothing behind the window
        text = "Then choose the letter on it.", content = { Box(Modifier.size(1.dp).focusRequester(none).stop()) },
    ) { FireButton("Cancel", LocalFire.current, false, Modifier.tap { onClose() }, style = FireButtonStyle.Quiet, animate = LocalAnim.current) }
}

/** The steps to the notifications of other apps. It stays open behind Android's settings, so both can be done one after the other, and closes by itself once the access is there. */
@Composable
private fun AccessDialog(a: MainActivity, bar: Dp) =
    AccessView(android.os.Build.VERSION.SDK_INT >= 33, bar, rememberTrap(a.dialog), rememberHintsOf(a), { a.closeDialog() }) { restricted ->
        a.startSafe(
            if (restricted) android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.packageName))
            else android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
    }

/** [restricted]: Android 13 and newer may grey Wildfire out first; that step is there only then. [onStep] gets true for it, false for turning the access on. */
@Composable
fun AccessView(restricted: Boolean, bar: Dp, trap: Modifier, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit, onStep: (restricted: Boolean) -> Unit) {
    val steps = listOfNotNull(
        if (restricted) Choice("Allow restricted settings", false, sub = "If Android greys Wildfire out: \u22EE in App info") else null,
        Choice("Turn on Wildfire", false, sub = "Notification access, in Android's settings"),
    )
    PickView(
        "Notification access", steps, bar, trap, onHints, onClose,
        text = "Wildfire can show the notifications of your other apps in the quick menu. Nothing is stored or sent anywhere.",
    ) { onStep(restricted && it == 0) }
}

/** The saved sign-ins: the row copies the password, X or the round X removes it. */
@Composable
private fun PasswordsDialog(a: MainActivity, bar: Dp) {
    val list = Passwords.items.sortedBy { it.host }
    PasswordsView(
        list.map { Triple(it.guid, it.host, it.username) }, bar, rememberTrap(a.dialog),
        onCopy = { i ->
            val cm = a.getSystemService(android.content.ClipboardManager::class.java)
            val clip = android.content.ClipData.newPlainText("Password", list[i].password)
            clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            cm?.setPrimaryClip(clip)
            a.toast("Password copied", ok = true)
        },
        onRemove = { i -> Passwords.remove(list[i]) },
        onClear = {
            a.dialog = Dlg.Confirm("Remove every password?", "Wildfire forgets all ${list.size} saved sign-ins.", "Remove all", danger = true, onNo = { a.dialog = Dlg.Passwords }) {
                Passwords.clear(); a.toast("Passwords removed", ok = true)
            }
        },
        onHints = rememberHintsOf(a), onClose = { a.closeDialog() },
    )
}

/** Shown once after Wildfire closed by itself. Nothing is sent: Report copies the details and opens a new issue on GitHub. */
@Composable
private fun CrashDialog(a: MainActivity, d: Dlg.Crash, bar: Dp) {
    fun copy() = a.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Wildfire crash", d.report))
    CrashView(
        bar > 0.dp, rememberTrap(a.dialog), { a.closeDialog(); Sounds.select() },
        onCopy = { copy(); a.toast("Copied", ok = true) },
        onReport = {
            copy()
            a.dialog = null
            a.openUrlInNewTab("https://github.com/robsretroroom/wildfire_browser/issues/new?title=" + android.net.Uri.encode("Crash in " + BuildConfig.VERSION_NAME))
            a.toast("Copied. Paste it into the issue", ok = true, toDo = true)
        },
    )
}

/** The kit's error layout over the whole screen, with its own hint bar ([hints]: there is one). The focus starts on Continue. */
@Composable
fun CrashView(hints: Boolean, trap: Modifier, onContinue: () -> Unit, onCopy: () -> Unit, onReport: () -> Unit) {
    val fire = LocalFire.current
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().then(trap).solid()) {
        LaunchedEffect(Unit) { first.tryFocus() }
        FireBackdrop(fire) {
            Column(Modifier.fillMaxSize()) {
                FireStateScreen(
                    "Wildfire stopped",
                    "Something went wrong the last time. Nothing was sent anywhere. Copying the details into a report on GitHub helps to fix it. Your pages are not in it.",
                    fire, Modifier.weight(1f), mark = { FireDimMark(FireApp.Wildfire, fire) },
                ) {
                    val buttons = @Composable {
                        CrashButton("Continue", first, FireButtonStyle.Primary, onContinue)
                        CrashButton("Copy details", onClick = onCopy)
                        CrashButton("Report on GitHub", onClick = onReport)
                    }
                    // three do not fit beside each other on an upright phone
                    if (LocalCompact.current) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FireDialogSpec.BUTTON_GAP)) { buttons() } else buttons()
                }
                if (hints) HintBar(listOf("A" to "Select", "B" to "Continue"))
            }
        }
    }
}

@Composable
private fun CrashButton(label: String, focusRequester: FocusRequester? = null, style: FireButtonStyle = FireButtonStyle.Glass, onClick: () -> Unit) {
    val item = rememberFocusItem(onClick, focusRequester)
    FireButton(label, LocalFire.current, item.focused, item.modifier, style = style, animate = LocalAnim.current)
}
