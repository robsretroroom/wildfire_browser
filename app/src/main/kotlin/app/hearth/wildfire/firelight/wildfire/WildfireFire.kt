package app.hearth.wildfire.firelight.wildfire

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hearth.wildfire.R
import app.hearth.wildfire.firelight.FireApp
import app.hearth.wildfire.firelight.FireBarTrack
import app.hearth.wildfire.firelight.FireButton
import app.hearth.wildfire.firelight.FireButtonStyle
import app.hearth.wildfire.firelight.FireCardSpec
import app.hearth.wildfire.firelight.FireFocusKind
import app.hearth.wildfire.firelight.FireFontScale
import app.hearth.wildfire.firelight.FireHeader
import app.hearth.wildfire.firelight.FireHint
import app.hearth.wildfire.firelight.FireHints
import app.hearth.wildfire.firelight.FireIcon
import app.hearth.wildfire.firelight.FireIconButton
import app.hearth.wildfire.firelight.FireIcons
import app.hearth.wildfire.firelight.FireMark
import app.hearth.wildfire.firelight.FirePal
import app.hearth.wildfire.firelight.FireQuickPanel
import app.hearth.wildfire.firelight.FireQuickTabs
import app.hearth.wildfire.firelight.FireScrim
import app.hearth.wildfire.firelight.FireSpec
import app.hearth.wildfire.firelight.FireStatus
import app.hearth.wildfire.firelight.FireType
import app.hearth.wildfire.firelight.LocalFireSerif
import app.hearth.wildfire.firelight.fireFocus
import app.hearth.wildfire.firelight.fireGlass
import app.hearth.wildfire.firelight.fireSolid
import app.hearth.wildfire.firelight.fireText
import app.hearth.wildfire.firelight.fireTitle

// Wildfire's own Firelight parts: the browser's screens, drawn exactly as the canvas "Firelight — all four apps" shows
// them. Not shared with the other apps. Over a web page everything is solid. Each layout only draws: Wildfire passes its
// data, which part is focused and its own focus handling through the modifiers, so where focus goes stays as it is.

/** Fraunces, bundled (OFL), for the titles. */
val WildfireFraunces = FontFamily(
    Font(R.font.fraunces_medium, FontWeight.Medium),
    Font(R.font.fraunces_semibold, FontWeight.SemiBold),
)

/** Wrap Wildfire's root in this: titles in Fraunces, the font size followed up to 1.3. */
@Composable
fun WildfireFireType(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFireSerif provides WildfireFraunces) { FireFontScale(content) }
}

/** Wildfire's own three settings cards (top row). */
val WildfireSettingsCards = listOf(
    FireCardSpec(FireIcons.shield, "Search and privacy", "Search engine, uBlock, tracking protection"),
    FireCardSpec(FireIcons.globe, "Sites", "Permissions, zoom, desktop site, data"),
    FireCardSpec(FireIcons.home, "Hearth", "Hearth\u2019s buttons and theme, backup folder"),
)

/** The steps of Wildfire's setup, for FireSetupFrame. */
val WildfireSetupSteps = listOf("Welcome", "Search", "Privacy", "Done")

/**
 * The browser's header: the tabs button with the number of tabs, the address bar (Wildfire's logo, the site in the
 * quieter colour and the rest of the address, the blocked count, Stop), the quick menu button, the clock and battery,
 * and the loading line along the bottom edge while a page loads. [focus]: "tabs", "address" or "menu", or null.
 * With [editing] the address bar is the focused field; [selected] is the selected end of the address.
 */
