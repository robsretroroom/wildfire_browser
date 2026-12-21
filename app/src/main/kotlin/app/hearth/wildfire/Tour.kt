package app.hearth.wildfire

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.min

/** Marks a part of the screen that the tour can point at. */
fun Modifier.tourTarget(key: String) = this.onGloballyPositioned { MainActivity.instance?.tourRects?.set(key, it.boundsInRoot()) }

/** One card: what it rings ([target]), the controller key it explains ([key], outlined in the hint bar too), and its words. */
private class TourStep(val target: String?, val key: String?, val title: String, val pad: String, val touch: String, val touchTarget: String? = target)

/** The setup already covered the settings: the tour only shows the buttons, five cards. */
private fun tourSteps(ember: Boolean) = listOf(
    TourStep("address", "X", "The address bar",
        "X opens it from anywhere. Hold X to find something on the page." + if (ember) " For typing with the controller, try Ember, the keyboard in the same design." else "",
        "Tap it to search or to type an address."),
    TourStep("page", null, "Moving around",
        "The D-pad jumps from link to link, the left stick moves a cursor and the right stick scrolls. Hold L1 or R1 to steer the cursor with the D-pad. L2 and R2 zoom.",
        "Scroll and tap as usual. Scrolling down hides the bars, scrolling up brings them back."),
    TourStep("tabs", "Start", "Tabs",
        "Start slides your tabs down from the top, with a new tab there. R1 shows the private tabs, L1 the normal ones. Down from a tab reaches its X.",
        "This button slides your tabs down from the top. Swipe a tab sideways, or touch its X, to close it."),
    TourStep("menu", "Select", "The quick menu",
        "Select opens it: this page, quick settings, notifications and Wildfire's settings.",
        "This button opens it: this page, quick settings, notifications and Wildfire's settings."),
    TourStep(null, "Y", "Bookmarks",
        "Y opens your bookmarks and their folders. Save the page you are on from the quick menu.",
        "This button opens your bookmarks and their folders. Save the page you are on from the quick menu.", touchTarget = "bookmarks"),
)

/** Hearth's tour: the screen darkened, a ring around what the card explains, "N OF M" and dots. */
@Composable
fun TourOverlay(a: MainActivity) {
    val p = LocalPal.current
    var i by remember { mutableIntStateOf(0) }
    val ember = remember { listOf("app.hearth.ember", "app.hearth.ember.debug", "app.hearth.ember.firelight").none { runCatching { a.packageManager.getPackageInfo(it, 0) }.isSuccess } }
    val steps = remember(ember) { tourSteps(ember) }
    val step = steps[i]
    val touchPhone = !a.controller
    val hintsShown = a.controller && a.prefs.showHints
    val next = remember { FocusRequester() }
    LaunchedEffect(i) { next.tryFocus() }
    a.tourBack = { if (i > 0) i-- else a.endTour() }
    // the targets are measured from the window's corner, the overlay may start lower (below the camera)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val ring: Rect? = (if (touchPhone) step.touchTarget else step.target)?.let { a.tourRects[it] }?.translate(-origin)
    // on a handheld the key in the hint bar gets a ring too, so the button and where it shows go together
    val keyRing: Rect? = if (hintsShown) step.key?.let { a.tourRects["hint-$it"] }?.translate(-origin) else null
    val density = LocalDensity.current
    val trap = rememberTrap(hold = true) { a.dialog == null && a.touring }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.then(trap).solid()) {
        val pad = with(density) { 6.dp.toPx() }
        val edge = with(density) { 4.dp.toPx() }
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        // the ring always fits on the screen, so all of it shows, also around something as wide as the page
        fun fit(r: Rect) = Rect(
            (r.left - pad).coerceAtLeast(edge), (r.top - pad).coerceAtLeast(edge),
            (r.right + pad).coerceAtMost(screenW - edge), (r.bottom + pad).coerceAtMost(screenH - edge),
        )
        val keyBox: Rect? = keyRing?.let { fit(it) }
        // the card keeps clear of the main ring; with only a key to show (Bookmarks on a handheld), of that key
        val box: Rect? = ring?.let { fit(it) } ?: keyBox
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.74f))
            listOfNotNull(box, keyBox).distinct().forEach { r ->
                val corner = CornerRadius(minOf(r.height / 2f, 22.dp.toPx()))
                drawRoundRect(Color.Transparent, Offset(r.left, r.top), Size(r.width, r.height), corner, blendMode = BlendMode.Clear)
                drawRoundRect(p.accent, Offset(r.left, r.top), Size(r.width, r.height), corner, style = Stroke(2.dp.toPx()))
            }
        }
        val w = min(360.dp, maxWidth - 24.dp)
        val cardH = 250.dp
        val top = box?.let { with(density) { it.top.toDp() } }
        val bottom = box?.let { with(density) { it.bottom.toDp() } }
        // the card never covers what it explains: below it, else above it, else (a target as big as the page) low inside it
        val y = when {
            box == null -> (maxHeight - cardH) / 2
            bottom!! + 16.dp + cardH <= maxHeight -> bottom + 16.dp
            top!! - 16.dp - cardH >= 0.dp -> top - 16.dp - cardH
            else -> (bottom - cardH - 24.dp).coerceAtLeast(12.dp)
        }
        Column(
            Modifier.offset(x = (maxWidth - w) / 2, y = y.coerceIn(12.dp, (maxHeight - cardH).coerceAtLeast(12.dp))).width(w)
                .lift(24.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(p.surface).solid().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("${i + 1} OF ${steps.size}", Modifier.weight(1f), 12, p.accent, FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    steps.indices.forEach { d ->
                        Box(Modifier.height(6.dp).width(if (d == i) 20.dp else 6.dp).clip(RoundedCornerShape(50)).background(if (d == i) p.accent else p.line))
                    }
                }
            }
            DTitle(step.title)
            SubLabel(if (a.controller) step.pad else step.touch, size = 15)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                HButton({ if (i == 0) a.endTour() else i-- }, label = if (i == 0) "Skip" else "Back")
                Spacer(Modifier.weight(1f))
                HButton({ if (i == steps.lastIndex) a.endTour() else i++ }, label = if (i == steps.lastIndex) "Start browsing" else "Next", kind = Kind.Primary, focusRequester = next)
            }
        }
    }
}
