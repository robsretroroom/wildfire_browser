package app.hearth.wildfire

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import app.hearth.wildfire.firelight.*
import app.hearth.wildfire.firelight.wildfire.LocalFire
import kotlin.math.min
import kotlin.math.sin

// ---- the splash after the setup ----

/** Slows down towards its end. */
private fun ease(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

/**
 * Plays once after the setup, in the kit's frame and timing: the two pines grow out of the ground one after the other, a spark lights
 * between them, the flame opens, three sparks fly off and the name appears; then everything fades into the start page. Any button or a tap skips it.
 */
@Composable
fun SetupSplash(a: MainActivity) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(100f, tween(FireSplashSpec.TOTAL_MS, easing = LinearEasing)); a.endSplash() }
    // one sound for all of it: the pines, the flame and the sparks are timed in it
    LaunchedEffect(Unit) { FireSounds.play(FireSound.SplashWildfire) }
    SplashView(clock.value, Modifier.pointerInput(Unit) { detectTapGestures { a.skipSplash() } })
}

/** The splash at time [t], from 0 to 100. The shapes are the kit's, the times the ones its sound has. */
@Composable
fun SplashView(t: Float, modifier: Modifier = Modifier) {
    val fire = LocalFire.current
    FireSplashFrame("Wildfire", fire, t, modifier) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 48f, size.width / 48f, pivot = Offset.Zero) {
                // the flame between the pines; it flickers a little once it burns
                val open = ease(fireSeg(t, 30f, 45f))
                val alpha = fireSeg(t, 30f, 31.5f)
                val wide = if (alpha > 0f) 0.3f + 0.7f * open else 0f
                val high = open * (if (t > 45f) 1f + 0.025f * sin(t * 2.2f) else 1f)
                // the gap round it is a real hole in the pines and grows with it
                val pines = if (wide <= 0f || high <= 0f) firePines else Path.combine(
                    PathOperation.Difference, firePines,
                    Path().apply {
                        addPath(firePinesGap)
                        transform(Matrix().apply { translate(24f, FIRE_PINES_FOOT); scale(wide, high); translate(-24f, -FIRE_PINES_FOOT) })
                    },
                )
                // each pine grows from the foot of its trunk; [from] to [to] is its half of the picture
                fun pine(share: Float, x: Float, from: Float, to: Float) {
                    if (share <= 0f) return
                    withTransform({ scale(share, share, pivot = Offset(x, 43.18f)); clipRect(from, 0f, to, 48f) }) {
                        drawPath(pines, fire.mark, alpha = min(1f, share * 3f))
                    }
                }
                pine(ease(fireSeg(t, 2f, 11f)), 10.4f, 0f, 24f)
                pine(ease(fireSeg(t, 10f, 19f)), 37.6f, 24f, 48f)
                if (alpha > 0f && high > 0f) withTransform({ translate(0f, 5.6f); scale(1.05f * wide, 1.05f * high, pivot = Offset(24f, 37f)) }) {
                    drawPath(fireFlame, fire.mark, alpha = alpha)
                }
                val spark = fireSeg(t, 25f, 27f) * (1f - fireSeg(t, 31f, 34f))
                if (spark > 0f) drawCircle(fire.mark, 1.4f, Offset(24f, 41.4f), alpha = spark)
                fun ember(from: Float, x: Float, y: Float, radius: Float) {
                    val e = ease(fireSeg(t, from, from + 8f))
                    if (e > 0f) drawCircle(fire.markDim, radius, Offset(25.5f + (x - 25.5f) * e, 23f + (y - 23f) * e), alpha = e)
                }
                ember(44f, 26.6f, 11.8f, 1.7f)
                ember(47f, 21.4f, 16f, 1.1f)
                ember(50f, 23f, 6.4f, 1.1f)
            }
        }
    }
}

// ---- the setup ----

private enum class SetupStep(val label: String) { WELCOME("Welcome"), SEARCH("Search"), HEARTH("Hearth"), LINKS("Links"), DONE("Done") }

/** Ember, the controller keyboard, or another keyboard of the family, is installed. */
private fun MainActivity.hasEmber(): Boolean = listOf("app.hearth.ember", "app.hearth.ember.debug", "app.hearth.ember.firelight").any {
    runCatching { packageManager.getPackageInfo(it, 0) }.isSuccess
}

