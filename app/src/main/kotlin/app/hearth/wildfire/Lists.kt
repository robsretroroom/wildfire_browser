package app.hearth.wildfire

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.FireButton
import app.hearth.wildfire.firelight.FireButtonStyle
import app.hearth.wildfire.firelight.FireDialogCard
import app.hearth.wildfire.firelight.FireDownload
import app.hearth.wildfire.firelight.FireDialogSpec
import app.hearth.wildfire.firelight.FireIcon
import app.hearth.wildfire.firelight.FireIconButton
import app.hearth.wildfire.firelight.FireIcons
import app.hearth.wildfire.firelight.FireType
import app.hearth.wildfire.firelight.fireListFade
import app.hearth.wildfire.firelight.fireInk
import app.hearth.wildfire.firelight.fireSideFade
import app.hearth.wildfire.firelight.fireText
import app.hearth.wildfire.firelight.wildfire.FireWildfireRow
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.itemShare
import app.hearth.wildfire.firelight.wildfire.onFocus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// ---- Bookmarks, History and Downloads: a window with a list, over the dimmed page ----

/** What of a list window has the focus: a row, the button beside it (Pause), the round X, one of the window's own buttons, or nothing that A does something on. */
enum class ListPart { ROW, WORK, SIDE, BUTTON, NOTHING }

/** Where the focus is in a list window, for its hints, and which row it goes to: [first] at the start, the next one after a row is gone. */
class ListSpot(first: Int = 0) {
    var part by mutableStateOf(ListPart.ROW)
        private set
    var row by mutableIntStateOf(-1)
        private set
    /** The row that still has to get the focus, or -1. */
    var goTo by mutableIntStateOf(first)

    /** The row the hints are about: the one with the focus, or the one about to get it. */
    val shown get() = if (row >= 0) row else goTo.coerceAtLeast(0)

    fun on(i: Int, p: ListPart) { row = i; part = p; goTo = -1 }
    fun off(p: ListPart) { part = p }
    /** Row [i] was taken off the list, which has [left] rows now: the one in its place gets the focus, as when a tab closes. */
    fun gone(i: Int, left: Int) { row = -1; part = ListPart.ROW; goTo = i.coerceAtMost(left - 1).coerceAtLeast(0) }
}

private const val FAR = 10_000

/** How many pixels of the list lie above and below what shows; at least, [FAR] when whole rows do. */
private fun LazyListState.above() = if (firstVisibleItemIndex > 0) FAR else firstVisibleItemScrollOffset
private fun LazyListState.below(): Int {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return 0
    return if (last.index < info.totalItemsCount - 1) FAR else (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).coerceAtLeast(0)
}

/** The rows in view, from the upper edge of the list, and the next one below them, which is taken to be as high as the last. */
private fun LazyListState.spots(): List<RowSpot> {
    val info = layoutInfo
    val seen = info.visibleItemsInfo.map { RowSpot(it.offset - info.viewportStartOffset, it.offset - info.viewportStartOffset + it.size, false) }
    val last = seen.lastOrNull() ?: return seen
    if (info.visibleItemsInfo.last().index == info.totalItemsCount - 1) return seen
    val top = last.end + info.mainAxisItemSpacing
    return seen + RowSpot(top, top + last.end - last.top, false)
}

/**
 * A window with a list: the kit's solid card, 640 wide, over the dimmed page, ending [bar] above the bottom (the hint bar).
 * Only the list scrolls, with a soft fade. [top] are buttons above it, [note] is a line above
 * it, [foot] one below, [clear] is "Clear all" at the bottom right, [empty] the
 * line in place of an empty list. The focus starts on the first row; without one, on the first button of [top], or on nothing.
 */
