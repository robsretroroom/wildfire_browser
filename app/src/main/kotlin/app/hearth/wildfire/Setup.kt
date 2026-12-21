package app.hearth.wildfire

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

// ---- the logo, drawn in parts so it can be animated ----

/** The parts of Wildfire's logo, in the coordinates of ic_launcher_foreground.xml (before its 0.64 scale). */
private object Mark {
    val flame = "M34.26,81.00 L37.61,58.28 Q39.10,62.01 43.57,63.50 Q40.59,43.39 60.89,31.10 Q59.59,38.54 63.31,43.01 Q66.66,46.74 71.13,43.01 Q72.25,53.44 77.83,59.77 L67.41,81.00 Z"
    val heart = "M42.46,67.97 L44.13,56.61 Q44.88,58.47 47.11,59.21 Q45.62,49.16 55.77,43.01 Q55.12,46.74 56.98,48.97 Q58.66,50.83 60.89,48.97 Q61.45,54.19 64.24,57.35 L59.03,67.97 Z"
    val mountains = listOf(
        "M13.78,90.68 L30.54,58.28 L46.92,90.68 Z" to Color(0xFFD98A35),
        "M59.03,90.68 L77.09,59.03 L94.41,90.68 Z" to Color(0xFFD98A35),
        "M33.52,90.68 L51.58,50.83 L69.64,90.68 Z" to Color(0xFFA85A24),
    )
    /** The three embers: centre and radius. */
    val embers = listOf(Triple(72.25f, 24.58f, 1.3f), Triple(78.58f, 31.84f, 2.05f), Triple(85.28f, 40.78f, 1.3f))
    val glow = Color(0xFF2A1E16)
    val coral = Color(0xFFFF7A45)
    val amber = Color(0xFFFFB454)
    /** The square that holds the logo. */
    const val LEFT = 10f
    const val TOP = 14f
    const val SIDE = 88f
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

/** How far each part of the logo is drawn, from 0 (not yet) to 1. */
class MarkState(
    val glow: Float = 1f,
    val mountains: List<Float> = listOf(1f, 1f, 1f),
    val spark: Float = 0f,
    val fire: Float = 1f,
    val flicker: Float = 1f,
    val embers: List<Float> = listOf(1f, 1f, 1f),
)

@Composable
fun WildfireMark(size: Dp, state: MarkState, modifier: Modifier = Modifier) {
    val flame = remember { path(Mark.flame) }
    val heart = remember { path(Mark.heart) }
    val hills = remember { Mark.mountains.map { (d, c) -> path(d) to c } }
    Canvas(modifier.size(size)) {
        val k = this.size.width / Mark.SIDE
        scale(k, k, Offset.Zero) {
            translate(-Mark.LEFT, -Mark.TOP) { drawMark(state, flame, heart, hills) }
        }
    }
}

private fun DrawScope.drawMark(s: MarkState, flame: Path, heart: Path, hills: List<Pair<Path, Color>>) {
    if (s.glow > 0f) drawCircle(Mark.glow.copy(alpha = s.glow), 27.93f, Offset(54f, 60.52f))
    if (s.fire > 0f) {
        // the fire grows from behind the mountains, wider and taller, and flickers a little once it burns
        withTransform({ scale(0.3f + 0.7f * s.fire, s.fire * s.flicker, Offset(54f, 81f)) }) {
            drawPath(flame, Mark.coral)
            drawPath(heart, Mark.amber)
        }
    }
    if (s.spark > 0f) drawCircle(Mark.amber.copy(alpha = s.spark), 3f, Offset(53f, 79f))
    hills.forEachIndexed { i, (p, c) ->
        val r = s.mountains.getOrElse(i) { 1f }
        if (r > 0f) translate(0f, (1f - r) * 30f) { drawPath(p, c.copy(alpha = r)) }
    }
    Mark.embers.forEachIndexed { i, (x, y, rad) ->
        val e = s.embers.getOrElse(i) { 1f }
        if (e > 0f) drawCircle(Mark.amber.copy(alpha = e), rad, Offset(61f + (x - 61f) * e, 31f + (y - 31f) * e))
    }
}

private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun ease(x: Float) = FastOutSlowInEasing.transform(x)

/**
 * The splash values Hearth uses, so the three splashes match: length, background, glow, logo and text sizes, fade timing.
 * Times are in percent of the whole splash. (To move into the shared Firelight kit with Hearth and Cauldron.)
 */
object SplashSpec {
    const val MS = 5200
    const val LOGO_DP = 210
    const val GLOW_DP = 420
    const val NAME_SP = 32
    const val BY_SP = 12
    /** Everything but the background fades out over this span, the background over the last tenth. */
    const val FADE_FROM = 84f
    const val FADE_TO = 99f
    const val BG_FADE_FROM = 90f
    /** The glow behind the logo comes up with the fire and goes with the fade. */
    const val GLOW_FROM = 30f
    const val GLOW_TO = 53f
    const val NAME_FROM = 50f
    const val NAME_TO = 59f
    const val BY_FROM = 58f
    const val BY_TO = 65f
}

/**
 * After the setup, with Hearth's timing and look: the mountains rise one by one, an ember lights, the fire opens behind them with
 * the glow, the embers fly off and the name appears, then everything fades into the start page. Any button or a tap skips it.
 */
@Composable
fun SetupSplash(a: MainActivity) {
    val p = LocalPal.current
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(100f, tween(SplashSpec.MS, easing = LinearEasing))
        a.endSplash()
    }
    // the sounds follow the picture, as in Hearth's splash: a stone for each mountain, a crackle when the ember lights,
    // the ignite as the fire opens, a crackle as the embers fly. Silent with UI sounds off.
    LaunchedEffect(Unit) {
        val marks = listOf<Pair<Float, () -> Unit>>(
            4f to { Sounds.stone() }, 12f to { Sounds.stone() }, 20f to { Sounds.stone() },
            27f to { Sounds.crackle() }, 30f to { Sounds.ignite() }, 44f to { Sounds.crackle() },
        )
        var next = 0
        while (next < marks.size) {
            kotlinx.coroutines.delay(30)
            while (next < marks.size && clock.value >= marks[next].first) { marks[next].second(); next++ }
        }
    }
    val t = clock.value
    fun s(x: Float, y: Float) = ((t - x) / (y - x)).coerceIn(0f, 1f)
    val fade = 1f - s(SplashSpec.FADE_FROM, SplashSpec.FADE_TO)
    // as Hearth's stones: the mountains rise over the first 29 percent, then the fire
    val state = MarkState(
        glow = 0f,
        mountains = listOf(ease(s(2f, 11f)), ease(s(10f, 19f)), ease(s(18f, 27f))),
        spark = s(26f, 29f) * (1f - s(31f, 34f)),
        fire = ease(s(30f, 45f)),
        flicker = if (t > 45f) 1f + 0.025f * sin(t * 2.2f) else 1f,
        embers = listOf(ease(s(44f, 52f)), ease(s(47f, 55f)), ease(s(50f, 58f))),
    )
    val glowAlpha = s(SplashSpec.GLOW_FROM, SplashSpec.GLOW_TO) * (1f - s(SplashSpec.FADE_FROM, 100f))
    Box(
        Modifier.fillMaxSize().background(p.bg.copy(alpha = 1f - s(SplashSpec.BG_FADE_FROM, 100f)))
            .clickable(remember { MutableInteractionSource() }, indication = null) { a.endSplash() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(SplashSpec.GLOW_DP.dp).graphicsAlpha(glowAlpha)
                .background(Brush.radialGradient(listOf(p.accent.copy(alpha = 0.25f), Color(0xFFFF7A45).copy(alpha = 0.08f), Color.Transparent))),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            WildfireMark(SplashSpec.LOGO_DP.dp, state, Modifier.graphicsAlpha(fade))
            Spacer(Modifier.height(4.dp))
            T(
                "Wildfire",
                Modifier.graphicsAlpha(s(SplashSpec.NAME_FROM, SplashSpec.NAME_TO) * fade)
                    .graphicsLayer { translationY = 8.dp.toPx() * (1f - s(SplashSpec.NAME_FROM, SplashSpec.NAME_TO)) },
                SplashSpec.NAME_SP, p.text, FontWeight.SemiBold, 1,
            )
            T("by Rob\u2019s Retro Room", Modifier.graphicsAlpha(s(SplashSpec.BY_FROM, SplashSpec.BY_TO) * 0.85f * fade), SplashSpec.BY_SP, p.sub, maxLines = 1)
        }
    }
}