private fun MainActivity.isDefaultBrowser(): Boolean =
    runCatching { getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_BROWSER) == true }.getOrDefault(false)

/** The choices of a step scroll under its words. They reach a little past the words at both sides, so a card can grow and glow there. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Choices(list: ScrollState, content: @Composable () -> Unit) {
    Column(
        Modifier.weight(1f, fill = false).layout { m, c ->
            val more = FireSpec.EDGE.roundToPx()
            val p = m.measure(c.copy(minWidth = 0, maxWidth = c.maxWidth + 2 * more))
            layout(c.maxWidth, p.height) { p.place(-more, 0) }
        }.fireListFade(list).verticalScroll(list).padding(horizontal = FireSpec.EDGE),
    ) { content() }
}

/**
 * The first-time setup in the kit's frame, as in Hearth: on a wide screen a glass panel at the left with the logo, whose fire grows with
 * each step, and the steps as embers; the step itself on the right. Everything here can be changed later in Settings.
 * [phoneStatus] is the clock and battery of a phone: the pictures pass fixed ones.
 */
@Composable
fun SetupScreen(a: MainActivity, phoneStatus: @Composable () -> Unit = { PhoneStatus() }) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val fire = LocalFire.current
    val compact = LocalCompact.current
    val touch = compact && !LocalController.current
    val steps = SetupStep.entries
    val i = a.prefs.setupStep.coerceIn(0, steps.lastIndex)
    val step = steps[i]
    fun go(n: Int) { a.prefs.setupStep = n.coerceIn(0, steps.lastIndex); a.settingsVersion++ }
    a.setupBack = { if (i > 0) { Sounds.back(); go(i - 1) } }
    val rows = remember(i) { SettingRows(FocusRequester(), ScrollState(0)) }
    LaunchedEffect(i) { rows.first.startHere() }
    val flame by animateFloatAsState(fireSetupFlame(i, steps.size), tween(if (LocalAnim.current) 500 else 0), label = "setupFlame")
    val trap = rememberTrap(hold = true) { a.dialog == null && a.setup }
    val hints = if (touch) emptyList() else fireHints(
        a.dialogHints ?: ((if (rows.works) listOf("A" to "Select") else emptyList()) + (if (i > 0) listOf("B" to "Back") else emptyList())),
    )
    FireBackdrop(fire, Modifier.then(trap).solid()) {
        Column(Modifier.fillMaxSize()) {
            if (compact) phoneStatus()
            CompositionLocalProvider(LocalFireBand provides false, LocalSettingRows provides rows, LocalFocusAir provides LIST_AIR) {
                // a phone used by touch has no hints: the kit's empty bar lies below the screen's edge
                Box(Modifier.weight(1f).then(if (touch) Modifier.reachBelow() else Modifier)) {
                    FireSetupFrame(
                        FireApp.Wildfire, fire, steps.map { if (it == SetupStep.HEARTH && !HearthTheme.installed) "Look" else it.label }, i, title(step), text = text(step), compact = compact, flame = flame, hints = hints,
                        content = {
                            key(i) {
                                Choices(rows.list) {
                                    when (step) {
                                        SetupStep.WELCOME -> Welcome(a)
                                        SetupStep.SEARCH -> Search(a)
                                        SetupStep.HEARTH -> if (HearthTheme.installed) HearthStep(a) else LookPicker(a, true)
                                        SetupStep.LINKS -> Links(a)
                                        SetupStep.DONE -> Done(a) { n -> go(n) }
                                    }
                                }
                            }
                        },
                        buttons = {
                            // from the second step on, as B does
                            if (i > 0) {
                                val back = rememberFocusItem({ a.setupBack?.invoke() }, onFocus = { rows.works = true })
                                FireButton("Back", fire, back.focused, back.modifier, animate = LocalAnim.current)
                            }
                            // one button that stays and only changes its words; a step that can be left out says "Skip" until its tasks are done
                            val word = when (step) {
                                SetupStep.DONE -> "Start browsing"
                                SetupStep.LINKS -> fireSetupNext(true, a.isDefaultBrowser() && Notifs.hasAccess(a))
                                else -> "Next"
                            }
                            val next = rememberFocusItem(
                                {
                                    if (step == SetupStep.SEARCH) a.askNotificationsOnce()
                                    if (step == SetupStep.DONE) a.finishSetup() else go(i + 1)
                                },
                                if (step == SetupStep.DONE) rows.first else null, onFocus = { rows.works = true },
                            )
                            FireButton(
                                word, fire, next.focused, next.modifier, style = if (word == "Skip") FireButtonStyle.Glass else FireButtonStyle.Primary,
                                animate = LocalAnim.current,
                            )
                        },
                    )
                }
            }
        }
    }
}

