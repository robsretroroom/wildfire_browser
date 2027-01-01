package app.hearth.wildfire

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire

/** Marks a part of the screen that the tour can point at. */
fun Modifier.tourTarget(key: String) = this.onGloballyPositioned { MainActivity.instance?.tourRects?.set(key, it.boundsInRoot()) }

/** One card: what it lights ([target]), the controller key it explains ([key], lit in the hint bar too), and its words. */
private class TourStep(val target: String?, val key: String?, val title: String, val pad: String, val touch: String, val touchTarget: String? = target)

private const val MENU_HOLDS = "Wildfire with its settings, bookmarks, history and downloads, and quick settings"
private const val MENU_BOOKMARKS = "The quick menu opens your bookmarks and their folders, and saves the page you are on."

/** The setup already covered the settings: the tour only shows the buttons, five cards. */
private fun tourSteps(ember: Boolean, look: Look) = listOf(
    TourStep("address", "X", "The address bar",
        "${look.xLetter} opens it from anywhere. Hold ${look.xLetter} to find something on the page." + if (ember) " For typing with the controller, try Ember, the keyboard in the same design." else "",
        "Tap it to search or to type an address."),
    TourStep("page", null, "Moving around",
        "The D-pad jumps from link to link, the left stick moves a cursor and the right stick scrolls. Hold L1 or R1 to steer the cursor with the D-pad. L2 and R2 zoom.",
        "Scroll and tap as usual. Scrolling down hides the bars, scrolling up brings them back."),
    TourStep("tabs", "Start", "Tabs",
        "After the tour, Start slides your tabs down from the top, with a new tab there. R1 shows the private tabs, L1 the normal ones. Down from a tab reaches its X.",
        "This button slides your tabs down from the top. Swipe a tab sideways, or touch its X, to close it."),
    TourStep("menu", "Select", "The quick menu",
        "After the tour, Select opens it: this page, $MENU_HOLDS.",
        "This button opens it: this page, $MENU_HOLDS."),
    TourStep(null, "Y", "Bookmarks",
        "${look.yLetter} opens your bookmarks and their folders. Save the page you are on from the quick menu.",
        "This button opens your bookmarks and their folders. Save the page you are on from the quick menu.", touchTarget = "bookmarks"),
)

/**
 * The holes around [items]: [air] wider on every side, less where two would touch, and never past the edge of the screen, as in
 * Hearth's tour. A hole in the header or the hint bar also ends at the edge of the [page]: a white one would shine in from behind the dim.
 */
internal fun tourHoles(items: List<Rect>, air: Float, width: Float, height: Float, page: Rect? = null): List<Rect> {
    var p = air
    for (i in items.indices) for (j in i + 1 until items.size) {
        val a = items[i]
        val b = items[j]
        p = minOf(p, maxOf(0f, maxOf(a.left - b.right, b.left - a.right, maxOf(a.top - b.bottom, b.top - a.bottom)) / 2))
    }
    return items.map { r ->
        // the page's own light ends at its edge too, or it would shine on the keys of the hint bar
        if (r == page) return@map r
        val top = if (page != null && r.top >= page.bottom) page.bottom else 0f
        val bottom = if (page != null && r.bottom <= page.top) page.top else height
        Rect(maxOf(r.left - p, 0f), maxOf(r.top - p, top), minOf(r.right + p, width), minOf(r.bottom + p, bottom))
    }
}

/** Hearth's tour: the screen dimmed, a glow around what the card explains and around its hint, and the card beside it. */
@Composable
fun TourOverlay(a: MainActivity) {
    var i by remember { mutableIntStateOf(0) }
    val ember = remember { listOf("app.hearth.ember", "app.hearth.ember.debug", "app.hearth.ember.firelight").none { runCatching { a.packageManager.getPackageInfo(it, 0) }.isSuccess } }
    val look = LocalLook.current
    val steps = remember(ember, look) { tourSteps(ember, look) }
    val step = steps[i]
    a.tourBack = { if (i > 0) { Sounds.back(); i-- } else a.skipTour() }
    // the targets are measured from the window's corner, the overlay may start lower (below the camera)
    var origin by remember { mutableStateOf(Offset.Zero) }
    fun at(key: String?): Rect? = key?.let { a.tourRects[it] }?.translate(-origin)
    val trap = rememberTrap(hold = true) { a.dialog == null && a.touring }
    // the card changes from the controller's hints to buttons only when the finger has left: else the hint is gone before its tap is over
    var byTouch by remember { mutableStateOf(a.touched) }
    LaunchedEffect(a.touched, a.fingerOn) { if (!a.fingerOn) byTouch = a.touched }
    // a narrow screen without a controller has the touch bar in place of the hints
    val touchBar = LocalCompact.current && !LocalController.current
    val target = at(if (touchBar) step.touchTarget else step.target)
    // where the hints show, the key in the hint bar is lit too, so the button and where it shows go together
    val hint = if (!touchBar && a.prefs.showHints) at(step.key?.let { "hint-$it" }) else null
    TourView(
        i, steps.size, step.title,
        // without the hints no button for the bookmarks is on the screen
        if (!byTouch) step.pad else if (step.key == "Y" && target == null && hint == null) MENU_BOOKMARKS else step.touch,
        target = target, sheet = step.target == "page",
        hint = hint, controller = !byTouch && !touchBar, page = at("page"), modifier = Modifier.onGloballyPositioned { origin = it.positionInRoot() }.then(trap),
        onBack = { if (i == 0) a.skipTour() else { Sounds.back(); i-- } },
        onNext = { if (i == steps.lastIndex) a.endTour() else i++ }, onSkip = { a.skipTour() },
    )
}

