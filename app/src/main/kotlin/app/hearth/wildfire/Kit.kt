package app.hearth.wildfire

import app.hearth.wildfire.firelight.FireType
import androidx.compose.runtime.CompositionLocalProvider
import app.hearth.wildfire.firelight.FireFocusKind
import app.hearth.wildfire.firelight.FireHint
import app.hearth.wildfire.firelight.FireHintItem
import app.hearth.wildfire.firelight.FireHintRow
import app.hearth.wildfire.firelight.fireInOrder
import app.hearth.wildfire.firelight.FireSpec
import app.hearth.wildfire.firelight.FireStatus
import app.hearth.wildfire.firelight.fireInk
import app.hearth.wildfire.firelight.wildfire.FireSurface
import app.hearth.wildfire.firelight.wildfire.LocalFire
import app.hearth.wildfire.firelight.wildfire.LocalItemFocused
import app.hearth.wildfire.firelight.wildfire.fireItem
import app.hearth.wildfire.firelight.wildfire.itemShare
import app.hearth.wildfire.firelight.wildfire.onFocus
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Date

// ---- what every screen can read ----

val LocalLook = staticCompositionLocalOf { Look(palette(ThemeMode.DARK, 0), false) }
/** Narrow screen (a phone held upright): the touch layout, as in Hearth. See ScaleSpec. */
val LocalCompact = staticCompositionLocalOf { false }
/** How high the strip with the time and battery is on a narrow screen (a phone, 4:3, square), with the camera's room; 0 elsewhere. What doesn't stand in a column below the strip keeps clear of it by this. */
val LocalStrip = staticCompositionLocalOf { 0.dp }
/** How much of [LocalStrip] is the camera's: nothing may stand there, while a window may lie over the time. */
val LocalCamera = staticCompositionLocalOf { 0.dp }
/** Where the window of a long list lies that may begin over the time, in pixels from the root; null while none is open. */
class OverTime { var window by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
val LocalOverTime = staticCompositionLocalOf { OverTime() }

/** On the time and the battery: both go while such a window covers any part of either, and come back with its end. They keep their place, so nothing beside them moves. [strip]: the whole strip beside the camera, where they stand in the middle of its height. */
@Composable
fun Modifier.underWindow(strip: Boolean = false): Modifier {
    val over = LocalOverTime.current
    var at by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val density = LocalDensity.current
    return this.onGloballyPositioned {
        val p = it.positionInRoot()
        val all = androidx.compose.ui.geometry.Rect(p.x, p.y, p.x + it.size.width, p.y + it.size.height)
        // the words alone: 20 high in the strip; the kit's FireStatus keeps 8 before the time
        at = with(density) { if (strip) all.copy(top = all.center.y - 10.dp.toPx(), bottom = all.center.y + 10.dp.toPx()) else all.copy(left = all.left + 8.dp.toPx()) }
    }.drawWithContent { if (at?.let { over.window?.overlaps(it) } != true) drawContent() }
}

/** On the card of such a window, before its margin of [FireSpec.EDGE]: tells where it lies. */
@Composable
internal fun Modifier.liesOverTime(): Modifier {
    val over = LocalOverTime.current
    val edge = with(LocalDensity.current) { FireSpec.EDGE.toPx() }
    androidx.compose.runtime.DisposableEffect(over) { onDispose { over.window = null } }
    return onGloballyPositioned { val p = it.positionInRoot(); over.window = androidx.compose.ui.geometry.Rect(p.x, p.y, p.x + it.size.width, p.y + it.size.height).deflate(edge) }
}

/** A web page is on the screen: the menus are more solid over it, and get their picture of it from the engine (the kit's `overContent`). */
val LocalOverPage = androidx.compose.runtime.compositionLocalOf { false }
/** A controller is in use ([MainActivity.controller]): a narrow screen shows the button hints. */
val LocalController = staticCompositionLocalOf { true }
/** The last input was a finger ([MainActivity.touched]): for words that name what to press. */
val LocalTouched = staticCompositionLocalOf { false }
/** Presses a button by its name ("A", "B", "X", "Start" …), as if it came from the controller. Hint keys use it. */
val LocalPress = staticCompositionLocalOf<(String) -> Unit> { {} }
/** Animations are on: the focused item grows a little, as in Hearth. */
val LocalAnim = staticCompositionLocalOf { true }
/** Vibrate a little when the focus moves. */
val LocalHaptics = staticCompositionLocalOf { false }

/** The action of the item that has the focus when A is held, as in Hearth. */
object LongPress {
    @Volatile var current: (() -> Unit)? = null
}

// ---- icons: Hearth's line icons, drawn from SVG paths in a 24 by 24 grid ----

object Icons {
    val settings = listOf("M4 7h9M17 7h3M4 17h3M11 17h9", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")
    val search = listOf("M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0", "M20 20l-4-4")
    val plus = listOf("M12 5v14M5 12h14")
    val star = listOf("M12 3.2l2.6 5.5 6 .8-4.4 4.2 1.1 6-5.3-2.9-5.3 2.9 1.1-6L3.4 9.5l6-.8z")
    val close = listOf("M6 6l12 12M18 6L6 18")
    val back = listOf("M15 5l-7 7 7 7")
    val arrowLeft = listOf("M19 12H5", "M11 6l-6 6 6 6")
    val arrowRight = listOf("M5 12h14", "M13 6l6 6-6 6")
    val bookmark = listOf("M7 3h10a1 1 0 0 1 1 1v17l-6-4-6 4V4a1 1 0 0 1 1-1z")
    val folder = listOf("M3 6a1 1 0 0 1 1-1h5l2 2h9a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z")
    val translate = listOf("M4 5h8", "M8 3v2", "M5.5 5c.8 3 3 5.5 6 7", "M10.5 5c-.8 3-3 5.5-6 7", "M12 20l4-9 4 9", "M13.5 17h5")
    val zoom = listOf("M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0", "M20 20l-4-4", "M8 11h6M11 8v6")
    val chevron = listOf("M9 5l7 7-7 7")
    val up = listOf("M5 15l7-7 7 7")
    val down = listOf("M5 9l7 7 7-7")
    val cards = listOf("M9 5h6a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M3.5 8v8M20.5 8v8")
    val lock = listOf("M7 11h10v9H7z", "M9 11V8a3 3 0 0 1 6 0v3")
    val shield = listOf("M12 3l7 3v5c0 5-3 8-7 9.5C8 19 5 16 5 11V6z")
    val page = listOf("M6 3h9l3 3v15H6z", "M9 10h6M9 14h6M9 18h4")
    val bell = listOf("M6 9a6 6 0 0 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9M10 20a2 2 0 0 0 4 0")
    val sun = listOf("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4-1.4")
    val volume = listOf("M4 9.5h3.5L12 6v12l-4.5-3.5H4z", "M15.5 9a4 4 0 0 1 0 6", "M18 6.5a8 8 0 0 1 0 11")
    val wifi = listOf("M2 9a15 15 0 0 1 20 0", "M5 12.5a10 10 0 0 1 14 0", "M8.5 16a5 5 0 0 1 7 0", "M12 19.5h.01")
    /** From Lucide (ISC License), credited in NOTICE.md. */
    val bluetooth = listOf("M7 7l10 10-5 5V2l5 5L7 17")
    val moon = listOf("M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z")
    val rotate = listOf("M4 12a8 8 0 0 1 14-5.3", "M18 3v4h-4", "M20 12a8 8 0 0 1-14 5.3", "M6 21v-4h4")
    val theme = listOf("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0 -18", "M12 3v18")
    val eye = listOf("M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    val phone = listOf("M8 3h8a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z", "M11 18h2")
    val reload = listOf("M20 11a8 8 0 1 0-2.3 5.7", "M20 4v7h-7")
    val desktop = listOf("M3 4h18v12H3z", "M8 20h8M12 16v4")
    val mask = listOf("M2.5 12a3.8 3.8 0 1 0 7.6 0a3.8 3.8 0 1 0 -7.6 0", "M13.9 12a3.8 3.8 0 1 0 7.6 0a3.8 3.8 0 1 0 -7.6 0", "M10.1 11.2c1.2-.8 2.6-.8 3.8 0", "M2.5 11l1.5-4.5M21.5 11L20 6.5")
    val text = listOf("M4 19l5-14 5 14", "M6 14h6", "M16 19l2.5-7 2.5 7")
    val history = listOf("M3 12a9 9 0 1 0 3-6.7", "M3 4v4h4", "M12 7v5l3 2")
    val find = search
    val reader = listOf("M4 5h7a2 2 0 0 1 2 2v13a2 2 0 0 0-2-2H4z", "M20 5h-7a2 2 0 0 0-2 2v13a2 2 0 0 1 2-2h7z")
    val home = listOf("M4 11l8-7 8 7", "M6 10v10h12V10")
    val pad = listOf("M6 9h12a4 4 0 0 1 4 4v1a3 3 0 0 1-5.4 1.8L15 14H9l-1.6 1.8A3 3 0 0 1 2 14v-1a4 4 0 0 1 4-4z", "M7 11v3M5.5 12.5h3", "M16 12h.01M18 13.5h.01")
    val app = listOf("M4 4h16v16H4z", "M9 15l6-6M10 9h5v5")
    val play = listOf("M8 5l11 7-11 7z")
    val hearth = listOf("M5 21V11a7 7 0 0 1 14 0v10", "M12 8c.8 2.4 3 3.4 3 6.2a3 3 0 0 1-6 0c0-1.6.8-2.5 1.3-3.4.4.6.7.9.7 1.6.6-1.3.8-2.6 1-4.4z")
    val flame = listOf("M12 3c1.5 4 6 6 6 11a6 6 0 0 1-12 0c0-3 2-5 3-7 1 2 1.5 3 3 4 0-3-1-5 0-8z")
    val globe = listOf("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0 -18", "M3 12h18", "M12 3c2.5 2.5 3.5 5.5 3.5 9s-1 6.5-3.5 9c-2.5-2.5-3.5-5.5-3.5-9s1-6.5 3.5-9z")
    val minus = listOf("M5 12h14")
    /** The cursor of the left stick, drawn filled. */
    val cursor = listOf("M5 3l14 9-6 1.5 3.5 6.5-3 1.5-3.5-6.5L5 19z")
}

/** [label] is what TalkBack says, for an icon that stands alone. */
@Composable
fun SvgIcon(paths: List<String>, modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = LocalPal.current.text, stroke: Float = 1.8f, filled: Boolean = false, label: String? = null) {
    val parsed = remember(paths) { paths.map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier.size(size).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) {
            parsed.forEach {
                if (filled) drawPath(it, color)
                drawPath(it, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

// ---- text ----

@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.TextUnit = FireType.BODY,
    color: Color = LocalPal.current.text,
    weight: FontWeight = FontWeight.Medium,
    maxLines: Int = Int.MAX_VALUE,
) = BasicText(
    text, modifier,
    style = app.hearth.wildfire.firelight.fireText(size, color, weight),
    maxLines = maxLines, overflow = TextOverflow.Ellipsis,
)

// ---- focus ----

/** What [rememberFocusItem] gives: the focus and click modifiers of an item, and whether it has the focus now. */
class FocusItem(val modifier: Modifier, val focused: Boolean)

/** How far from the edge of its list a focused item is scrolled: more than the list fades there. */
val LocalFocusAir = staticCompositionLocalOf { FireSpec.LIST_AIR }

/**
 * The focus and click handling of FocusBox, without any drawing: focus requesters, bringing the item into view with air,
 * the last focus, the long press, the move sound and the click. A Firelight layout that takes `modifierOf` / `itemModifier`
 * gets [FocusItem.modifier] and draws the focus itself from [FocusItem.focused]. The modifiers are the same, in the same
 * order, as FocusBox has always put them, so where focus goes does not change.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberFocusItem(
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    /** What a finger gets for an answer while it is not [enabled]; A does nothing then. */
    onLocked: (() -> Unit)? = null,
): FocusItem {
    val haptics = LocalHaptics.current
    val view = LocalView.current
    var focused by remember { mutableStateOf(false) }
    val self = remember { FocusRequester() }
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val room = LocalFocusAir.current
    val air = with(androidx.compose.ui.platform.LocalDensity.current) { room.toPx() }
    if (focused) LongPress.current = onLongClick
    val m = Modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .focusRequester(self)
        .onSizeChanged { size = it }
        .bringIntoViewRequester(bring)
        .onFocusChanged {
            val was = focused
            focused = it.isFocused
            if (it.isFocused && !was) {
                LastFocus.current = self
                scope.launch {
                    runCatching {
                        bring.bringIntoView(androidx.compose.ui.geometry.Rect(-air, -air, size.width + air, size.height + air))
                    }
                }
                onFocus?.invoke()
                Sounds.move()
                if (haptics) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); Rumble.tick() }
            }
            if (!it.isFocused && was && LongPress.current === onLongClick) LongPress.current = null
        }
        .combinedClickable(
            remember { MutableInteractionSource() }, indication = null,
            onLongClick = if (onLongClick != null) ({ Sounds.press(onLongClick) }) else null,
            onClick = { if (enabled) Sounds.press(onClick) else if (MainActivity.instance?.byFinger == true) onLocked?.invoke() },
        )
    return FocusItem(m, focused)
}

/**
 * The one building block for everything that can be focused with a controller. It keeps Wildfire's focus handling
 * ([rememberFocusItem]) and draws it the Firelight way through the bridge: [FireFocusKind.Dense] for rows, buttons and
 * fields, [FireFocusKind.Grow] for tiles and cards; the cream fill when focused, glass otherwise (nothing for a
 * transparent background, the accent for the main action). Everything inside reads the dark text colours on the
 * cream of focus from [LocalPal].
 *
 * [plain]: draw nothing; a Firelight part inside draws the item and learns from [LocalItemFocused] whether it has focus.
 */
@Composable
fun FocusBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    background: Color? = null,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") elevate: Boolean = true,
    enabled: Boolean = true,
    kind: FireFocusKind = FireFocusKind.Dense,
    plain: Boolean = false,
    /** What a [background] item sits on: glass over Wildfire's own screens, solid on a solid panel. */
    surface: FireSurface = FireSurface.Glass,
    /** What it sits on without focus, in place of [background] and [surface] (a quiet pill). */
    restLook: Modifier? = null,
    onLocked: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalPal.current
    val fire = LocalFire.current
    val anim = LocalAnim.current
    val item = rememberFocusItem(onClick, focusRequester, onFocus, onLongClick, enabled, onLocked)
    val focused = item.focused
    if (plain) {
        Box(modifier.then(item.modifier), contentAlignment = contentAlignment) {
            CompositionLocalProvider(LocalItemFocused provides focused) { content() }
        }
        return
    }
    // the main action is in the accent without the focus; with it, it turns cream like everything else
    val rest = when {
        restLook != null -> restLook
        background == p.accent -> Modifier.background(fire.accent, shape)
        background == null || background == Color.Transparent ->
            if (selected) Modifier.background(fire.accent.copy(alpha = 0.16f), shape) else Modifier
        else -> null
    }
    val share = itemShare(focused, anim)
    Box(
        modifier
            .fireItem(focused, shape, kind, surface, anim, rest)
            .then(item.modifier),
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(
            LocalPal provides p.onFocus(fire, share),
            LocalItemFocused provides focused,
        ) { content() }
    }
}


enum class Kind { Normal, Primary }

/**
 * Hearth's button: a pill with a word, a circle with only an icon, or, with [stacked], an icon above a small word, as in the
 * bottom bar of a phone.
 */
@Composable
fun HButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    icon: List<String>? = null,
    kind: Kind = Kind.Normal,
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
    stacked: Boolean = false,
    onFocus: (() -> Unit)? = null,
    /** What TalkBack says for a button with only an icon. */
    says: String? = null,
) {
    val p = LocalPal.current
    // Firelight: the main action in the accent; everything else, deleting too, in the normal colours (red is only for power off)
    val bg = when (kind) { Kind.Primary -> p.accent; Kind.Normal -> p.btn }
    @Composable fun fg(): Color = LocalPal.current.let {
        if (kind == Kind.Primary) fireInk(LocalItemFocused.current, it.text, it.onAccent, LocalAnim.current) else it.text
    }
    val faded = if (enabled) 1f else 0.4f
    val shape = RoundedCornerShape(50)
    when {
        stacked -> FocusBox(onClick, modifier.height(56.dp), shape, bg, focusRequester, onFocus, Alignment.Center, enabled = enabled) {
            Column(Modifier.graphicsLayer { alpha = faded }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (icon != null) SvgIcon(icon, size = 20.dp, color = fg())
                if (label != null) T(label, Modifier.padding(top = 3.dp), FireType.CAPS, LocalPal.current.sub, maxLines = 1)
            }
        }
        label == null && icon != null -> FocusBox(onClick, modifier.size(44.dp), CircleShape, bg, focusRequester, onFocus, Alignment.Center, enabled = enabled) {
            SvgIcon(icon, Modifier.graphicsLayer { alpha = faded }, 18.dp, fg(), label = says)
        }
        else -> FocusBox(onClick, modifier.heightIn(min = 44.dp), shape, bg, focusRequester, onFocus, Alignment.Center, enabled = enabled) {
            Row(Modifier.padding(horizontal = 22.dp, vertical = 9.dp).graphicsLayer { alpha = faded }, verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) { SvgIcon(icon, size = 18.dp, color = fg()); Spacer(Modifier.width(8.dp)) }
                T(label ?: "", size = FireType.BODY, color = fg(), weight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

// ---- hints ----

/** Taps without taking the focus, so a hint can be touched without moving the focus away from what it acts on. */
fun Modifier.tap(onClick: () -> Unit) = this
    .focusProperties { canFocus = false }
    .clickable(MutableInteractionSource(), indication = null, onClick = onClick)

/** What a hint presses: its button by role ("A" for confirm, whatever letter is printed on it). It travels with the hint itself. */
internal data class HintButton(val role: String, val press: (String) -> Unit) : () -> Unit {
    override fun invoke() = press(role)
}

/** [hints] ("A" to "Open", by the button's role) for Firelight's hint row: the letter this device shows, the priority and the place in the bar ([fireInOrder]) by the role, not the printed letter. */
@Composable
fun fireHints(hints: List<Pair<String, String>>): List<FireHint> {
    val look = LocalLook.current
    val press = LocalPress.current
    val made = hints.map { (k, v) ->
        val keys = k.split("/")
        val shown = keys.joinToString("/") { part -> when (part) { "A" -> look.confirmLetter; "B" -> look.backLetter; "X" -> look.xLetter; "Y" -> look.yLetter; else -> part } }
        // two keys that go two ways: each has its own tap, and the word goes with the second
        val two = k == "L1/R1"
        FireHint(shown, v, app.hearth.wildfire.firelight.firePriority(k), onFirst = if (two) HintButton("L1", press) else null, onClick = HintButton(if (two) "R1" else keys[0], press))
    }
    return fireInOrder(made) { (it.onClick as HintButton).role }
}

/**
 * One hint made by [fireHints], drawn Wildfire's way: the kit's key and word with a tour target, both a touch target. It
 * takes its button from the hint, never from the hint's place in a list: when a hint changes (Type becomes Open), the row
 * may still draw the old one for a moment. Without [target] the tour does not light it: the tour's own hint stands on its card.
 */
@Composable
fun HintOf(hint: FireHint, target: Boolean = true) {
    val button = hint.onClick as? HintButton
    FireHintItem(hint, LocalFire.current, if (button != null) Modifier.then(if (target) Modifier.tourTarget("hint-${button.role}") else Modifier).tap(button) else Modifier)
}

/** The hints of a bar, Firelight's: measured and dropped by priority, each one a touch target, key and word, and a tour target. */
@Composable
fun FireHintsOf(hints: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    FireHintRow(fireHints(hints), modifier, reach = FireSpec.BAR) { HintOf(it) }
}

/**
 * Hearth's hint bar: 56 units high, right-aligned, grey keys and grey words. "A" stands for the confirm button, "B" for back,
 * whichever they are. Every hint is a touch target, as high as the bar. A narrow screen without a controller shows no hints, as in Hearth.
 */
@Composable
fun HintBar(hints: List<Pair<String, String>>, modifier: Modifier = Modifier, side: Dp = -1.dp, always: Boolean = false) {
    val compact = LocalCompact.current
    if (!always && compact && !LocalController.current) return
    val pad = if (side >= 0.dp) side else if (compact) 16.dp else 28.dp
    Row(
        modifier.fillMaxWidth().height(56.dp).padding(horizontal = pad),
        horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
    ) {
        FireHintsOf(hints)
    }
}

// ---- clock and battery ----

/** Only for the test pictures of the real app: a time that stays. */
internal var fixedClock: Pair<String, Int?>? = null

/** Hearth's StatusBar: the time, a battery outline that fills with the charge, and the percent. */
@Composable
fun StatusBar(modifier: Modifier = Modifier, size: Int = 15) {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var time by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            time = android.text.format.DateFormat.getTimeFormat(ctx).format(Date())
            level = batteryLevel(ctx)
            delay(30_000)
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = p to size
    FireStatus(time, level.takeIf { it >= 0 }, LocalFire.current, modifier.underWindow())
}

/** The time, formatted the phone's way, and the battery in percent (null without one), refreshed every 30 seconds. */
@Composable
fun rememberClock(): Pair<String, Int?> {
    fixedClock?.let { return it }
    val ctx = LocalContext.current
    var time by remember { mutableStateOf("") }
    var level by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            time = android.text.format.DateFormat.getTimeFormat(ctx).format(Date())
            level = batteryLevel(ctx)
            delay(30_000)
        }
    }
    return time to level.takeIf { it >= 0 }
}

fun batteryLevel(ctx: Context): Int {
    val i: Intent = runCatching { ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull() ?: return -1
    val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    return if (l < 0 || s <= 0) -1 else l * 100 / s
}

// ---- rows ----

/** Swallows touches, so a touch on a panel does not reach what is behind it. */
fun Modifier.solid() = this.pointerInput(Unit) { detectTapGestures { } }

/** Takes the focus, but draws nothing. For a scrolling text that the controller has to be able to reach. */
fun Modifier.stop() = this.focusable()

/** Asks for the focus once the screen is drawn; quietly does nothing if the target is gone. */
fun FocusRequester.tryFocus() { runCatching { requestFocus() } }

/** The focus of a screen that just opened: a part that is only laid out with the screen can't take it at once, so it is asked again in the next frames. */
suspend fun FocusRequester.startHere() = repeat(3) { tryFocus(); androidx.compose.runtime.withFrameNanos { } }


/** A short rumble on the controller, where it has a motor: with Vibration on, the controller ticks like the phone. */
object Rumble {
    private var last = 0L

    fun tick(ms: Long = 14, strength: Int = 90) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - last < 40) return
        last = now
        runCatching {
            for (id in android.view.InputDevice.getDeviceIds()) {
                val d = android.view.InputDevice.getDevice(id) ?: continue
                if (d.isVirtual || d.sources and android.view.InputDevice.SOURCE_GAMEPAD != android.view.InputDevice.SOURCE_GAMEPAD) continue
                val v: android.os.Vibrator = d.vibratorManager.defaultVibrator
                if (!v.hasVibrator()) continue
                v.vibrate(android.os.VibrationEffect.createOneShot(ms, strength.coerceIn(1, 255)))
            }
        }
    }
}


// ---- focus, as in Hearth ----

/** The item that had the focus last, so it can get it back when a dialog over it closes. */
object LastFocus {
    var current: FocusRequester? = null
}

/**
 * Hearth's way for a panel or dialog to take the controller: it lets go of what had the focus, asks again and again until it
 * really has it, and keeps the D-pad inside (it cannot leave the panel). With [hold] it also takes the focus back whenever it
 * loses it, as the quick menu does when its focused row disappears. [active] says when it may ask (not while a dialog is over it).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun rememberTrap(key: Any? = Unit, hold: Boolean = false, active: () -> Boolean = { true }): Modifier {
    val fr = remember { FocusRequester() }
    var has by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        kotlinx.coroutines.delay(60)
        var tries = 0
        while (tries < 30) {
            // unlike Hearth, no clearFocus first: in Wildfire that hands Android's focus to the page view (GeckoView), which then
            // swallows the D-pad. Asking for the focus moves it anyway.
            if (!has && active()) fr.tryFocus()
            tries++
            kotlinx.coroutines.delay(if (tries < 8) 80 else 200)
        }
    }
    if (hold) LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60)
            if (!has && active()) fr.tryFocus()
        }
    }
    return Modifier
        // keeps the D-pad inside while this panel is the one in use; when a dialog opens over it ([active] false), the focus
        // may leave for the dialog
        .focusProperties { exit = { if (active()) FocusRequester.Cancel else FocusRequester.Default } }
        .focusRequester(fr)
        .onFocusChanged { has = it.hasFocus }
        .focusGroup()
}

/**
 * A scrolling row or list clips at its own edges, so the focus ring, glow and growth of the first and last
 * items got cut off. This widens the container by [air] past both ends of its scroll axis (into the panel's
 * padding) and pads its content by the same air, so items stay where they were but have room to glow.
 * Use it before the scroll modifier: `Modifier.edgeAir(horizontal = true).horizontalScroll(...)`.
 */
fun Modifier.edgeAir(horizontal: Boolean, air: androidx.compose.ui.unit.Dp = 12.dp): Modifier = this
    .layout { m, c ->
        val e = air.roundToPx()
        val cc = if (horizontal) c.copy(
            minWidth = c.minWidth + 2 * e,
            maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * e else c.maxWidth,
        ) else c.copy(
            minHeight = c.minHeight + 2 * e,
            maxHeight = if (c.hasBoundedHeight) c.maxHeight + 2 * e else c.maxHeight,
        )
        val pl = m.measure(cc)
        val w = if (horizontal) (pl.width - 2 * e).coerceAtLeast(0) else pl.width
        val h = if (horizontal) pl.height else (pl.height - 2 * e).coerceAtLeast(0)
        layout(w, h) { pl.place(if (horizontal) -e else 0, if (horizontal) 0 else -e) }
    }

/** The padding that goes after the scroll modifier, inside, to match [edgeAir]. */
fun Modifier.edgeAirInside(horizontal: Boolean, air: androidx.compose.ui.unit.Dp = 12.dp): Modifier =
    if (horizontal) padding(horizontal = air) else padding(vertical = air)