private fun Modifier.graphicsAlpha(v: Float) = this.graphicsLayer { alpha = v.coerceIn(0f, 1f) }

// ---- the setup ----

private enum class SetupStep(val label: String) { WELCOME("Welcome"), SEARCH("Search"), HEARTH("Hearth"), LINKS("Links"), DONE("Done") }

/** Ember, the controller keyboard, or another keyboard of the family, is installed. */
private fun MainActivity.hasEmber(): Boolean = listOf("app.hearth.ember", "app.hearth.ember.debug").any {
    runCatching { packageManager.getPackageInfo(it, 0) }.isSuccess
}

private fun MainActivity.isDefaultBrowser(): Boolean = Build.VERSION.SDK_INT >= 29 &&
    runCatching { getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_BROWSER) == true }.getOrDefault(false)

/**
 * The first-time setup, in Hearth's and Cauldron's design: on a wide screen a panel on the left with the logo, whose fire grows
 * with each step, and the step dots; the step itself on the right. On a phone a small logo sits on top instead. Four steps and
 * one optional one, then a summary. Everything here can be changed later in Settings.
 */
@Composable
fun SetupScreen(a: MainActivity) {
    val p = LocalPal.current
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val compact = LocalCompact.current
    val steps = SetupStep.entries
    val i = a.prefs.setupStep.coerceIn(0, steps.lastIndex)
    val step = steps[i]
    fun go(n: Int) { a.prefs.setupStep = n.coerceIn(0, steps.lastIndex); a.settingsVersion++ }
    a.setupBack = { if (i > 0) go(i - 1) }
    val first = remember(i) { FocusRequester() }
    LaunchedEffect(i) { first.tryFocus() }
    val fire by animateFloatAsState(0.32f + 0.68f * i / steps.lastIndex, tween(if (a.prefs.animations) 500 else 0), label = "setupFire")
    val markState = MarkState(fire = fire, embers = if (step == SetupStep.DONE) listOf(1f, 1f, 1f) else listOf(0f, 0f, 0f))
    val trap = rememberTrap(hold = true) { a.dialog == null && a.setup }
    Box(Modifier.fillMaxSize().then(trap).background(p.bg).solid()) {
        Row(Modifier.fillMaxSize()) {
            if (!compact) {
                Column(
                    Modifier.width(300.dp).fillMaxHeight().background(Brush.radialGradient(listOf(p.accent.copy(alpha = 0.10f + 0.04f * i), Color.Transparent))),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    WildfireMark(160.dp, markState)
                    Spacer(Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        steps.indices.forEach { d ->
                            Box(Modifier.height(8.dp).width(if (d == i) 26.dp else 8.dp).clip(RoundedCornerShape(4.dp)).background(if (d <= i) p.accent else p.line))
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = if (compact) 20.dp else 12.dp, end = if (compact) 20.dp else 44.dp, top = 24.dp, bottom = 12.dp),
                ) {
                    if (compact) WildfireMark(64.dp, markState)
                    val label = when (step) {
                        SetupStep.DONE -> "ALL SET"
                        SetupStep.LINKS -> "OPTIONAL STEP"
                        else -> "STEP ${i + 1} OF 4"
                    }
                    T(label, Modifier.padding(top = 6.dp), 13, p.accent, FontWeight.SemiBold, 1)
                    Spacer(Modifier.height(6.dp))
                    when (step) {
                        SetupStep.WELCOME -> Welcome(a, first) { go(1) }
                        SetupStep.SEARCH -> Search(a, first) { go(2) }
                        SetupStep.HEARTH -> if (HearthTheme.installed) HearthStep(a, first) { go(3) } else LookStep(a, first) { go(3) }
                        SetupStep.LINKS -> Links(a, first) { go(4) }
                        SetupStep.DONE -> Done(a, first) { n -> go(n) }
                    }
                }
                HintBar(if (i > 0) listOf("A" to "Select", "B" to "Back") else listOf("A" to "Select"))
            }
        }
    }
}

@Composable
private fun StepText(title: String, text: String) {
    T(title, size = 28, weight = FontWeight.SemiBold, maxLines = 2)
    SubLabel(text, Modifier.padding(top = 8.dp, bottom = 14.dp), 16)
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun Welcome(a: MainActivity, first: FocusRequester, next: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val s = a.prefs
    StepText("Welcome to Wildfire", "A browser for your controller, on Firefox's engine. Four short steps, all changeable later in Settings.")
    SettingRow(
        "Button layout", "Which button confirms. Swapped is the Nintendo layout, and swaps X and Y too",
        if (a.look.confirmRight) "Swapped" else "Standard", focusRequester = first,
    ) {
        a.dialog = Dlg.Pick("Button layout", buttonLayoutNames, if (a.look.confirmRight) 1 else 0) {
            s.confirmRight = it == 1; s.hearthLayout = false; a.updateLook()
        }
    }
    SettingRow("Learn the confirm button", "Press the button that should confirm and Wildfire sets the layout", value = "Start") { a.dialog = Dlg.LearnConfirm }
    if (HearthTheme.installed) SettingRow("Hearth is on this device", "Wildfire can look and work like it, in step 3", value = "Found") {}
    Buttons { HButton(next, label = "Next", kind = Kind.Primary) }
}

@Composable
private fun Search(a: MainActivity, first: FocusRequester, next: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val s = a.prefs
    StepText("Search and privacy", "Where searches go, and what Wildfire blocks. Ads and trackers are blocked from the start.")
    SettingRow("Search engine", "Used when what you type is not an address", searchNames[s.search.coerceIn(0, searchNames.lastIndex)], focusRequester = first) {
        a.dialog = Dlg.Pick("Search engine", searchNames, s.search) { s.search = it; a.updateLook() }
    }
    val hasSuggest = suggestUrls.getOrNull(s.search) != null
    SettingRow(
        "Search suggestions",
        if (hasSuggest) "Sends what you type to ${searchNames[s.search]} while you type. Never in private tabs" else "${searchNames[s.search]} has none",
        toggle = s.suggestions && hasSuggest, enabled = hasSuggest,
    ) { s.suggestions = !s.suggestions; a.updateLook() }
    val err = Engine.adBlockError
    SettingRow(
        "Ad blocker", if (err != null) "uBlock Origin could not start: $err" else "uBlock Origin, built in",
        toggle = s.adBlock && err == null, enabled = err == null,
    ) { if (err == null) { s.adBlock = !s.adBlock; Engine.setAdBlock(s.adBlock); a.updateLook() } }
    SettingRow("Tracking protection", "Strict blocks more. Standard is for sites that break", protectionNames[s.protection.coerceIn(0, 1)]) {
        a.dialog = Dlg.Pick("Tracking protection", protectionNames, s.protection) { s.protection = it; Engine.applyProtection(s); a.updateLook() }
    }
    SubLabel("Android asks once about notifications: downloads use them.", Modifier.padding(start = 14.dp, top = 10.dp), 14)
    Buttons {
        HButton({ a.askNotificationsOnce(); next() }, label = "Next", kind = Kind.Primary)
    }
}

@Composable
private fun LookPicker(a: MainActivity, locked: Boolean, first: FocusRequester? = null) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val s = a.prefs
    val p = LocalPal.current
    SectionTitle("Theme")
    themeNames.forEachIndexed { n, t ->
        SettingRow(t, themeSubs[n], if (s.themeIndex == n) "Selected" else null, enabled = !locked, focusRequester = if (n == 0) first else null) {
            if (!locked) { s.themeIndex = n; a.updateLook() }
        }
    }
    SectionTitle("Accent colour")
    accentColors.chunked(5).forEachIndexed { r, row ->
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEachIndexed { c, color ->
                val n = r * 5 + c
                FocusBox({ if (!locked) { s.accent = n; a.updateLook() } }, Modifier, CircleShape) {
                    Box(Modifier.padding(6.dp).size(44.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                        if (s.accent == n) T("✓", size = 20, color = p.onAccent, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun HearthStep(a: MainActivity, first: FocusRequester, next: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val s = a.prefs
    StepText("Hearth is on this device", "Wildfire can look and work like Hearth. All of this is optional, and can be changed later in Settings.")
    val found = HearthTheme.status == HearthTheme.Status.FOUND
    SettingRow(
        "Match Hearth", if (found) "Hearth's theme and accent colour" else "Needs Hearth 0.2.0 or newer",
        toggle = s.matchHearth, focusRequester = first,
    ) { s.matchHearth = !s.matchHearth; a.updateLook() }
    SettingRow("Hearth's buttons", "The same confirm button and layout as Hearth", toggle = s.hearthLayout) { s.hearthLayout = !s.hearthLayout; a.updateLook() }
    if (!(s.matchHearth && found)) LookPicker(a, false)
    Buttons { HButton(next, label = "Next", kind = Kind.Primary) }
}

@Composable
private fun LookStep(a: MainActivity, first: FocusRequester, next: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    StepText("Make it yours", "Pick a theme and an accent colour. Everything else is in Settings, whenever you want it.")
    LookPicker(a, false, first)
    Buttons {
        HButton(next, label = "Next", kind = Kind.Primary)
        HButton(next, label = "Skip")
    }
}

@Composable
private fun Links(a: MainActivity, first: FocusRequester, next: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    StepText("Open links in Wildfire?", "Optional. Each of these can wait: they are in Settings too.")
    SettingRow(
        "Make Wildfire the default browser", "Links from other apps open here. Android asks", if (a.isDefaultBrowser()) "Default" else "Not yet", focusRequester = first,
    ) { a.askDefaultBrowser() }
    SettingRow(
        "Notification access for the quick menu", "Shows your notifications in the quick menu (Select), as Hearth does",
        if (Notifs.hasAccess(a)) "Allowed" else "Not allowed",
    ) { a.startSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    if (!a.hasEmber()) SettingRow(
        "Get Ember", "The controller keyboard in the same design. Its page opens after the setup",
        if (a.emberAfterSetup) "After the setup" else null,
    ) { a.emberAfterSetup = !a.emberAfterSetup; a.settingsVersion++ }
    Buttons {
        HButton(next, label = "Next", kind = Kind.Primary)
        HButton(next, label = "Skip for now")
    }
}

@Composable
private fun Done(a: MainActivity, first: FocusRequester, go: (Int) -> Unit) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val s = a.prefs
    StepText("Ready to browse", "Anything marked Later is in Settings whenever you want it. Press a row to change it now.")
    SettingRow("Buttons", if (s.hearthLayout) "From Hearth" else "Learn the confirm button is in Settings › Controls", if (a.look.confirmRight) "Swapped" else "Standard") { go(0) }
    SettingRow("Search", if (s.suggestions) "With suggestions" else "Without suggestions", searchNames[s.search.coerceIn(0, searchNames.lastIndex)]) { go(1) }
    SettingRow("Ad blocker", "uBlock Origin", if (s.adBlock) "On" else "Off") { go(1) }
    if (HearthTheme.installed) SettingRow("Hearth", "Look and buttons", if (s.matchHearth || s.hearthLayout) "Linked" else "Not linked") { go(2) }
    else SettingRow("Look", accentNames[s.accent.coerceIn(0, accentNames.lastIndex)], themeNames[s.themeIndex.coerceIn(0, themeNames.lastIndex)]) { go(2) }
    SettingRow("Default browser", null, if (a.isDefaultBrowser()) "Done" else "Later") { go(3) }
    SettingRow("Quick menu notifications", null, if (Notifs.hasAccess(a)) "Done" else "Later") { go(3) }
    Buttons { HButton({ a.finishSetup() }, label = "Start browsing", kind = Kind.Primary, focusRequester = first) }
}

/** Android 13 and newer ask for notifications; downloads show their progress in one. */
fun MainActivity.askNotificationsOnce() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 11)
    }
}