@Composable
fun FireWildfireHeader(
    pal: FirePal,
    tabs: Int,
    host: String,
    path: String,
    blocked: Int?,
    progress: Float?,
    time: String,
    battery: Int?,
    modifier: Modifier = Modifier,
    focus: String? = null,
    editing: Boolean = false,
    selected: String = "",
    animate: Boolean = true,
    modifierOf: (String) -> Modifier = { Modifier },
) {
    Box(modifier) {
        FireHeader(right = {
            FireIconButton(FireIcons.sliders, "Quick menu", pal, focus == "menu", modifierOf("menu"), animate = animate)
            FireStatus(time, battery, pal)
        }) {
            FireButton("$tabs", pal, focus == "tabs", modifierOf("tabs"), icon = FireIcons.tabs, animate = animate, height = 42.dp)
            val shape = RoundedCornerShape(50)
            val on = focus == "address" || editing
            Row(
                modifierOf("address").weight(1f).height(44.dp)
                    .fireFocus(on, FireFocusKind.Dense, 22.dp, pal, animate)
                    .clip(shape)
                    .then(if (on) Modifier.background(pal.focusFill, shape) else Modifier.fireGlass(pal, shape))
                    .padding(start = if (editing) 18.dp else 16.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!editing) FireMark(FireApp.Wildfire, pal, 22.dp, label = null)
                val text = buildAnnotatedString {
                    if (editing) {
                        val full = host + path
                        val cut = (full.length - selected.length).coerceAtLeast(0)
                        append(full.substring(0, cut))
                        withStyle(SpanStyle(background = pal.accent.copy(alpha = 0.35f))) { append(full.substring(cut)) }
                    } else {
                        withStyle(SpanStyle(color = if (on) pal.onFocusSub else pal.sub)) { append(host) }
                        append(path)
                    }
                }
                BasicText(text, Modifier.weight(1f, fill = !editing), style = fireText(if (editing) 16.sp else 15.sp, if (on) pal.onFocus else pal.text, FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (editing) Box(Modifier.size(2.dp, 22.dp).background(pal.onFocusAccent))
                if (editing) Spacer(Modifier.weight(1f))
                if (!editing && blocked != null) {
                    Row(
                        Modifier.height(28.dp).clip(RoundedCornerShape(50)).background(pal.text.copy(alpha = 0.10f)).padding(horizontal = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FireIcon(FireIcons.shield, pal.accent, size = 13.dp, stroke = 2.4f)
                        BasicText("$blocked blocked", style = fireText(13.sp, if (on) pal.onFocus else pal.text, FontWeight.SemiBold), maxLines = 1)
                    }
                }
                if (!editing && progress != null) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(pal.text.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        FireIcon(FireIcons.close, pal.text, size = 14.dp, stroke = 2.4f, label = "Stop")
                    }
                }
            }
        }
        if (progress != null) FireBarTrack(progress, pal, pal.accent.copy(alpha = 0.12f), Modifier.align(Alignment.BottomStart), height = 3.dp)
    }
}

/** The page: Wildfire's web view sits in this sheet, 12 from the sides, with rounded top corners. */
@Composable
fun FireWildfireSheet(modifier: Modifier = Modifier, page: @Composable BoxScope.() -> Unit) {
    Box(modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)), content = page)
}

/** One open tab: its title, its site, and its picture and site icon (drawn by Wildfire). */
data class WildfireTab(val title: String, val host: String)

/**
 * The tab view, sliding down over the page: "Tabs" and how many are open, Normal and Private, the tab cards five to a
 * row with "New tab" last, and the hints. [focused] is the focused card (the last index is New tab), or -1.
 */