@Composable
fun ListWindow(
    title: String,
    bar: Dp,
    trap: Modifier,
    spot: ListSpot,
    count: Int,
    empty: String,
    onClose: () -> Unit,
    top: (@Composable (FocusRequester) -> Unit)? = null,
    note: String? = null,
    foot: String? = null,
    clear: (() -> Unit)? = null,
    clearLabel: String = "Clear all",
    /** A long list begins at the top, over the time, so more of its rows are whole. */
    overTime: Boolean = true,
    rows: LazyListScope.() -> Unit,
) {
    val fire = LocalFire.current
    val list = rememberLazyListState()
    val start = remember { FocusRequester() }
    LaunchedEffect(count == 0) { if (count == 0) { spot.off(if (top == null) ListPart.NOTHING else ListPart.BUTTON); start.tryFocus() } }
    // the lower edge of the list goes through the words of a row while more follow: at the opening by its height, later by a little scrolling
    val density = LocalDensity.current
    val turned = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    var most by remember(turned) { mutableStateOf(Dp.Unspecified) }
    LaunchedEffect(turned) {
        androidx.compose.runtime.snapshotFlow { list.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        val room = list.layoutInfo.viewportSize.height
        val high = listCut(room, list.spots(), density)
        if (high < room) most = with(density) { high.toDp() }
    }
    RestingEdge(list) {
        val at = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == spot.row && spot.part != ListPart.BUTTON }
        val top = at?.let { it.offset - list.layoutInfo.viewportStartOffset }
        edgeShift(list.spots(), list.layoutInfo.viewportSize.height, if (at != null && top != null) RowSpot(top, top + at.size, false) else null, list.above(), list.below(), density)
    }
    // the row that should get the focus went too (the same page saved twice): the last one gets it
    LaunchedEffect(count, spot.goTo) { if (count > 0 && spot.goTo >= count) spot.goTo = count - 1 }
    Box(Modifier.fillMaxSize().padding(bottom = bar).then(trap)) {
        // the layer that closes it lies behind the card, never around it (FireScrim)
        Dimmed(bar) { onClose() }
        FireDialogCard(
            title, fire, Modifier.align(Alignment.Center).belowTime(overTime) { list.canScrollForward || list.canScrollBackward }.then(if (overTime) Modifier.liesOverTime() else Modifier).solid(), maxWidth = FireDialogSpec.WIDE, buttonsTop = if (clear != null) 8.dp else 0.dp,
            content = {
                if (top != null) {
                    val across = rememberScrollState()
                    val reach = with(LocalDensity.current) { SIDE_FADE.toPx() }
                    CompositionLocalProvider(LocalFocusAir provides SIDE_AIR) { Row(
                        Modifier.fillMaxWidth().edgeAir(horizontal = true)
                            .fireSideFade({ (across.value / reach).coerceIn(0f, 1f) }, { ((across.maxValue - across.value) / reach).coerceIn(0f, 1f) })
                            .horizontalScroll(across).edgeAirInside(horizontal = true).padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) { top(start) } }
                }
                if (note != null && count > 0) BasicText(note, Modifier.padding(bottom = 8.dp), style = fireText(FireType.SMALL, fire.sub))
                if (count == 0) BasicText(
                    // without a button to start on the line itself takes the focus, so the D-pad and A never reach what is behind the window
                    empty, Modifier.fillMaxWidth().padding(vertical = 8.dp).then(if (top == null) Modifier.focusRequester(start).stop() else Modifier),
                    style = fireText(FireType.BODY, fire.sub),
                )
                // 12 wider than the card's content on both sides, so the glow of a focused row is not cut off
                else CompositionLocalProvider(LocalFocusAir provides NEXT_ROW) {
                    LazyColumn(
                        Modifier.weight(1f, fill = false).heightIn(max = most).fillMaxWidth().edgeAir(horizontal = true).fireListFade(list),
                        list, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
                        content = rows,
                    )
                }
                if (foot != null) BasicText(foot, Modifier.padding(top = 8.dp), style = fireText(FireType.SMALL, fire.sub))
            },
        ) { if (clear != null) WindowButton(clearLabel, spot, onClick = clear) }
    }
}

/** How far a row that scrolls sideways fades at its ends, and the room the focused item keeps from them. */
internal val SIDE_FADE = 34.dp
internal val SIDE_AIR = 36.dp

/** Whether the row an icon stands in has the focus. */
private val LocalRowFocused = compositionLocalOf { false }

/** The icon of a row, in the colours of the kit's row: the text's, and the accent's dark tone on the cream of focus. */
@Composable
private fun RowIcon(icon: List<String>) {
    val fire = LocalFire.current
    FireIcon(icon, fireInk(LocalRowFocused.current, fire.onFocusAccent, fire.text, LocalAnim.current), size = 20.dp)
}

