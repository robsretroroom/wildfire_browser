package app.hearth.wildfire

import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import app.hearth.wildfire.firelight.FireStill
import app.hearth.wildfire.firelight.FireTestStill
import org.junit.Rule

/** A handheld, a 4:3 one, a square one and a phone, as Android names them: the real app makes its own units. */
internal const val WIDE = "w830dp-h467dp-land-xhdpi"
internal const val FOUR_TO_THREE = "w622dp-h467dp-land-xhdpi"
internal const val SQUARE_SCREEN = "w467dp-h467dp-xhdpi"
internal const val UPRIGHT = "w411dp-h891dp-port-xhdpi"

/** For tests that use the real app as a player does: with the buttons of a controller, which have the focus, or with a finger. */
abstract class RealApp {
    @get:Rule(order = -1)
    val quick = QuickClock()

    @get:Rule(order = -1)
    val frames = FreshFrames()

    @get:Rule(order = 0)
    val register = object : org.junit.rules.TestWatcher() {
        override fun starting(description: org.junit.runner.Description) {
            val app = org.robolectric.RuntimeEnvironment.getApplication()
            org.robolectric.Shadows.shadowOf(app.packageManager).addActivityIfNotPresent(android.content.ComponentName(app, androidx.activity.ComponentActivity::class.java))
            FireStill.test = FireTestStill(null)
        }

        // "See-through menus" is off at first; where a test turns it on, its menus don't depend on when a still is taken
        override fun finished(description: org.junit.runner.Description) { FireStill.test = null }
    }

    @get:Rule(order = 1)
    val rule = createComposeRule()

    protected fun letRun(ms: Long) {
        rule.mainClock.autoAdvance = false
        repeat((ms / 16).toInt() + 1) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16)); rule.mainClock.advanceTimeBy(16) }
    }

    /** The real app, used with a [controller] or by touch. */
    protected fun inApp(controller: Boolean, intent: android.content.Intent? = null, set: (Prefs) -> Unit = {}, test: (MainActivity) -> Unit) {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        Prefs(app).also { it.animations = false; it.setupDone = true; it.tourDone = true; it.layoutMode = if (controller) 1 else 2 }.also(set)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().setInTouchMode(!controller)
        MainActivity.ownClock = false
        MainActivity.gamepad = true
        MainActivity.leaves = 0
        val c = org.robolectric.Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        try { letRun(300); test(c.get()) } finally {
            c.pause().stop().destroy()
            MainActivity.ownClock = true; MainActivity.gamepad = null
            Notifs.connected = false; Notifs.items = emptyList(); Notifs.media = null
        }
    }

    protected fun MainActivity.key(code: Int) {
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        steps += KeyEvent.keyCodeToString(code)
        inTime()
        letRun(0)
    }

    /** What is written on an item, or read out for its icon. */
    protected fun words(n: SemanticsNode): List<String> =
        (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).filter { it.isNotEmpty() }.ifEmpty { listOf("(only an icon)") }

    /** Everything on the screen, read straight from it: asking the rule waits each time until the app stands still. */
    protected fun nodes(a: MainActivity): List<SemanticsNode> {
        fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap { all(it) }
        return all((a.composeView as androidx.compose.ui.node.RootForTest).semanticsOwner.rootSemanticsNode)
    }

    protected fun items(a: MainActivity) = nodes(a).filter { SemanticsActions.OnClick in it.config }

    protected fun focused(a: MainActivity): SemanticsNode? = items(a).lastOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }

    /** Puts the focus on [n], as a step before a press: not a proof that a player gets there. */
    protected fun putFocus(n: SemanticsNode) { n.config.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke(); letRun(0) }

    private val began = System.nanoTime()
    /** What the test did, for the report when it takes too long. */
    protected val steps = mutableListOf<String>()
    private fun inTime() { val s = (System.nanoTime() - began) / 1_000_000_000; check(s < 100) { "too slow: ${steps.size} steps in $s s, the last: ${steps.takeLast(5)}" } }

    protected fun tap(a: MainActivity, n: SemanticsNode) = tap(a, n.boundsInWindow.center)

    protected fun tap(a: MainActivity, at: androidx.compose.ui.geometry.Offset) {
        val now = android.os.SystemClock.uptimeMillis()
        for (what in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            val e = android.view.MotionEvent.obtain(now, now, what, at.x, at.y, 0).also { it.source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
            a.dispatchTouchEvent(e); e.recycle()
            letRun(16)
        }
        letRun(100)
    }
}
