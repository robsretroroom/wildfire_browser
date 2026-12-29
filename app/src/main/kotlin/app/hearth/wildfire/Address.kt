package app.hearth.wildfire

import app.hearth.wildfire.firelight.FireType
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.FireScrim
import app.hearth.wildfire.firelight.FireSpec
import app.hearth.wildfire.firelight.fireText
import app.hearth.wildfire.firelight.wildfire.FireWildfireSuggestions
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.WildfireSuggestion
import kotlinx.coroutines.delay

// ---- typing an address ----

/** The room between the header and the suggestions, and between the address bar and the header's bottom edge. */
private val UNDER = 6.dp
/** The sides of a narrow screen, as everywhere there. */
private val SIDE = 16.dp

/**
 * Typing an address, in the header (board "Wildfire — address suggestions"): the address bar is the field, with the whole
 * address selected; under it, over the dimmed page, what was visited and what the search engine suggests. It is still
 * [Dlg.Address], so B, Android's back and where the focus returns to work as in every dialog. [bar] is where the header's
 * address bar stands on the screen, [barHeight] how much the hint bar takes at the bottom (0 when it is away).
 */
@Composable
fun AddressScreen(a: MainActivity, bar: Rect, barHeight: Dp) {
    val t = a.browser.tab
    val start = remember { if (t == null || t.isStart) "" else t.url }
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { field.tryFocus(); keyboard?.show() }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val typed = value.text
    val private = t?.private == true
    LaunchedEffect(typed) {
        if (typed == start || typed.isBlank() || private || !a.prefs.suggestions || typed.contains("://")) { suggestions = emptyList(); return@LaunchedEffect }
        delay(180)
        Suggest.get(a.prefs, typed) { if (value.text == typed) suggestions = it }
    }
    val visits = if (typed == start || private) emptyList() else History.matches(typed)
    val words = suggestions.filter { it != typed }
    // for the hints and for Start, which goes to what was typed; A on the field opens the keyboard again
    SideEffect {
        a.addressTyped = typed
        a.addressKeyboard = { field.tryFocus(); keyboard?.show() }
    }
    DisposableEffect(Unit) { onDispose { a.addressTyped = ""; a.addressOnRow = false; a.addressKeyboard = null } }
    AddressView(
        bar = bar,
        barHeight = barHeight,
        value = value,
        onValue = { value = it },
        hint = "Search with ${searchNames.getOrElse(a.prefs.search) { searchNames[0] }} or type an address",
        items = visits.map { WildfireSuggestion(it.title.ifBlank { host(it.url) }, "History") } + words.map { WildfireSuggestion(it, "Search") },
        field = field,
        // the dialogs' own way to take the controller and keep it inside
        trap = rememberTrap(a.dialog),
        onRow = { a.addressOnRow = it },
        onGo = { a.go(value.text) },
        onOpen = { i -> if (i < visits.size) a.go(visits[i].url) else words.getOrNull(i - visits.size)?.let { a.go(it) } },
        onClose = { a.closeDialog() },
    )
}

/** The hints while typing an address: what A does here, B, and Start once there is something to go to. */
fun addressHints(onRow: Boolean, typed: String): List<Pair<String, String>> =
    listOf("A" to (if (onRow) "Open" else "Type"), "B" to "Cancel") + (if (typed.isBlank()) emptyList() else listOf("Start" to "Go"))

/** What [AddressScreen] draws, from its data alone, so the pictures can draw it too. The focus stops are the field, then each suggestion. */
@Composable
fun AddressView(
    bar: Rect,
    barHeight: Dp,
    value: TextFieldValue,
    onValue: (TextFieldValue) -> Unit,
    hint: String,
    items: List<WildfireSuggestion>,
    field: FocusRequester,
    trap: Modifier,
    onRow: (Boolean) -> Unit,
    onGo: () -> Unit,
    onOpen: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val density = LocalDensity.current
    val left = with(density) { bar.left.toDp() }
    val top = with(density) { bar.top.toDp() }
    val w = with(density) { bar.width.toDp() }
    val h = with(density) { bar.height.toDp() }
    val under = top + h + UNDER
    val wide = LocalCompact.current && LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    var typing by remember { mutableStateOf(true) }
    val rows = items.mapIndexed { i, _ -> key(i) { rememberFocusItem({ onOpen(i) }) } }
    val row = rows.indexOfFirst { it.focused }
    SideEffect { onRow(row >= 0) }
    // the suggestion with the focus is gone (the list got shorter): the focus goes back to the field, never out of here
    LaunchedEffect(typing, row) { if (!typing && row < 0) { delay(100); field.tryFocus() } }
    Box(Modifier.fillMaxSize().then(trap)) {
        // a tap on the rest of the header or on the dimmed page cancels; the hint bar stays free, so its hints can be tapped
        Box(Modifier.fillMaxWidth().height(under).tap { onClose() })
        Box(Modifier.fillMaxSize().padding(top = under, bottom = barHeight)) { FireScrim(fire, Modifier.tap { onClose() }) }
        // Wildfire's own text field over the header's address bar, which draws the pill and the focus
        val ink = if (typing) fire.onFocus else fire.text
        CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(fire.onFocusAccent, fire.accent.copy(alpha = 0.35f))) {
            BasicTextField(
                value, onValue,
                Modifier.offset(left, top).size(w, h).focusRequester(field).onFocusChanged { typing = it.isFocused }.padding(horizontal = 18.dp),
                textStyle = fireText(FireType.ROW, ink, FontWeight.Normal),
                singleLine = true,
                cursorBrush = SolidColor(fire.onFocusAccent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (value.text.isEmpty()) BasicText(hint, style = fireText(FireType.ROW, if (typing) fire.onFocusSub else fire.sub, FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                },
            )
        }
        // as wide as the address bar; on an upright phone, where that is narrow, as the screen's content (16 from each side). It ends above the hint bar or the keyboard and scrolls inside when it is higher
        if (items.isNotEmpty()) FireWildfireSuggestions(
            items, row, fire,
            Modifier.padding(start = if (wide) SIDE else left, end = if (wide) SIDE else 0.dp, top = under + UNDER, bottom = barHeight + FireSpec.EDGE)
                .then(if (wide) Modifier.fillMaxWidth() else Modifier.width(w)).solid(),
            animate = anim,
            rowModifier = { rows[it].modifier },
        )
    }
}