/** One of the window's own buttons, the kit's quiet pill. A greyed one keeps its place, but A does nothing on it. */
@Composable
private fun WindowButton(label: String, spot: ListSpot, icon: List<String>? = null, focusRequester: FocusRequester? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val item = rememberFocusItem(
        onClick, focusRequester, enabled = enabled,
        onFocus = { spot.off(if (enabled) ListPart.BUTTON else ListPart.NOTHING); MainActivity.removeFocused = null },
    )
    FireButton(
        label, LocalFire.current, item.focused, item.modifier.then(if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.4f }),
        style = FireButtonStyle.Quiet, icon = icon, animate = LocalAnim.current,
    )
}

/**
 * A row of a list window and, with [onRemove], the round X beside it, a focus stop of its own. X on the controller removes from
 * both. [onHold] is what holding A does: moving a bookmark, or removing. [work] is the word of a button between the two, which does the
 * same as A on the row (a download: Pause, Continue, Start again); when it goes while it has the focus, the row gets it. [opens]: A does something on the row.
 */
@Composable
private fun WindowRow(
    i: Int, spot: ListSpot, title: String, sub: String, onOpen: () -> Unit, onRemove: (() -> Unit)?, onHold: (() -> Unit)? = onRemove,
    chevron: Boolean = false, opens: Boolean = true, work: String? = null, ember: Boolean? = null, download: FireDownload? = null, file: Boolean = false, lead: @Composable () -> Unit,
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val here = remember { FocusRequester() }
    val row = rememberFocusItem(onOpen, here, onFocus = { spot.on(i, ListPart.ROW); MainActivity.removeFocused = onRemove }, onLongClick = onHold, enabled = opens)
    // asks until it has the focus: the window may not be ready for it at once
    LaunchedEffect(spot, spot.goTo, i) {
        if (spot.goTo != i) return@LaunchedEffect
        repeat(25) { here.tryFocus(); delay(60) }
        if (spot.goTo == i) spot.goTo = -1
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FireWildfireRow(title, sub, fire, row.focused, row.modifier.weight(1f), animate = anim, chevron = chevron, ember = ember, download = download, file = file) {
            // the icon reads its colours from the palette: dark on the cream of focus
            CompositionLocalProvider(LocalPal provides LocalPal.current.onFocus(fire, itemShare(row.focused, anim))) {
                CompositionLocalProvider(LocalRowFocused provides row.focused) { lead() }
            }
        }
        if (work != null) {
            val button = rememberFocusItem(onOpen, onFocus = { spot.on(i, ListPart.WORK); MainActivity.removeFocused = onRemove })
            FireButton(work, fire, button.focused, button.modifier, style = FireButtonStyle.Quiet, animate = anim)
        }
        LaunchedEffect(work == null) { if (work == null && spot.row == i && spot.part == ListPart.WORK) spot.goTo = i }
        if (onRemove != null) {
            val side = rememberFocusItem({ Sounds.back(); onRemove() }, onFocus = { spot.on(i, ListPart.SIDE); MainActivity.removeFocused = onRemove })
            Box(side.modifier) { FireIconButton(FireIcons.close, "Remove", fire, side.focused, style = FireButtonStyle.Quiet, animate = anim) }
            SideEffect { if (row.focused || side.focused) MainActivity.removeFocused = onRemove }
        }
    }
}

/** The hints of a list window: only what a button does where the focus is. On the round button A and X do the same: one hint, as in Tabs. */
private fun listHints(spot: ListSpot, open: Boolean, remove: String?, back: String = "Close", openLabel: String = "Open"): List<Pair<String, String>> = when (spot.part) {
    ListPart.ROW, ListPart.WORK -> listOfNotNull(if (open) "A" to openLabel else null, remove?.let { "X" to it })
    ListPart.SIDE -> listOfNotNull(remove?.let { "A/X" to it })
    ListPart.BUTTON -> listOf("A" to "Select")
    ListPart.NOTHING -> emptyList()
} + ("B" to back)

