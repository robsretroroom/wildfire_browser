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

private class Step(val target: String?, val title: String, val pad: String, val touch: String)

private val steps = listOf(
    Step(null, "Welcome to Wildfire",
        "A browser for handhelds and phones, in Hearth's design. Firefox's engine and uBlock Origin are built in.",
        "A browser for handhelds and phones, in Hearth's design. Firefox's engine and uBlock Origin are built in."),
    Step("address", "The address bar",
        "X opens it from anywhere. For typing with the controller, try Ember, the keyboard in the same design.",
        "Tap it to search or to type an address."),
    Step("page", "Moving around",
        "The D-pad jumps from link to link, the left stick moves a cursor and the right stick scrolls. Hold L1 or R1 to steer the cursor with the D-pad.",
        "Scroll and tap as usual. Scrolling down hides the bars, scrolling up brings them back."),
    Step("tabs", "Tabs",
        "Start slides your tabs down from the top. L1 and R1 switch between normal and private tabs.",
        "This button slides your tabs down from the top. Swipe a tab sideways to close it."),
    Step("menu", "The quick menu",
        "Select opens it: this page, quick settings, notifications and Wildfire's settings.",
        "This button opens it: this page, quick settings, notifications and Wildfire's settings."),
)

/** Hearth's tour: the screen darkened, a ring around what the card explains, "N OF M" and dots. */
@Composable
fun TourOverlay(a: MainActivity) {
    val p = LocalPal.current
    var i by remember { mutableIntStateOf(0) }
    val step = steps[i]
    val next = remember { FocusRequester() }
    LaunchedEffect(i) { next.tryFocus() }
    a.tourBack = { if (i > 0) i-- else a.endTour() }
    // the targets are measured from the window's corner, the overlay may start lower (below the camera)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val ring: Rect? = step.target?.let { a.tourRects[it] }?.translate(-origin)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.clickable(remember { MutableInteractionSource() }, indication = null) {}) {
        val pad = with(density) { 6.dp.toPx() }
        val edge = with(density) { 4.dp.toPx() }
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        // the ring always fits on the screen, so all of it shows, also around something as wide as the page
        val box: Rect? = ring?.let {
            Rect(
                (it.left - pad).coerceAtLeast(edge), (it.top - pad).coerceAtLeast(edge),
                (it.right + pad).coerceAtMost(screenW - edge), (it.bottom + pad).coerceAtMost(screenH - edge),
            )
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.74f))
            if (box != null) {
                val corner = CornerRadius(minOf(box.height / 2f, 22.dp.toPx()))
                drawRoundRect(Color.Transparent, Offset(box.left, box.top), Size(box.width, box.height), corner, blendMode = BlendMode.Clear)
                drawRoundRect(p.accent, Offset(box.left, box.top), Size(box.width, box.height), corner, style = Stroke(2.dp.toPx()))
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
            if (i == 0) {
                // Wildfire's logo, as on the home screen
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), null,
                    Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2C211A)),
                )
            }
            DTitle(step.title)
            SubLabel(if (a.controller) step.pad else step.touch, size = 15)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                HButton({ if (i == 0) a.endTour() else i-- }, label = if (i == 0) "Skip" else "Back")
                Spacer(Modifier.weight(1f))
                HButton({ if (i == steps.lastIndex) a.endTour() else i++ }, label = when (i) { 0 -> "Start the tour"; steps.lastIndex -> "Start browsing"; else -> "Next" }, kind = Kind.Primary, focusRequester = next)
            }
        }
    }
}
