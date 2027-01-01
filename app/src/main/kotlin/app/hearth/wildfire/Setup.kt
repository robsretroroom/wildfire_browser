package app.hearth.wildfire

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalConfiguration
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

/** The setup's steps in their order. Where it is, is saved by the step, as "Look" comes and goes with Match Hearth. */
enum class SetupStep(val label: String) { WELCOME("Welcome"), SEARCH("Search"), EXTRAS("Extras"), LOOK("Look"), DONE("Done") }

/** Hearth sets the theme and the accent: it is there, and Match Hearth is on. */
private fun hearthLook(s: Prefs) = s.matchHearth && HearthTheme.status == HearthTheme.Status.FOUND

private fun hearthButtons(s: Prefs) = s.hearthLayout && HearthTheme.status == HearthTheme.Status.FOUND

/** Without a controller, on a narrow screen, there is no button to press. */
@Composable
private fun canLearn() = LocalController.current || !LocalCompact.current

/** A phone held upright; not a 4:3 or square screen, which is narrow too. */
@Composable
internal fun heldUpright() = LocalCompact.current && LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }

const val EMBER_PAGE = "https://github.com/robsretroroom/ember_keyboard/releases"

/** Ember, the controller keyboard, or another keyboard of the family, is installed. */
fun MainActivity.hasEmber(): Boolean = listOf("app.hearth.ember", "app.hearth.ember.debug", "app.hearth.ember.firelight").any {
    runCatching { packageManager.getPackageInfo(it, 0) }.isSuccess
}