/** Gives the hints of the open dialog or window to the hint bar, and takes them back when it closes. */
@Composable
fun rememberHintsOf(a: MainActivity): (List<Pair<String, String>>) -> Unit {
    DisposableEffect(Unit) { onDispose { a.dialogHints = null } }
    return remember { { a.dialogHints = it } }
}

// ---- bookmarks ----

/** One entry of the bookmarks list: a folder, or a bookmark. */
sealed class Entry {
    class Folder(val name: String, val count: Int) : Entry()
    class Mark(val b: Bookmark) : Entry()
}

/** What the bookmarks window can do; [BookmarksDialog] gives it the real things. */
class BookmarkActions(
    val open: (Bookmark) -> Unit = {}, val remove: (Bookmark) -> Unit = {}, val move: (Bookmark) -> Unit = {}, val enter: (String) -> Unit = {},
    val leave: () -> Unit = {}, val rename: () -> Unit = {}, val removeFolder: () -> Unit = {},
    val newFolder: () -> Unit = {}, val import: () -> Unit = {}, val export: () -> Unit = {},
)

/** The bookmarks window from its data alone, so the pictures can draw it too: folders first, then the bookmarks outside any; or one folder's. */
@Composable
fun BookmarksView(
    folder: String?, entries: List<Entry>, canExport: Boolean, bar: Dp, trap: Modifier, act: BookmarkActions, onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit,
) {
    val spot = remember { ListSpot() }
    val at = entries.getOrNull(spot.shown)
    val hints = listHints(spot, open = at != null, remove = if (at is Entry.Mark) "Remove" else null, back = if (folder != null) "Back" else "Close")
    SideEffect { onHints(hints) }
    // the same page can be saved twice: its rows are told apart by their order
    val keys = remember(entries) {
        val seen = HashMap<String, Int>()
        entries.map { e ->
            val k = when (e) { is Entry.Folder -> "folder ${e.name}"; is Entry.Mark -> "page ${e.b.url}" }
            val n = seen.merge(k, 1, Int::plus)
            "$n $k"
        }
    }
    ListWindow(
        folder ?: "Bookmarks", bar, trap, spot, entries.size,
        empty = if (folder != null) "Nothing in this folder yet. Hold ${LocalLook.current.confirmLetter} on a bookmark, or touch and hold it, to move it here."
        else "No bookmarks yet. Save a page with Bookmark in the quick menu.",
        onClose = onClose,
        top = { first ->
            if (folder != null) {
                WindowButton("All bookmarks", spot, FireIcons.back, first) { act.leave() }
                WindowButton("Rename", spot) { act.rename() }
                WindowButton("Remove folder", spot) { act.removeFolder() }
            } else {
                WindowButton("New folder", spot, FireIcons.plus, first) { act.newFolder() }
                WindowButton("Import", spot) { act.import() }
                WindowButton("Export", spot, enabled = canExport) { act.export() }
            }
        },
        foot = if (entries.none { it is Entry.Mark }) null
        else if (LocalTouched.current) "Touch and hold a bookmark to move it to a folder" else "Hold ${LocalLook.current.confirmLetter} on a bookmark to move it to a folder",
    ) {
        itemsIndexed(entries, key = { i, _ -> keys[i] }) { i, e ->
            when (e) {
                is Entry.Folder -> WindowRow(i, spot, e.name, if (e.count == 1) "1 bookmark" else "${e.count} bookmarks", { act.enter(e.name) }, null, chevron = true) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { RowIcon(FireIcons.folder) }
                }
                is Entry.Mark -> WindowRow(i, spot, e.b.title, host(e.b.url), { act.open(e.b) }, { spot.gone(i, entries.size - 1); act.remove(e.b) }, onHold = { act.move(e.b) }) {
                    SiteIcon(host(e.b.url), e.b.title, 28.dp)
                }
            }
        }
    }
}

// ---- history ----