@Composable
fun FireWildfireTabs(
    pal: FirePal,
    tabs: List<WildfireTab>,
    focused: Int,
    privateShown: Boolean,
    count: String,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    cardModifier: (Int) -> Modifier = { Modifier },
    picture: @Composable BoxScope.(Int) -> Unit = {},
    icon: @Composable BoxScope.(Int) -> Unit = {},
    hints: List<FireHint> = listOf(FireHint("A", "Switch"), FireHint("X", "Close tab"), FireHint("Y", "New tab"), FireHint("R1", "Private tabs"), FireHint("B", "Hide")),
) {
    Box(modifier.fillMaxSize()) {
        FireScrim(pal)
        Column(
            Modifier.fillMaxWidth()
                .fireSolid(pal, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(FireSpec.GAP),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("Tabs", style = fireTitle(28.sp, pal.text))
                    BasicText(count, Modifier.padding(top = 2.dp), style = fireText(FireType.SMALL, pal.sub))
                }
                Row(Modifier.fireGlass(pal, RoundedCornerShape(50)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("Normal", "Private").forEachIndexed { i, l ->
                        val on = (i == 1) == privateShown
                        Box(
                            Modifier.height(32.dp)
                                .fireFocus(on, FireFocusKind.Dense, 16.dp, pal, animate)
                                .clip(RoundedCornerShape(50))
                                .then(if (on) Modifier.background(pal.focusFill) else Modifier)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { BasicText(l, style = fireText(13.sp, if (on) pal.onFocus else pal.sub, FontWeight.SemiBold)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                (0..tabs.size).forEach { i ->
                    val on = i == focused
                    val shape = RoundedCornerShape(20.dp)
                    if (i == tabs.size) {
                        val line = pal.line
                        Column(
                            cardModifier(i).weight(1f).height(182.dp)
                                .fireFocus(on, FireFocusKind.Grow, 20.dp, pal, animate)
                                .clip(shape)
                                .then(if (on) Modifier.background(pal.focusFill) else Modifier.background(pal.glass))
                                .drawBehind {
                                    if (!on) drawRoundRect(line.copy(alpha = 0.9f), cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                                },
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            FireIcon(FireIcons.plus, if (on) pal.onFocus else pal.text, size = 24.dp, stroke = 2f)
                            BasicText("New tab", style = fireText(14.sp, if (on) pal.onFocus else pal.text, FontWeight.SemiBold))
                        }
                    } else {
                        val t = tabs[i]
                        Column(
                            cardModifier(i).weight(1f)
                                .fireFocus(on, FireFocusKind.Grow, 20.dp, pal, animate)
                                .clip(shape)
                                .then(if (on) Modifier.background(pal.focusFill) else Modifier.fireSolid(pal, shape))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp))) { picture(i) }
                            Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))) { icon(i) }
                                Column(Modifier.weight(1f)) {
                                    BasicText(t.title, style = fireText(14.sp, if (on) pal.onFocus else pal.text, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    BasicText(t.host, style = fireText(12.sp, if (on) pal.onFocusSub else pal.sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(if (on) pal.onFocus.copy(alpha = 0.1f) else pal.text.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) { FireIcon(FireIcons.close, if (on) pal.onFocusSub else pal.text, size = 12.dp, stroke = 2.6f, label = "Close tab") }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { FireHints(hints, pal) }
        }
    }
}

/** The icons and names of the tabs of Wildfire's quick menu. */
val WildfireQuickTabs = listOf(FireIcons.page, FireIcons.bolt, FireIcons.bell)
val WildfireQuickTabNames = listOf("Page", "Quick settings", "Notifications")

/**
 * Wildfire's quick menu over the dimmed page: solid, Wildfire's logo and "This page", the clock and battery, the icon
 * tabs, then [content] (FireQuickRows: Wildfire settings, Zoom with FireStepper, Find on page, Save to bookmarks,
 * Desktop site with its ember, Translate page), and the hints at the bottom.
 */
@Composable
fun FireWildfireQuick(
    pal: FirePal,
    activeTab: Int,
    status: String,
    modifier: Modifier = Modifier,
    title: String = "This page",
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        FireScrim(pal)
        FireQuickPanel(title, pal, Modifier.align(Alignment.CenterEnd), overContent = true, mark = { FireMark(FireApp.Wildfire, pal, 26.dp, label = null) }, status = status) {
            FireQuickTabs(WildfireQuickTabs, WildfireQuickTabNames, activeTab, pal)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FireHints(listOf(FireHint("A", "Select"), FireHint("L1/R1", "Switch tab"), FireHint("B", "Close")), pal)
            }
        }
    }
}

/**
 * The find bar, solid, right under the header: the search field, "3 of 12", up and down, and Close. [focus]: "field",
 * "up", "down" or "close".
 */
@Composable
fun FireWildfireFindBar(
    pal: FirePal,
    query: String,
    found: String,
    modifier: Modifier = Modifier,
    focus: String? = null,
    animate: Boolean = true,
    modifierOf: (String) -> Modifier = { Modifier },
) {
    Row(
        modifier.fillMaxWidth().height(56.dp).background(pal.solid).padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        app.hearth.wildfire.firelight.FireField(query, "Find on page", pal, focus == "field", modifierOf("field").width(520.dp), height = 40.dp, textSize = 15f, animate = animate)
        BasicText(found, style = fireText(14.sp, pal.sub, FontWeight.SemiBold), maxLines = 1)
        FireIconButton(FireIcons.up, "Previous", pal, focus == "up", modifierOf("up"), style = FireButtonStyle.Quiet, animate = animate)
        FireIconButton(FireIcons.down, "Next", pal, focus == "down", modifierOf("down"), style = FireButtonStyle.Quiet, animate = animate)
        Spacer(Modifier.weight(1f))
        FireButton("Close", pal, focus == "close", modifierOf("close"), style = FireButtonStyle.Quiet, animate = animate)
    }
}

/** One download: its name, the line under it, how far it is (0 to 1, while downloading), and whether it is done or failed. */
data class WildfireDownload(val name: String, val sub: String, val progress: Float? = null, val done: Boolean = false, val failed: Boolean = false)

/**
 * The downloads page: back, Wildfire's logo, "Downloads" and how many; the downloads in a glass panel, each with its
 * file icon, name, the line under it, the loading line while it downloads, a lit ember when done and a coal when it
 * failed; the bar with "Open folder" and the hints.
 */
@Composable
fun FireWildfireDownloads(
    pal: FirePal,
    downloads: List<WildfireDownload>,
    focused: Int,
    count: String,
    time: String,
    battery: Int?,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    rowModifier: (Int) -> Modifier = { Modifier },
    back: @Composable () -> Unit = { FireIconButton(FireIcons.back, "Back", pal, false) },
    hints: List<FireHint> = listOf(FireHint("A", "Open"), FireHint("X", "Delete"), FireHint("Y", "Share"), FireHint("B", "Back")),
) {
    Column(modifier.fillMaxSize()) {
        FireHeader(right = { FireIconButton(FireIcons.search, "Search", pal, false); FireStatus(time, battery, pal) }) {
            back()
            app.hearth.wildfire.firelight.FireBrand(FireApp.Wildfire, "Downloads", pal, sub = count)
        }
        Column(
            Modifier.weight(1f).padding(start = 28.dp, end = 28.dp, top = 6.dp, bottom = 12.dp).fillMaxWidth()
                .fireGlass(pal, RoundedCornerShape(FireSpec.TILE_RADIUS)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            downloads.forEachIndexed { i, d ->
                val on = i == focused
                val shape = RoundedCornerShape(FireSpec.ROW_RADIUS)
                Row(
                    rowModifier(i).fillMaxWidth().height(68.dp)
                        .fireFocus(on, FireFocusKind.Dense, FireSpec.ROW_RADIUS, pal, animate)
                        .clip(shape)
                        .then(if (on) Modifier.background(pal.focusFill, shape) else Modifier)
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FireIcon(FireIcons.page, if (on) pal.onFocusAccent else pal.text, size = 22.dp, stroke = 2f)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        BasicText(d.name, style = fireText(16.sp, if (on) pal.onFocus else pal.text, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(d.sub, style = fireText(13.sp, if (on) pal.onFocusSub else pal.sub), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (d.progress != null) FireBarTrack(d.progress, pal, if (on) pal.onFocusSub.copy(alpha = 0.25f) else pal.text.copy(alpha = 0.14f), Modifier.padding(top = 5.dp), height = 4.dp)
                    }
                    if (d.done) app.hearth.wildfire.firelight.FireEmberDot(true, pal)
                    if (d.failed) app.hearth.wildfire.firelight.FireEmberDot(false, pal)
                }
            }
        }
        app.hearth.wildfire.firelight.FireBottomBar(pal, hints, left = { FireButton("Open folder", pal, false, height = 42.dp) })
    }
}
