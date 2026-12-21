package app.hearth.wildfire

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalLook = staticCompositionLocalOf { Look(palette(ThemeMode.DARK, 0), false) }

@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    color: Color = LocalPal.current.text,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
) = BasicText(
    text, modifier,
    style = TextStyle(color = color, fontSize = size, fontWeight = weight, lineHeight = lineHeight),
    maxLines = maxLines, overflow = TextOverflow.Ellipsis,
)

/**
 * The one building block for everything that can be focused with a controller, as in Hearth: focused, it lifts a little,
 * gets a lighter fill and an accent ring.
 */
@Composable
fun FocusBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    background: Color = Color.Transparent,
    focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.CenterStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalPal.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, tween(120), label = "focusScale")
    val keepFill = background == p.accent
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 6.dp else 0.dp, shape, clip = false, ambientColor = p.accent, spotColor = p.accent)
            .clip(shape)
            .background(if (focused && !keepFill) p.surface2 else background, shape)
            .then(if (focused) Modifier.border(2.dp, if (keepFill) p.text else p.accent, shape) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus?.invoke()
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/** A pill button: accent for the main action, grey for the others. */
@Composable
fun Pill(label: String, modifier: Modifier = Modifier, primary: Boolean = false, focusRequester: FocusRequester? = null, onClick: () -> Unit) {
    val p = LocalPal.current
    FocusBox(onClick, modifier.heightIn(min = 40.dp), RoundedCornerShape(50), if (primary) p.accent else p.btn, focusRequester, contentAlignment = Alignment.Center) {
        T(label, Modifier.padding(horizontal = 18.dp, vertical = 9.dp), 15.sp, if (primary) p.onAccent else p.text, FontWeight.Medium, 1)
    }
}

/** Narrow screen (a phone held upright): the touch layout, as in Hearth. See ScaleSpec. */
val LocalCompact = staticCompositionLocalOf { false }
/** The last input came from a controller, not from touch. */
val LocalController = staticCompositionLocalOf { true }
/** Presses a button by its name ("A", "B", "X", "START" …), as if it came from the controller. Hint keys use it. */
val LocalPress = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Taps without taking the focus, so a hint can be touched without moving the focus away from what it acts on. */
private fun Modifier.tap(onClick: () -> Unit) = this
    .focusProperties { canFocus = false }
    .clickable(MutableInteractionSource(), indication = null, onClick = onClick)

/**
 * A round key badge with the button's name, as in Hearth's hint bar. It is also a touch target of at least 40 units:
 * touching it presses that button. [shown] is the letter on it, [key] the button it presses.
 */
@Composable
fun HintKey(key: String, accent: Boolean = false, shown: String = key, touch: Boolean = true) {
    val p = LocalPal.current
    val press = LocalPress.current
    Box(
        Modifier.heightIn(min = 40.dp).widthIn(min = 40.dp).then(if (touch) Modifier.tap { press(key) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = 26.dp).widthIn(min = 26.dp).clip(RoundedCornerShape(50)).background(if (accent) p.accent else p.btn).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            T(shown, size = if (shown.length > 2) 9.sp else 12.sp, color = if (accent) p.onAccent else p.text, weight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/**
 * The row of button hints at the bottom right. "A" stands for the confirm button, "B" for back, whichever they are.
 * Every hint is a touch target: its badges press their own button, its word presses the first one.
 */
@Composable
fun HintBar(hints: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val press = LocalPress.current
    // right-aligned while the hints fit, scrolling sideways on a narrow screen when they do not
    Box(modifier.fillMaxWidth().heightIn(min = 44.dp), contentAlignment = Alignment.CenterEnd) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        hints.forEach { (k, v) ->
            val keys = k.split("/")
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                keys.forEach { part ->
                    val shown = when (part) { "A" -> look.confirmLetter; "B" -> look.backLetter; else -> part }
                    HintKey(part, accent = part == "A", shown = shown)
                }
                Box(Modifier.heightIn(min = 40.dp).tap { press(keys[0]) }.padding(end = 6.dp), contentAlignment = Alignment.Center) {
                    T(v, size = 13.sp, color = LocalPal.current.sub, maxLines = 1)
                }
            }
        }
    }
    }
}

@Composable
fun Toggle(on: Boolean) {
    val p = LocalPal.current
    Box(
        Modifier.size(width = 44.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(if (on) p.accent else p.surface2).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).background(if (on) p.onAccent else p.sub))
    }
}

/** A settings row: a title, an optional line under it, and a value, a switch or nothing on the right. */
@Composable
fun SettingRow(
    title: String,
    sub: String? = null,
    value: String? = null,
    toggle: Boolean? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val p = LocalPal.current
    FocusBox(if (enabled) onClick else ({}), Modifier.fillMaxWidth().heightIn(min = 52.dp), focusRequester = focusRequester) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(title, size = 16.sp, color = if (enabled) p.text else p.sub, maxLines = 1)
                if (sub != null) T(sub, Modifier.padding(top = 2.dp), 12.sp, p.sub, maxLines = 2)
            }
            if (value != null) T(value, Modifier.padding(start = 12.dp), 15.sp, p.accent, FontWeight.Medium, 1)
            if (toggle != null) { Spacer(Modifier.width(12.dp)); Toggle(toggle) }
        }
    }
}

@Composable
fun SectionTitle(text: String) =
    T(text.uppercase(), Modifier.padding(start = 14.dp, top = 12.dp, bottom = 4.dp), 11.sp, LocalPal.current.sub, FontWeight.SemiBold)

/** A raised panel, the surface colour with rounded corners. */
@Composable
fun Panel(modifier: Modifier = Modifier, radius: Dp = 18.dp, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPal.current
    Box(modifier.shadow(12.dp, RoundedCornerShape(radius)).clip(RoundedCornerShape(radius)).background(p.surface), content = content)
}
