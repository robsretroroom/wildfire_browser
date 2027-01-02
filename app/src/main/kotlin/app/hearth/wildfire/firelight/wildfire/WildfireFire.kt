package app.hearth.wildfire.firelight.wildfire

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import app.hearth.wildfire.firelight.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.RowScope
import app.hearth.wildfire.firelight.FireApp
import app.hearth.wildfire.firelight.FireButton
import app.hearth.wildfire.firelight.FireCardSpec
import app.hearth.wildfire.firelight.FireFocusKind
import app.hearth.wildfire.firelight.FireFontScale
import app.hearth.wildfire.firelight.FireHeader
import app.hearth.wildfire.firelight.FireIcon
import app.hearth.wildfire.firelight.FireIconButton
import app.hearth.wildfire.firelight.FireIcons
import app.hearth.wildfire.firelight.FireMark
import app.hearth.wildfire.firelight.FirePal
import app.hearth.wildfire.firelight.FireSpec
import app.hearth.wildfire.firelight.FireStatus
import app.hearth.wildfire.firelight.LocalFireSerif
import app.hearth.wildfire.firelight.fireFocus
import app.hearth.wildfire.firelight.fireGlass
import app.hearth.wildfire.firelight.fireFloat
import app.hearth.wildfire.underWindow
import app.hearth.wildfire.firelight.fireSolid
import app.hearth.wildfire.firelight.fireText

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
    FireCardSpec(FireIcons.shield, "Privacy", "Search engine, uBlock"),
    FireCardSpec(FireIcons.globe, "Sites", "Links, text size, zoom"),
    FireCardSpec(FireIcons.home, "Hearth", "Theme, confirm button", mark = FireApp.Hearth),
)

/**
 * The browser's header: the tabs button with the number of tabs, the address bar (Wildfire's logo, the site in the
 * quieter colour and the rest of the address, the blocked count, Stop), the quick menu button, the clock and battery.
 * While a page loads the ember stands in the logo's place ([work]), as wide as it, so the address never moves. [focus]: "tabs", "address" or "menu", or null.
 * With [editing] the address bar is the focused field; [selected] is the selected end of the address.
 */