/** The history window from its data alone. [ago] says when a page was visited. */
@Composable
fun HistoryView(
    list: List<Visit>, ago: (Long) -> String, bar: Dp, trap: Modifier, onOpen: (Visit) -> Unit, onRemove: (Visit) -> Unit, onClear: () -> Unit,
    onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit,
) {
    val spot = remember { ListSpot() }
    val hints = listHints(spot, open = list.isNotEmpty(), remove = if (list.isEmpty()) null else "Remove")
    SideEffect { onHints(hints) }
    ListWindow(
        "History", bar, trap, spot, list.size, "Pages you visit in normal tabs show up here. Private tabs leave no history.", onClose,
        clear = if (list.isEmpty()) null else onClear,
    ) {
        itemsIndexed(list, key = { _, v -> v.url + v.time }) { i, v ->
            val name = v.title.ifBlank { host(v.url) }
            WindowRow(i, spot, name, "${host(v.url)} · ${ago(v.time)}", { onOpen(v) }, { spot.gone(i, list.size - 1); onRemove(v) }) { SiteIcon(host(v.url), name, 28.dp) }
        }
    }
}

// ---- downloads ----

/** The saved sign-ins from their data alone: a row copies its password, X or the round X removes it. */
@Composable
fun PasswordsView(
    list: List<Triple<String, String, String>>, bar: Dp, trap: Modifier, onCopy: (Int) -> Unit, onRemove: (Int) -> Unit, onClear: () -> Unit,
    onHints: (List<Pair<String, String>>) -> Unit, onClose: () -> Unit,
) {
    val spot = remember { ListSpot() }
    val hints = listHints(spot, open = list.isNotEmpty(), remove = if (list.isEmpty()) null else "Remove", openLabel = "Copy")
    SideEffect { onHints(hints) }
    ListWindow(
        "Passwords", bar, trap, spot, list.size, "After you sign in on a site, Wildfire offers to keep the password. Saved ones show up here.", onClose,
        note = "Press one to copy its password. They are kept encrypted on this device only.",
        clear = if (list.isEmpty()) null else onClear, clearLabel = "Remove all", overTime = false,
    ) {
        // each is its key, its site and its user name
        itemsIndexed(list, key = { _, l -> l.first }) { i, (_, site, user) ->
            WindowRow(i, spot, site, user.ifEmpty { "(no name)" }, { onCopy(i) }, { spot.gone(i, list.size - 1); onRemove(i) }) { SiteIcon(site, site, 28.dp) }
        }
    }
}

/**
 * The downloads window from its data alone: A opens what is done and pauses or goes on with what is not; X removes. "Clear finished"
 * takes what is done off the list. [onRemove] gets the row too: what is not complete asks first. The focus starts on row [start].
 */
@Composable
fun DownloadsView(
    list: List<Download>, bar: Dp, trap: Modifier, onOpen: (Download) -> Unit, onRemove: (Int, Download) -> Unit, onClear: () -> Unit,
    onHints: (List<Pair<String, String>>) -> Unit, start: Int = 0, onClose: () -> Unit,
) {
    val spot = remember { ListSpot(start) }
    val at = list.getOrNull(spot.shown)
    val hints = listHints(spot, open = at != null && (at.complete || at.word != null), remove = if (at == null) null else "Remove", openLabel = at?.word ?: "Open")
    SideEffect { onHints(hints) }
    ListWindow(
        "Downloads", bar, trap, spot, list.size, "Files you download show up here, and in Android's Download folder.", onClose,
        clear = if (list.none { it.complete }) null else ({
            // the button goes with what it clears: the focus goes to the first download that is not complete, if there is one
            spot.gone(0, list.count { !it.complete })
            onClear()
        }), clearLabel = "Clear finished",
    ) {
        itemsIndexed(list, key = { _, d -> d.id }) { i, d ->
            // while it stands still only a bar that shows how far it is: one of an unknown size would move
            val bar = d.state == DState.RUNNING || (d.total > 0 && (d.state == DState.PAUSED || d.state == DState.WAITING))
            WindowRow(
                i, spot, d.name, if (d.complete && LocalTouched.current) listOf(d.line, "Tap to open").filter { it.isNotEmpty() }.joinToString(" \u00B7 ") else d.line, { onOpen(d) }, { if (d.complete) spot.gone(i, list.size - 1); onRemove(i, d) }, opens = d.complete || d.word != null, work = d.word,
                ember = when (d.state) { DState.DONE -> true; DState.FAILED -> false; else -> null },
                download = if (bar) FireDownload(if (d.total > 0) d.done.toFloat() / d.total else null) else null,
                file = true,
            ) { Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { RowIcon(FireIcons.page) } }
        }
    }
}