private fun title(step: SetupStep) = when (step) {
    SetupStep.WELCOME -> "Welcome to Wildfire"
    SetupStep.SEARCH -> "Search and privacy"
    SetupStep.HEARTH -> if (HearthTheme.installed) "Hearth is on this device" else "Make it yours"
    SetupStep.LINKS -> "Open links in Wildfire?"
    SetupStep.DONE -> "Ready to browse"
}

private fun text(step: SetupStep) = when (step) {
    SetupStep.WELCOME -> "A browser for your controller, on Firefox's engine. A few short steps, all changeable later in Settings."
    SetupStep.SEARCH -> "Where searches go, and what Wildfire blocks. Ads and trackers are blocked from the start."
    SetupStep.HEARTH -> if (HearthTheme.installed) "Wildfire can look and work like Hearth. All of this is optional, and can be changed later in Settings."
    else "Pick a theme and an accent colour. Everything else is in Settings, whenever you want it."
    SetupStep.LINKS -> "Optional. Each of these can wait: they are in Settings too."
    SetupStep.DONE -> "Anything marked Later is in Settings whenever you want it. Press a row to change it now."
}

@Composable
private fun Welcome(a: MainActivity) {
    val s = a.prefs
    Setting(
        "Button layout", "Which button confirms. With B, as on Nintendo, X and Y swap too",
        value = buttonLayoutNames[if (a.look.confirmRight) 1 else 0], opens = true, first = true,
    ) {
        a.dialog = Dlg.Pick("Button layout", buttonLayoutNames, if (a.look.confirmRight) 1 else 0) {
            s.confirmRight = it == 1; s.hearthLayout = false; a.updateLook()
        }
    }
    val hearth = HearthTheme.installed
    Setting("Learn the confirm button", "Press the button that should confirm and Wildfire sets the layout", opens = true, last = !hearth) { a.dialog = Dlg.LearnConfirm }
    if (hearth) Setting("Hearth is on this device", "Wildfire can look and work like it, in step 3", value = "Found", ember = true, acts = false, last = true)
}

@Composable
private fun Search(a: MainActivity) {
    val s = a.prefs
    val engine = searchNames[s.search.coerceIn(0, searchNames.lastIndex)]
    Setting("Search engine", "Used when what you type is not an address", value = engine, opens = true, first = true) {
        a.dialog = Dlg.Pick("Search engine", searchNames, s.search) { s.search = it; a.updateLook() }
    }
    val hasSuggest = suggestUrls.getOrNull(s.search) != null
    Setting(
        "Search suggestions", "Sends what you type to $engine while you type. Never in private tabs",
        on = s.suggestions && hasSuggest, locked = if (hasSuggest) null else "$engine has none",
    ) { s.suggestions = !s.suggestions; a.updateLook() }
    // never the text of the error itself
    val failed = Engine.adBlockError != null
    Setting("Ad blocker", "uBlock Origin, built in", on = s.adBlock && !failed, locked = if (failed) "uBlock Origin could not start" else null) {
        s.adBlock = !s.adBlock; Engine.setAdBlock(s.adBlock); a.updateLook()
    }
    Setting("Tracking protection", "Strict blocks more. Standard is for sites that break", value = protectionNames[s.protection.coerceIn(0, 1)], opens = true, last = true) {
        a.dialog = Dlg.Pick("Tracking protection", protectionNames, s.protection) { s.protection = it; Engine.applyProtection(s); a.updateLook() }
    }
    SettingNote("Android asks once about notifications: downloads use them.")
}