@Composable
fun FireWildfireHeader(
    pal: FirePal,
    tabs: Int,
    host: String,
    path: String,
    blocked: Int?,
    loading: Boolean,
    time: String,
    battery: Int?,
    modifier: Modifier = Modifier,
    work: FireWork? = null,
    focus: String? = null,
    editing: Boolean = false,
    selected: String = "",
    /**
     * With [editing]: Wildfire's own text field lies over the address bar and draws the text and its caret itself, so the
     * bar draws neither. True while the field has the focus, false while a suggestion has it. Null: the bar draws [host].
     */
    ownField: Boolean? = null,
    animate: Boolean = true,
    modifierOf: (String) -> Modifier = { Modifier },
    /** A private tab: a "Private" pill at the end of the address bar. */
    isPrivate: Boolean = false,
    /**
     * Wildfire's own round button at the end of the address bar, a focus stop ("reload"): Reload, or Stop while
     * [loading]. Null: none, and while loading only the plain Stop the board shows. Held upright there is none.
     */
    reload: Boolean? = null,
    /** The board's plain Stop while loading, when there is no [reload]: only a drawing, so Wildfire itself turns it off. */
    plainStop: Boolean = true,
    /** The quick menu's symbol: [FireIcons.quickMenu] held sideways, [FireIcons.quickMenuUpright] held upright, where the menu comes from below. */
    quickIcon: List<String> = FireIcons.quickMenu,
    /** The clock and battery at the right; off held upright, where FireCameraStrip shows them. */
    status: Boolean = true,
    /** 28 from the sides; 16 on compact screens. */
    side: androidx.compose.ui.unit.Dp = 28.dp,
    /** On the start page, in place of the site: Wildfire's search icon and this ("Search or type an address"). */
    placeholder: String? = null,
) {
    Box(modifier) {
        FireHeader(side = side, right = {
            FireIconButton(quickIcon, "Quick menu", pal, focus == "menu", modifierOf("menu"), animate = animate)
            if (status) FireStatus(time, battery, pal, Modifier.underWindow())
        }) {
            FireButton("$tabs", pal, focus == "tabs", modifierOf("tabs"), icon = FireIcons.tabs, animate = animate, height = 42.dp)
            val shape = RoundedCornerShape(50)
            val on = if (editing) ownField != false else focus == "address"
            Row(
                modifierOf("address").weight(1f).height(44.dp)
                    .fireFocus(on, FireFocusKind.Dense, 22.dp, pal, animate)
                    .clip(shape)
                    .then(if (on) Modifier.background(pal.focusFill, shape) else Modifier.fireGlass(pal, shape))
                    .padding(start = if (editing) 18.dp else 16.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!editing && placeholder != null) FireIcon(FireIcons.search, if (on) pal.onFocusAccent else pal.sub, size = 18.dp, stroke = 2.2f)
                else if (!editing) Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    if (work != null) FireWorkEmber(work, pal, animate = animate) else FireMark(FireApp.Wildfire, pal, 22.dp, label = null)
                }
                val text = if (!editing && placeholder != null) buildAnnotatedString {
                    withStyle(SpanStyle(color = if (on) pal.onFocusSub else pal.sub)) { append(placeholder) }
                } else buildAnnotatedString {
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
                val drawn = !editing || ownField == null
                if (drawn) BasicText(text, Modifier.weight(1f, fill = !editing), style = fireText(if (editing) FireType.ROW else FireType.BODY, if (on) pal.onFocus else pal.text, FontWeight.Normal), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (editing && drawn) Box(Modifier.size(2.dp, 22.dp).background(pal.onFocusAccent))
                if (editing) Spacer(Modifier.weight(1f))
                if (!editing && blocked != null) {
                    Row(
                        Modifier.height(28.dp).clip(RoundedCornerShape(50)).background(pal.text.copy(alpha = 0.10f)).padding(horizontal = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FireIcon(FireIcons.shield, pal.accent, size = 13.dp, stroke = 2.4f)
                        BasicText("$blocked blocked", style = fireText(FireType.SMALL, if (on) pal.onFocus else pal.text, FontWeight.SemiBold), maxLines = 1)
                    }
                }
                if (!editing && isPrivate) {
                    Row(
                        Modifier.height(26.dp).clip(RoundedCornerShape(50)).background(Color(0xFF4A3466)).padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FireIcon(FireIcons.mask, Color(0xFFE8D9FF), size = 13.dp, stroke = 2f)
                        BasicText("Private", style = fireText(FireType.CAPS, Color(0xFFE8D9FF), FontWeight.SemiBold), maxLines = 1)
                    }
                }
                if (!editing && reload != null) {
                    // Wildfire's reload, or Stop while loading: its own focus stop inside the address bar
                    val f = focus == "reload"
                    val round = RoundedCornerShape(50)
                    Box(
                        modifierOf("reload").fireFocus(f, FireFocusKind.Dense, 16.dp, pal, animate).size(32.dp).clip(round)
                            .fireFocusFill(f, pal, round, animate, Modifier.background((if (on) pal.onFocus else pal.text).copy(alpha = if (on) 0.10f else 0.12f), round)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val ink = fireInk(f, pal.onFocus, if (on) pal.onFocus else pal.text, animate)
                        if (loading) FireIcon(FireIcons.close, ink, size = 14.dp, stroke = 2.4f, label = "Stop")
                        else FireIcon(FireIcons.restart, ink, size = 15.dp, stroke = 2.2f, label = "Reload")
                    }
                } else if (!editing && loading && plainStop) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(pal.text.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        FireIcon(FireIcons.close, pal.text, size = 14.dp, stroke = 2.4f, label = "Stop")
                    }
                }
            }
        }
    }
}

/** How wide the frame round the page is where no bar stands. */
val WILDFIRE_EDGE = 12.dp

/** The round corners of the page. */
val PAGE_RADIUS = 20.dp

/**
 * The page: Wildfire's web view sits in this sheet, 12 from the sides, with rounded corners. [edge]: nothing stands under it, so
 * it ends 12 above the lower edge too, and the frame goes all the way round. [full]: a video in full
 * screen, edge to edge (the same sheet, so the web view inside is never made anew).
 */
@Composable
fun FireWildfireSheet(modifier: Modifier = Modifier, full: Boolean = false, edge: Boolean = false, page: @Composable BoxScope.() -> Unit) {
    Box(if (full) modifier else modifier.padding(start = WILDFIRE_EDGE, end = WILDFIRE_EDGE, bottom = if (edge) WILDFIRE_EDGE else 0.dp).clip(RoundedCornerShape(PAGE_RADIUS)), content = page)
}

/**
 * A bar over the lower end of the page's sheet: the plain colour of the frame, and above it the two round corners in which the page ends.
 * They are drawn outside the bar, so a press there is still the page's, and they move with it.
 */
fun Modifier.fireWildfireEnd(pal: FirePal): Modifier = this.drawBehind {
    val r = PAGE_RADIUS.toPx()
    val e = WILDFIRE_EDGE.roundToPx().toFloat()
    val w = size.width
    drawRect(pal.bg)
    val p = androidx.compose.ui.graphics.Path()
    // one pixel into the bar, so no line shows between the two
    p.moveTo(0f, -r); p.lineTo(e, -r)
    p.arcTo(androidx.compose.ui.geometry.Rect(e, -2 * r, e + 2 * r, 0f), 180f, -90f, false)
    p.lineTo(e + r, 1f); p.lineTo(0f, 1f); p.close()
    p.moveTo(w, -r); p.lineTo(w - e, -r)
    p.arcTo(androidx.compose.ui.geometry.Rect(w - e - 2 * r, -2 * r, w - e, 0f), 0f, 90f, false)
    p.lineTo(w - e - r, 1f); p.lineTo(w, 1f); p.close()
    drawPath(p, pal.bg)
}

/**
 * The panel of the quick menu, from the right or, as a [sheet], from below: solid, or glass with "See-through menus" ([fireFloat]); [over] a web page. The thin edge
 * runs round it, as in Hearth's; only the side against the screen's edge gets none.
 */
@Composable
fun Modifier.fireWildfirePanel(pal: FirePal, sheet: Boolean, over: Boolean, animate: Boolean): Modifier = this
    .fireFloat(pal, if (sheet) RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp) else RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp), over, animate, edge = false)
    .drawBehind {
        val w = 1.dp.toPx()
        val h = w / 2
        val d = (22.dp.toPx() - h) * 2
        val edge = androidx.compose.ui.graphics.Path()
        if (sheet) {
            edge.moveTo(h, size.height)
            edge.arcTo(androidx.compose.ui.geometry.Rect(h, h, h + d, h + d), 180f, 90f, false)
            edge.arcTo(androidx.compose.ui.geometry.Rect(size.width - h - d, h, size.width - h, h + d), 270f, 90f, false)
            edge.lineTo(size.width - h, size.height)
        } else {
            edge.moveTo(size.width, h)
            edge.arcTo(androidx.compose.ui.geometry.Rect(h, h, h + d, h + d), 270f, -90f, false)
            edge.arcTo(androidx.compose.ui.geometry.Rect(h, size.height - h - d, h + d, size.height - h), 180f, -90f, false)
            edge.lineTo(size.width, size.height - h)
        }
        drawPath(edge, pal.line, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
    }

/**
 * One row of Wildfire's list windows (Bookmarks, History, Downloads), after the rows of the boards: its picture, its name and the
 * line under it. A download has an [ember] at the end (lit: done, a coal: failed) and, while it runs ([download]), is
 * drawn as in every app ([FireDownloading]). The name of a [file] is cut in the middle, so its ending stays. A long name runs while the row has the focus, as in the kit's [app.hearth.wildfire.firelight.FireRow].
 */
@Composable
fun FireWildfireRow(
    title: String,
    sub: String,
    pal: FirePal,
    focused: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    chevron: Boolean = false,
    ember: Boolean? = null,
    download: FireDownload? = null,
    file: Boolean = false,
    lead: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(FireSpec.ROW_RADIUS)
    val ink = fireInk(focused, pal.onFocus, pal.text, animate)
    val inkSub = fireInk(focused, pal.onFocusSub, pal.sub, animate)
    Row(
        modifier.fillMaxWidth()
            .fireFocus(focused, FireFocusKind.Dense, FireSpec.ROW_RADIUS, pal, animate)
            .heightIn(min = 48.dp)
            .clip(shape)
            .fireFocusFill(focused, pal, shape, animate)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lead()
        val words = @Composable {
            Column {
                val style = fireText(FireType.ROW, ink, FontWeight.SemiBold)
                if (file && !(focused && animate)) FileName(title, style)
                else BasicText(title, Modifier.fireLongName(focused, animate), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // how much of a download is there may take a second line where the row is narrow, as on a phone
                BasicText(sub, style = fireText(FireType.SMALL, inkSub), maxLines = if (download != null) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (download != null) FireDownloading(download.progress, pal, focused, Modifier.weight(1f), animate, words)
        else Box(Modifier.weight(1f)) { words() }
        if (ember != null) FireEmberDot(ember, pal)
        if (chevron) FireIcon(app.hearth.wildfire.Icons.chevron, inkSub, size = 16.dp)
    }
}

/** A file's name on one line, cut in the middle where it doesn't fit ([fireShortName]). TalkBack reads the whole name. */
@Composable
private fun FileName(name: String, style: androidx.compose.ui.text.TextStyle) {
    val measure = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints {
        val room = constraints
        val shown = androidx.compose.runtime.remember(name, style, room.maxWidth, measure) {
            if (!room.hasBoundedWidth) name else fireShortName(name) { measure.measure(it, style, softWrap = false, maxLines = 1).size.width <= room.maxWidth }
        }
        BasicText(shown, if (shown == name) Modifier else Modifier.semantics { contentDescription = name }, style = style, maxLines = 1, softWrap = false)
    }
}

/** A suggestion while typing an address: what to go to, and where it comes from (Search, History, Bookmark). */
data class WildfireSuggestion(val text: String, val kind: String)

/**
 * The suggestions under the address bar while typing, solid over the page. [focused] is the focused one, or -1. [modifier]
 * gives its place and width (the address bar's); when it is higher than its room it scrolls inside, with a soft fade.
 */
@Composable
fun FireWildfireSuggestions(
    items: List<WildfireSuggestion>,
    focused: Int,
    pal: FirePal,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    rowModifier: (Int) -> Modifier = { Modifier },
) {
    val scroll = rememberScrollState()
    Column(
        modifier.fireSolid(pal, RoundedCornerShape(20.dp)).padding(8.dp)
            .fireListFade(scroll).verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { i, it ->
            val on = i == focused
            val shape = RoundedCornerShape(14.dp)
            Row(
                rowModifier(i).fillMaxWidth().height(52.dp)
                    .fireFocus(on, FireFocusKind.Dense, 14.dp, pal, animate)
                    .clip(shape)
                    .fireFocusFill(on, pal, shape, animate)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ic = when (it.kind) { "History" -> FireIcons.activity; "Bookmark" -> FireIcons.bookmark; else -> FireIcons.search }
                FireIcon(ic, fireInk(on, pal.onFocusAccent, pal.sub, animate), size = 16.dp, stroke = 2.2f)
                BasicText(it.text, Modifier.weight(1f), style = fireText(FireType.BODY, fireInk(on, pal.onFocus, pal.text, animate)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(it.kind, style = fireText(FireType.CAPS, fireInk(on, pal.onFocusSub, pal.sub, animate)), maxLines = 1)
            }
        }
    }
}