/** The choices of a step scroll under its words. They reach a little past the words at both sides, so a card can grow and glow there. */
@Composable
private fun ColumnScope.Choices(list: ScrollState, content: @Composable () -> Unit) {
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
 * each step, and the steps as embers; the step itself on the right. Held upright both stand at the top. Below stands one large row of buttons, and no hints. Everything here can be changed later in Settings.
 * [phoneStatus] is the clock and battery of a phone held upright: the pictures pass fixed ones.
 */
@Composable
fun SetupScreen(a: MainActivity, phoneStatus: @Composable () -> Unit = { PhoneStatus() }) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val fire = LocalFire.current
    val compact = LocalCompact.current
    val upright = heldUpright()
    // 4:3: narrow and not high either. Look goes without its line there, so all accent colours are in view
    val low = compact && !upright
    val steps = SetupStep.entries.filter { it != SetupStep.LOOK || !hearthLook(a.prefs) }
    val step = steps.first { it.ordinal >= a.prefs.setupStep || it == SetupStep.DONE }
    val i = steps.indexOf(step)
    fun go(to: SetupStep) { a.prefs.setupStep = to.ordinal; a.settingsVersion++ }
    a.setupBack = { if (i > 0) { Sounds.back(); go(steps[i - 1]) } }
    val rows = remember(step) { SettingRows(FocusRequester(), ScrollState(0)) }
    // Hearth may answer a moment after the first step is there: its rows come first then
    LaunchedEffect(step, HearthTheme.installed) { rows.first.startHere() }
    // a phone without Hearth has nothing to set on the first step
    val bare = step == SetupStep.WELCOME && !HearthTheme.installed && !canLearn()
    val trap = rememberTrap(hold = true) { a.dialog == null && a.setup }
    // while a controller is in use, "Back" shows the key that goes back
    val key = if (LocalController.current) LocalLook.current.backLetter else null
    FireBackdrop(fire, Modifier.then(trap).solid()) {
        // Android's own bar at the bottom is hidden in Wildfire; where Android shows it all the same, as in a split screen, the buttons stand above it
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
            // 4:3 and square screens show no time here: the step gets the room
            if (upright) phoneStatus()
            CompositionLocalProvider(LocalSettingRows provides rows) {
                Box(Modifier.weight(1f)) {
                    FireSetupFrame(
                        FireApp.Wildfire, fire, steps.map { it.label }, i, title(step), compact = compact, upright = upright, text = text(step).takeUnless { low && step == SetupStep.LOOK }, animate = LocalAnim.current,
                        content = {
                            key(step) {
                                when (step) {
                                    // rows in one box, which scrolls itself, so the title stays
                                    SetupStep.WELCOME -> if (HearthTheme.installed) HearthRows(a) else Choices(rows.list) { Welcome(a) }
                                    SetupStep.SEARCH -> Choices(rows.list) { Search(a) }
                                    SetupStep.EXTRAS -> Choices(rows.list) { Extras(a) }
                                    SetupStep.LOOK -> Choices(rows.list) { LookPicker(a) }
                                    SetupStep.DONE -> Done(a, SetupStep.LOOK in steps) { go(it) }
                                }
                            }
                        },
                        buttons = {
                            // from the second step on, as B does
                            if (i > 0) {
                                val back = rememberFocusItem({ a.setupBack?.invoke() })
                                FireWideButton("Back", fire, back.focused, back.modifier, key = key, animate = LocalAnim.current)
                            }
                            // one button that stays and only changes its words; a step that can be left out says "Skip" until its tasks are done
                            val word = when (step) {
                                SetupStep.DONE -> "Start browsing"
                                SetupStep.EXTRAS -> fireSetupNext(true, a.setupTasks().all { it.done })
                                else -> "Next"
                            }
                            val next = rememberFocusItem(
                                {
                                    if (step == SetupStep.DONE) a.finishSetup() else go(steps[i + 1])
                                },
                                if (step == SetupStep.DONE || bare) rows.first else null,
                            )
                            FireWideButton(word, fire, next.focused, next.modifier, main = word != "Skip", animate = LocalAnim.current)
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
    SetupStep.EXTRAS -> "A few extras"
    SetupStep.LOOK -> "Make it yours"
    SetupStep.DONE -> "Ready to browse"
}

private fun text(step: SetupStep) = when (step) {
    SetupStep.WELCOME -> "A browser for your controller, on Firefox's engine. A few short steps, all changeable later in Settings."
    SetupStep.SEARCH -> "Where searches go, and what Wildfire blocks. Ads and trackers are blocked from the start."
    SetupStep.EXTRAS -> "All optional. You find them in Settings too."
    SetupStep.LOOK -> "You find both in Settings too."
    SetupStep.DONE -> "Anything marked Later is in Settings whenever you want it. Press a row to change it now."
}

/** The button that confirms is a card of its own where Hearth is not on the device. */
@Composable
private fun Welcome(a: MainActivity) {
    if (canLearn()) Cards(listOf { m -> Option(FireHearthWords.CONFIRM, confirmSays(a), m, LocalSettingRows.current.first, null) { a.dialog = Dlg.LearnConfirm } })
}

private fun confirmSays(a: MainActivity): String = if (a.prefs.letterPrint.isEmpty()) FireHearthWords.CONFIRM_SUB else FireHearthWords.confirmSet(a.look.confirmLetter)

/** Everything about Hearth, when it is on this device, and the button that confirms, unless Hearth sets it: the kit's rows in one box, with the words every app has. */
@Composable
private fun ColumnScope.HearthRows(a: MainActivity) {
    val s = a.prefs
    val list = LocalSettingRows.current.list
    val learn = canLearn() && !hearthButtons(s)
    // Hearth sets the button but does not know its letter: only that is asked
    val letter = canLearn() && hearthButtons(s) && s.hearthLetter.isEmpty()
    val old = HearthTheme.status != HearthTheme.Status.FOUND
    FireSetupRows(LocalFire.current, Modifier.weight(1f, fill = false), list) {
        Setting(FireHearthWords.MATCH, if (old) "Needs Hearth 0.2.0 or newer" else FireHearthWords.matchSub(), on = s.matchHearth, first = true) { s.matchHearth = !s.matchHearth; a.updateLook() }
        Setting(FireHearthWords.LAYOUT, FireHearthWords.LAYOUT_SUB, on = s.hearthLayout, last = !learn && !letter) { s.hearthLayout = !s.hearthLayout; a.updateLook() }
        if (learn) Setting(FireHearthWords.CONFIRM, confirmSays(a), opens = true, last = true) { a.dialog = Dlg.LearnConfirm }
        if (letter) Setting(
            "Letter on the button", "The one printed on the button that confirms", value = if (s.letterPrint.isEmpty()) "Not set" else a.look.confirmLetter, opens = true, last = true,
        ) { a.askLetter() }
    }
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
        "Search suggestions", "Sends what you type to $engine",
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
}

/** The theme in one row and without a heading (the line above names it), so all accent colours are in view without scrolling. The step starts on the current theme. */
@Composable
private fun LookPicker(a: MainActivity) {
    val s = a.prefs
    BoxWithConstraints {
        if (maxWidth >= THEME_ROW_FROM) ThemeRow(s.themeIndex) { s.themeIndex = it; a.updateLook() }
        else Setting("Theme", value = themeNames[s.themeIndex.coerceIn(0, themeNames.lastIndex)], opens = true, first = true) {
            a.dialog = Dlg.Pick("Theme", themeNames, s.themeIndex, themeSubs) { s.themeIndex = it; a.updateLook() }
        }
    }
    AccentColours(s.accent, false, most = 6, edge = true) { s.accent = it; a.updateLook() }
}

/** The four themes fit side by side from this width on. */
private val THEME_ROW_FROM = 400.dp

/** All themes side by side, as in Hearth's setup, beginning in line with the step's title and text. */
@Composable
private fun ThemeRow(chosen: Int, onChoose: (Int) -> Unit) {
    val fire = LocalFire.current
    val rows = LocalSettingRows.current
    Row(Modifier.padding(vertical = 2.dp).fireGlass(fire, RoundedCornerShape(50)).padding(3.dp)) {
        themeNames.forEachIndexed { i, name ->
            FocusBox(
                { onChoose(i) }, Modifier.height(40.dp), RoundedCornerShape(50), Color.Transparent, if (i == chosen) rows.first else null,
                contentAlignment = Alignment.Center,
                restLook = if (i == chosen) Modifier.background(fire.text.copy(alpha = 0.14f), RoundedCornerShape(50)) else Modifier,
            ) {
                T(name, Modifier.padding(horizontal = 16.dp), FireType.BODY, LocalPal.current.text, if (i == chosen) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** One thing the setup offers that only Android can allow. [todo] and [did] say what it is for, before and after. */
internal class SetupTask(val title: String, val todo: String, val did: String, val done: Boolean, val press: () -> Unit)

/** What can still be done, in its order. The step says what each is for, so no window comes first; only the notification access has one, with its two steps. */
internal fun MainActivity.setupTasks(): List<SetupTask> = listOfNotNull(
    SetupTask("Default browser", "Links from other apps open here. Android asks", "Links from other apps open here", allowed(Ask.BROWSER)) { askFor(Ask.BROWSER, window = false) },
    SetupTask("Notification access", "Shows your notifications in the quick menu, as Hearth does", "Your notifications are in the quick menu", Notifs.hasAccess(this)) { dialog = Dlg.Access },
    // before Android 13 nobody has to ask
    if (Build.VERSION.SDK_INT < 33) null
    else SetupTask(
        "Notifications", if (refused(Ask.NOTES)) "Not allowed. Allow in Android settings" else "Show how far a download is. Android asks", "Downloads show how far they are", allowed(Ask.NOTES),
    ) { askFor(Ask.NOTES, window = false) },
)

/** The step's tasks, a coal until they are done, and Ember beside them. */
@Composable
private fun Extras(a: MainActivity) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val rows = LocalSettingRows.current
    val tasks = a.setupTasks()
    val next = tasks.firstOrNull { !it.done }
    Cards(buildList<@Composable (Modifier) -> Unit> {
        tasks.forEachIndexed { i, t ->
            add { m -> Option(t.title, if (t.done) t.did else t.todo, m, if (i == 0) rows.first else null, FireSetupTask(t.done, t === next)) { if (!t.done) t.press() } }
        }
        if (!a.hasEmber()) add { m ->
            Option("Get Ember", if (a.emberAfterSetup) "Its page opens after the setup. Press to undo" else "The controller keyboard in the same design", m, null, null) {
                a.emberAfterSetup = !a.emberAfterSetup; a.settingsVersion++
            }
        }
    })
}

/** Cards of a step: two in a row, 24 apart, one on a phone held upright; the rows stand 12 apart. A single one is as wide as it would be beside another. */
@Composable
private fun Cards(cards: List<@Composable (Modifier) -> Unit>) {
    val each = if (heldUpright()) 1 else 2
    Column(Modifier.padding(vertical = FireSpec.EDGE), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.chunked(each).forEach { line ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(FireSpec.GAP)) {
                line.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                if (line.size < each) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Option(title: String, sub: String, modifier: Modifier, focusRequester: FocusRequester?, task: FireSetupTask?, onClick: () -> Unit) {
    val item = rememberFocusItem(onClick, focusRequester)
    FireOptionCard(title, sub, LocalFire.current, item.focused, modifier.fillMaxWidth().then(item.modifier), LocalAnim.current, task)
}

/** How everything is set, each with an ember or a coal, in one box: what is missing first. Only one thing missing is a card above it. */
@Composable
private fun ColumnScope.Done(a: MainActivity, look: Boolean, go: (SetupStep) -> Unit) {
    a.settingsVersion // drawn again for what is not a setting itself: Android's permissions, the last answers
    val s = a.prefs
    val (done, open) = a.setupTasks().partition { it.done }
    @Composable fun task(t: SetupTask, last: Boolean = false) =
        Setting(t.title, if (t.done) t.did else t.todo, value = if (t.done) "Done" else "Later", ember = t.done, last = last) { if (!t.done) t.press() else go(SetupStep.EXTRAS) }
    if (open.size == 1) Cards(open.map { t -> { m -> Option(t.title, t.todo, m, null, FireSetupTask(done = false, next = true)) { t.press() } } })
    FireSetupRows(LocalFire.current, Modifier.weight(1f, fill = false), LocalSettingRows.current.list) {
        if (open.size > 1) open.forEach { task(it) }
        if (canLearn() || hearthButtons(s)) Setting("Buttons", if (hearthButtons(s)) "From Hearth" else "Which button confirms", value = a.look.letters.value, ember = true) { go(SetupStep.WELCOME) }
        Setting("Search", if (s.suggestions) "With suggestions" else "Without suggestions", value = searchNames[s.search.coerceIn(0, searchNames.lastIndex)], ember = true) { go(SetupStep.SEARCH) }
        Setting("Ad blocker", "uBlock Origin", value = if (s.adBlock) "On" else "Off", ember = s.adBlock) { go(SetupStep.SEARCH) }
        if (HearthTheme.installed) (s.matchHearth || s.hearthLayout).let { on -> Setting("Hearth", "Look and buttons", value = if (on) "Linked" else "Not linked", ember = on) { go(SetupStep.WELCOME) } }
        if (look) Setting("Look", accentNames[s.accent.coerceIn(0, accentNames.lastIndex)], value = themeNames[s.themeIndex.coerceIn(0, themeNames.lastIndex)], ember = true, last = done.isEmpty()) { go(SetupStep.LOOK) }
        done.forEach { task(it, last = it === done.last()) }
    }
}