/**
 * Downloads (quick menu): A opens a finished file, pauses one that runs and goes on with one that stopped. X takes a finished one off the
 * list; its file stays. One that is not complete is asked about first, as what is loaded so far goes with it.
 */
@Composable
fun DownloadsDialog(a: MainActivity, bar: Dp) {
    DownloadsView(
        Downloads.items, bar, rememberTrap(a.dialog),
        onOpen = {
            if (it.complete) { if (!Downloads.open(a, it)) a.toast("No app here can open this file. Install one for it", ok = false) }
            else if (!Downloads.press(a, a.prefs, it)) a.toast("Put the SD card of this download back in", ok = false)
        },
        onRemove = { i, d ->
            if (d.complete) Downloads.remove(a, a.prefs, d) else {
                a.downloadsAt = i
                a.dialog = Dlg.Confirm("Remove ${d.name}?", "What is loaded so far is deleted.", "Remove", danger = true, onNo = { a.dialog = Dlg.Downloads }) {
                    Downloads.remove(a, a.prefs, d)
                    a.downloadsAt = i.coerceAtMost(Downloads.items.lastIndex).coerceAtLeast(0)
                    a.dialog = Dlg.Downloads
                }
            }
        },
        onClear = { Sounds.back(); Downloads.clear(a.prefs) }, onHints = rememberHintsOf(a), start = a.downloadsAt, onClose = { a.closeDialog() },
    )
}

/** History (quick menu, Settings): A opens a page, X or the round X takes it off the list, "Clear all" asks first. */
@Composable
fun HistoryDialog(a: MainActivity, bar: Dp) {
    HistoryView(
        History.items, { ago(it) }, bar, rememberTrap(a.dialog),
        onOpen = { a.openUrl(it.url) }, onRemove = { History.remove(it) },
        onClear = {
            a.dialog = Dlg.Confirm("Clear history?", "Every visited page is removed from this list.", "Clear", danger = true, onNo = { a.dialog = Dlg.History }) {
                History.clear(); a.toast("History cleared", ok = true)
            }
        },
        onHints = rememberHintsOf(a), onClose = { a.closeDialog() },
    )
}

/**
 * Bookmarks (Y): A opens, holding A (or a long touch) moves a bookmark to a folder, X removes. In a folder the first button and
 * B lead back.
 */
@Composable
fun BookmarksDialog(a: MainActivity, bar: Dp) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val folder = a.bookmarkFolder
    val all = a.prefs.bookmarks
    val entries: List<Entry> = remember(folder, all, a.prefs.folders) {
        if (folder == null) a.prefs.folders.map { f -> Entry.Folder(f, all.count { it.folder == f }) } + all.filter { it.folder.isEmpty() }.map { Entry.Mark(it) }
        else all.filter { it.folder == folder }.map { Entry.Mark(it) }
    }
    val act = BookmarkActions(
        open = { a.openUrl(it.url) }, remove = { a.removeBookmark(it) }, move = { moveBookmark(a, it) }, enter = { a.bookmarkFolder = it },
        leave = { a.bookmarkFolder = null }, rename = { if (folder != null) renameFolder(a, folder) },
        removeFolder = {
            if (folder != null) a.dialog = Dlg.Confirm("Remove the folder $folder?", "Its bookmarks stay, outside any folder.", "Remove", danger = true, onNo = { a.dialog = Dlg.Bookmarks }) {
                a.removeFolder(folder); a.dialog = Dlg.Bookmarks
            }
        },
        newFolder = { newFolder(a, null) }, import = { a.importBookmarks() }, export = { a.exportBookmarks() },
    )
    val trap = rememberTrap(a.dialog)
    val onHints = rememberHintsOf(a)
    // a folder is a list of its own: from its top, with the focus on its first row
    androidx.compose.runtime.key(folder) { BookmarksView(folder, entries, all.isNotEmpty(), bar, trap, act, onHints) { a.closeDialog() } }
}