/** What a tour step draws: [target] is the whole element it names ([sheet]: the page), [hint] its hint; both in this layer's own pixels. */
@Composable
fun TourView(
    step: Int, count: Int, title: String, text: String, target: Rect?, sheet: Boolean, hint: Rect?, controller: Boolean, page: Rect?, modifier: Modifier = Modifier,
    onBack: () -> Unit, onNext: () -> Unit, onSkip: () -> Unit = {},
) {
    val fire = LocalFire.current
    val next = remember { FocusRequester() }
    LaunchedEffect(step) { next.startHere() }
    BoxWithConstraints(modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        val d = LocalDensity.current
        val width = with(d) { maxWidth.toPx() }
        val height = with(d) { maxHeight.toPx() }
        val edge = with(d) { FireSpec.EDGE.toPx() }
        val gap = with(d) { 18.dp.toPx() }
        // the veil goes over the whole screen, the card keeps clear of a camera at the side
        val sides = fireCameraSides()
        val dir = LocalLayoutDirection.current
        val left = edge + with(d) { sides.calculateLeftPadding(dir).toPx() }
        val right = edge + with(d) { sides.calculateRightPadding(dir).toPx() }
        // never under the camera
        val least = edge + with(d) { LocalStrip.current.toPx() }
        // a hint has no edge of its own: its glow gets some room after the word
        val key = hint?.let { Rect(it.left, it.top, it.right + with(d) { 7.dp.toPx() }, it.bottom) }
        val items = listOfNotNull(target, key)
        val corner = with(d) { 20.dp.toPx() }
        FireTourVeil(
            fire, items, tourHoles(items, edge, width, height, page),
            items.map { if (sheet && it === target) minOf(corner, it.height / 2) else it.height / 2 },
        )
        val anchor = target ?: key
        // the card stands beside what it explains and never over it: below it, else above it. In something as big as the page it stands low inside it
        val place = if (anchor == null) Modifier.align(Alignment.Center) else Modifier.align(Alignment.TopStart).layout { m, c ->
            val p = m.measure(c)
            val y = when {
                anchor.bottom + gap + p.height + edge <= height -> anchor.bottom + gap
                anchor.top - gap - p.height >= least -> anchor.top - gap - p.height
                else -> minOf(anchor.bottom, height) - 2 * edge - p.height
            }.coerceIn(least, maxOf(least, height - p.height - edge))
            val x = (anchor.center.x - p.width / 2f).coerceIn(left, maxOf(left, width - p.width - right))
            layout(p.width, p.height) { p.place(x.toInt(), y.toInt()) }
        }
        val last = step == count - 1
        FireTourCard(title, text, step, count, fire, place.width(min(FireTourSpec.CARD_WIDTH, maxWidth - 24.dp)).pointerInput(Unit) { detectTapGestures { } }) {
            // the button on the last card only ends the tour itself: there is nothing left to skip, though Start still ends it there
            if (step > 0) {
                val back = rememberFocusItem(onBack)
                FireButton("Back", fire, back.focused, back.modifier, style = FireButtonStyle.Quiet, animate = LocalAnim.current)
            }
            // Start skips on every card, and the hint says it; the button is only there where that hint isn't
            if (!controller && !last) {
                val skip = rememberFocusItem(onSkip)
                FireButton("Skip tour", fire, skip.focused, skip.modifier, style = FireButtonStyle.Quiet, animate = LocalAnim.current)
            }
            if (controller && !last) {
                if (step > 0) Spacer(Modifier.weight(1f))
                fireHints(listOf("Start" to "Skip tour")).forEach { HintOf(it, target = false) }
            }
            Spacer(Modifier.weight(1f))
            val go = rememberFocusItem(onNext, next)
            FireButton(if (last) "Start browsing" else "Next", fire, go.focused, go.modifier, style = FireButtonStyle.Accent, animate = LocalAnim.current)
        }
    }
}