/** [first]: its first theme is where the step starts. */
@Composable
private fun LookPicker(a: MainActivity, first: Boolean) {
    val s = a.prefs
    Group("Theme")
    themeNames.forEachIndexed { n, t -> Setting(t, themeSubs[n], ember = s.themeIndex == n, first = first && n == 0) { s.themeIndex = n; a.updateLook() } }
    Group("Accent colour" + (accentNames.getOrNull(s.accent)?.let { "  \u00B7  $it" } ?: ""))
    Swatches(s.accent, false) { s.accent = it; a.updateLook() }
}

@Composable
private fun HearthStep(a: MainActivity) {
    val s = a.prefs
    val found = HearthTheme.status == HearthTheme.Status.FOUND
    Setting("Match Hearth", if (found) "Hearth's theme and accent colour" else "Needs Hearth 0.2.0 or newer", on = s.matchHearth, first = true) {
        s.matchHearth = !s.matchHearth; a.updateLook()
    }
    val own = !(s.matchHearth && found)
    Setting("Use Hearth's button layout", "The same button confirms as in Hearth", on = s.hearthLayout, last = !own) { s.hearthLayout = !s.hearthLayout; a.updateLook() }
    if (own) LookPicker(a, false)
}

/** The step's two tasks, a coal until they are done, and Ember beside them. Two cards in a row, one on an upright phone. */
@Composable
private fun Links(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val rows = LocalSettingRows.current
    val browser = a.isDefaultBrowser()
    val notes = Notifs.hasAccess(a)
    val cards = buildList<@Composable (Modifier) -> Unit> {
        add { m -> Option("Default browser", if (browser) "Links from other apps open here" else "Links from other apps open here. Android asks", m, rows.first, FireSetupTask(browser, !browser)) { a.askDefaultBrowser() } }
        add { m ->
            Option("Notification access", "Shows your notifications in the quick menu, as Hearth does", m, null, FireSetupTask(notes, !notes && browser)) {
                a.startSafe(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        if (!a.hasEmber()) add { m ->
            Option("Get Ember", if (a.emberAfterSetup) "Its page opens after the setup. Press to undo" else "The controller keyboard in the same design", m, null, null) {
                a.emberAfterSetup = !a.emberAfterSetup; a.settingsVersion++
            }
        }
    }
    val each = if (LocalCompact.current) 1 else 2
    Column(Modifier.padding(vertical = FireSpec.EDGE), verticalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
        cards.chunked(each).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                line.forEach { it(Modifier.weight(1f)) }
                if (line.size < each) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Option(title: String, sub: String, modifier: Modifier, focusRequester: FocusRequester?, task: FireSetupTask?, onClick: () -> Unit) {
    val rows = LocalSettingRows.current
    val item = rememberFocusItem(onClick, focusRequester, onFocus = { rows.works = true })
    FireOptionCard(title, sub, LocalFire.current, item.focused, modifier.fillMaxWidth().then(item.modifier), LocalAnim.current, task)
}

@Composable
private fun Done(a: MainActivity, go: (Int) -> Unit) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    @Composable fun task(title: String, sub: String, done: Boolean, last: Boolean = false) =
        Setting(title, sub, value = if (done) "Done" else "Later", ember = done, last = last) { go(3) }
    Setting("Buttons", if (s.hearthLayout) "From Hearth" else "Learn the confirm button is in Settings, Controls", value = buttonLayoutNames[if (a.look.confirmRight) 1 else 0]) { go(0) }
    Setting("Search", if (s.suggestions) "With suggestions" else "Without suggestions", value = searchNames[s.search.coerceIn(0, searchNames.lastIndex)]) { go(1) }
    Setting("Ad blocker", "uBlock Origin", value = if (s.adBlock) "On" else "Off") { go(1) }
    if (HearthTheme.installed) Setting("Hearth", "Look and buttons", value = if (s.matchHearth || s.hearthLayout) "Linked" else "Not linked") { go(2) }
    else Setting("Look", accentNames[s.accent.coerceIn(0, accentNames.lastIndex)], value = themeNames[s.themeIndex.coerceIn(0, themeNames.lastIndex)]) { go(2) }
    task("Default browser", "Links from other apps open here", a.isDefaultBrowser())
    task("Notification access", "Your notifications in the quick menu", Notifs.hasAccess(a), last = true)
}

/** Android 13 and newer ask for notifications; downloads show their progress in one. */
fun MainActivity.askNotificationsOnce() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 11)
    }
}
