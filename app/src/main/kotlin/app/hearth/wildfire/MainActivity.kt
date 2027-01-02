package app.hearth.wildfire

import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.webkit.URLUtil
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.geometry.Offset
import app.hearth.wildfire.firelight.FireController
import app.hearth.wildfire.firelight.FireControllerMode
import app.hearth.wildfire.firelight.FireIcons
import app.hearth.wildfire.firelight.FireSound
import app.hearth.wildfire.firelight.FireSounds
import app.hearth.wildfire.firelight.fireControllerInUse
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController
import org.mozilla.geckoview.ScreenLength
import org.mozilla.geckoview.WebResponse
import org.mozilla.geckoview.MediaSession
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

enum class Overlay { NONE, TABS, MENU, SETTINGS }

private const val NO_DOWNLOAD = "The download could not start. Try again"

/** Nothing on the device can pick a file. */
private const val NO_PICKER = "No app here can pick files. Install a file manager"

/** Asked when the backup before an update could not be saved. */
internal const val NO_BACKUP = "The backup of your bookmarks and settings could not be saved. An update keeps them, so this is only for safety."

/** How long the hints stay after the cursor stopped, in milliseconds ([HINTS_CURSOR]). */
private const val HINTS_STAY = 2000L
/** So far, in units of the screen, one scrolls until the bars go or come back. */
private const val BARS_WAY = 28f
/** So long L2 or R2 is held before the page goes on zooming by itself. */
private const val HOLD_ZOOM = 450L

/**
 * Wildfire's one screen. The page fills it; the tab panel, quick menu and settings open over it, and dialogs over those.
 *
 * The controller: on a page the D-pad jumps from link to link (as Tab and Shift+Tab), the left stick moves a free cursor,
 * the right stick scrolls. In everything Wildfire draws itself, the D-pad and the left stick move the focus. See README.md.
 */
class MainActivity : ComponentActivity(), Browser.Events {
    companion object {
        /** Off only in the tests, which bring their own clock: Compose's real one would outlive a test and disturb the next ones. */
        internal var ownClock = true
        /** Only for the tests: stands in for the engine, which gets the made-up fingers. */
        internal var engineTouch: ((Tab, MotionEvent) -> Unit)? = null
        /** Only for the tests: answers in place of the engine whether the page uses a finger itself. */
        internal var touchAnswer: (((Boolean) -> Unit) -> Unit)? = null
        /** Only for the tests: whether a gamepad is connected, in place of what Android says. */
        internal var gamepad: Boolean? = null
        /** Only for the tests: how often Wildfire went to the back. */
        internal var leaves = 0
        var instance: MainActivity? = null
        /** What X removes: the focused bookmark, visit, download, tab or notification. */
        var removeFocused: (() -> Unit)? = null
        /** The focused item is a bar whose value left and right change: they go to it instead of moving the focus. */
        var sideways = false
    }

    lateinit var prefs: Prefs
    lateinit var browser: Browser

    var look by mutableStateOf(Look(palette(ThemeMode.DARK, 0), false))
    private var panel by mutableStateOf(Overlay.NONE)
    /** The panel over the page. Set to anything else, the quick menu goes at once; only [close] lets it slide out. */
    var overlay: Overlay
        get() = panel
        set(v) { if (panel == Overlay.MENU && v != Overlay.MENU) qamSlide.shut(); panel = v }
    /** Where the quick menu is on its way in and out (the kit's movement). */
    val qamSlide = app.hearth.wildfire.firelight.FireQuickSlide()
    /** The quick menu is on screen, also while it still slides out: until then the focus does not go back. */
    val menuUp: Boolean get() = panel == Overlay.MENU || !qamSlide.closed
    /** It is on its way: no button does anything, only Select or B turns it around. */
    val menuMoving: Boolean get() = menuUp && !(panel == Overlay.MENU && qamSlide.fullyOpen)
    private var dialogState by mutableStateOf<Dlg?>(null)
    /** What had the focus when a dialog opened: it gets it back when the dialog closes, as in Hearth. */
    private var focusBeforeDialog: androidx.compose.ui.focus.FocusRequester? = null
    var dialog: Dlg?
        get() = dialogState
        set(v) {
            if (v != null && dialogState == null) focusBeforeDialog = LastFocus.current
            if (v == null && dialogState != null) {
                val back = focusBeforeDialog
                focusBeforeDialog = null
                // asked at once, before the dialog leaves the screen, and once more when it has
                if (back != null) {
                    runCatching { back.requestFocus() }
                    Handler(Looper.getMainLooper()).postDelayed({ if (dialogState == null) runCatching { back.requestFocus() } }, 160)
                }
            }
            dialogState = v
        }
    var message by mutableStateOf<Message?>(null)
    private var messageUntil = 0L
    /** Bumped whenever a setting changes, so the screens draw the new values. */
    var settingsVersion by mutableIntStateOf(0)

    // settings
    var settingsPage by mutableIntStateOf(0)
    /** A page is open; otherwise Settings shows its cards. */
    var settingsDetail by mutableStateOf(false)
    /** An unseen place for the focus while one page is swapped for another; only then it can be reached. */
    val settingsPark = androidx.compose.ui.focus.FocusRequester()
    var settingsParked by mutableStateOf(false)

    // quick menu
    var qamTab by mutableStateOf(QamTab.PAGE)
    /** The tabs that are there now, in their order: L1, R1 and the round buttons go only through these. One that could do nothing is left out, one that is only empty stays. */
    val qamTabs: List<QamTab> get() = QamTab.entries.filter {
        when (it) {
            QamTab.PAGE -> browser.tab?.isStart == false
            QamTab.NOTIFICATIONS -> Notifs.hasAccess(this)
            else -> true
        }
    }
    var qamInRail = false
    var qamHints by mutableStateOf(listOf("A" to "Select", "B" to "Back"))
    var qamRail: (() -> Unit)? = null
    /** A slider being changed: B puts its old value back. */
    var sliderCancel: (() -> Unit)? = null
    var dialogScroll: ((Int) -> Unit)? = null
    var keepAwake = false

    // typing an address (Dlg.Address): what was typed, whether a suggestion has the focus instead of the field, and the keyboard
    var addressTyped by mutableStateOf("")
    var addressOnRow by mutableStateOf(false)
    var addressKeyboard: (() -> Unit)? = null

    /** The hints of the open dialog or window, for the hint bar under it; null while none is open. */
    var dialogHints by mutableStateOf<List<Pair<String, String>>?>(null)

    // tabs
    var tabsPrivate by mutableStateOf(false)
    var focusedTab: Tab? = null

    /** The folder open in Bookmarks, or null for the top. */
    var bookmarkFolder by mutableStateOf<String?>(null)
    /** The first-time setup is showing, then the logo animation after it. */
    var setup by mutableStateOf(false)
    var splash by mutableStateOf(false)
    var setupBack: (() -> Unit)? = null
    /** Open Ember's page once the setup is done. */
    var emberAfterSetup by mutableStateOf(false)

    var findOpen by mutableStateOf(false)
    /** The bars went while scrolling down a page. */
    var barsHidden: Boolean
        get() = barsAway
        set(v) { if (v != barsAway) { barsRule.fresh(); barsAway = v } }
    private var barsAway by mutableStateOf(false)
    /** The player hid the bars by holding R3. Until Wildfire closes, or R3 is held again. */
    var barsOff by mutableStateOf(false)
        private set
    /** The bars are not on the screen, for whatever reason. */
    val barsGone: Boolean get() = areBarsAway(barsAway, barsOff, overlay != Overlay.NONE || dialog != null || findOpen || touring || setup, FireController.inUse)
    /** How they go and come back, and where they and the page stand meanwhile. */
    val barsSlide = BarsSlide()
    private val barsRule = BarsRule(BARS_WAY)
    internal val finger by lazy { FingerWay(8 * resources.displayMetrics.density) }
    /** Wildfire itself presses on the page, for the cursor. */
    internal var ownTouch = false
    private var barsTab: Tab? = null
    private var pushedAt = 0L
    /** How many links further the D-pad went since the page came, or null when a finger or the cursor chose another place. */
    private var dpadLinks: Int? = 0
    /** Presses back in a row, when the last one was, and whether the D-pad chose the place last. */
    private var dpadBacks = 0
    private var dpadBackAt = 0L
    private var byDpad = false
    /** Something of Wildfire's is open over the page, and whether the bars go again once it is closed. */
    private var wasOpen = false
    private var barsAgain = false
    /** What the engine was told about the bars last. */
    internal var toldMost = 0; private set
    internal var toldClip = 0; private set
    private var toldView: GeckoView? = null
    private val scrollPace = ScrollPace()
    var compact = false

    // the tour
    var touring by mutableStateOf(false)
    val tourRects = mutableStateMapOf<String, Rect>()
    var tourBack: (() -> Unit)? = null

    var pip by mutableStateOf(false)

    // the cursor, in the page's pixels
    var geckoView: GeckoView? = null
    var cursorX by mutableFloatStateOf(200f)
    var cursorY by mutableFloatStateOf(200f)
    var cursorVisible by mutableStateOf(false)
    /** A controller is in use, by the kit's rule and the setting "Controller": a narrow screen shows the hints then, else touch buttons. A touch changes nothing. */
    val controller: Boolean get() = fireControllerInUse(FireControllerMode.entries.getOrElse(prefs.layoutMode) { FireControllerMode.Auto })
    /** The last input was a finger, not a controller: for words that name what to press. */
    var touched by mutableStateOf(false)
    /** A finger presses right now. A finger on a hint counts as the hint's button. */
    val byFinger: Boolean get() = touched && !pressing
    private var pressing = false
    private var cursorIdleSince = 0L
    /** With [HINTS_CURSOR]: the cursor moves, or moved a moment ago, or is on the hints themselves, so they show over the page. */
    var hintsUp by mutableStateOf(false)
    /** How high the hints are that lie over the page right now, in pixels; 0 while there are none. */
    var hintsOver by mutableFloatStateOf(0f)
    private var touchDown = 0L

    // what the sticks and held buttons are doing right now
    private var lx = 0f; private var ly = 0f; private var rx = 0f; private var ry = 0f
    private var shoulderHeld = 0
    private var l2Down = false; private var r2Down = false
    private val dpadHeld = mutableSetOf<Int>()
    private val hatX = HeldDirection(); private val hatY = HeldDirection()
    /** A stick whose tilt was ended by [releasePad]: it counts again once it has been back in the middle. */
    private var skipLeft = false; private var skipRight = false
    private var stickDir = 0
    private var stickNext = 0L

    // held buttons: A held is a long press, X held is find in page, Select held takes the controller back from a page
    private val handler = Handler(Looper.getMainLooper())
    /** Its own timers: letting go of a held button clears [handler]'s. */
    private val menuHandler = Handler(Looper.getMainLooper())
    private var heldFired = false
    private var heldCode = 0
    private var padSuspended = false

    private val themeListener: () -> Unit = { updateLook() }

    private var pendingPermissions: GeckoSession.PermissionDelegate.Callback? = null
    internal val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val cb = pendingPermissions
        pendingPermissions = null
        settingsVersion++
        if (result.isNotEmpty() && result.values.all { it }) cb?.grant() else cb?.reject()
    }
    private var pendingFiles: ((List<Uri>?) -> Unit)? = null
    private val pickFiles = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        pendingFiles?.invoke(uris); pendingFiles = null
    }
    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingFiles?.invoke(uri?.let { listOf(it) }); pendingFiles = null
    }
    private val exportTo = registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.openOutputStream(uri)?.use { it.write(bookmarksHtml(prefs.bookmarks).toByteArray()) } }
            .onSuccess { toast("${prefs.bookmarks.size} bookmarks exported", ok = true) }.onFailure { failed("The bookmarks could not be saved there. Pick another folder", it) }
    }
    private val importFrom = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val found = runCatching { contentResolver.openInputStream(uri)?.use { parseBookmarksHtml(it.readBytes().toString(Charsets.UTF_8)) } }.getOrNull()
        if (found.isNullOrEmpty()) { toast("No bookmarks in that file. Pick another one", ok = false); return@registerForActivityResult }
        val have = prefs.bookmarks
        val add = found.filter { f -> have.none { it.url == f.url && it.folder == f.folder } }.distinctBy { it.url + "\t" + it.folder }
        prefs.bookmarks = have + add
        settingsVersion++
        if (add.isEmpty()) toast("All of them were already there") else toast("${add.size} bookmarks imported", ok = true)
    }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Crash.install(this)
        instance = this
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        hideSystemBars()
        prefs = Prefs(this)
        Sounds.init(this)
        Sounds.apply(prefs)
        History.load(this)
        Downloads.load(this, prefs)
        Downloads.onDone = { finished++ }
        Downloads.onFailed = { failedOne = true }
        Updater.onNews = { instance?.chime() }
        look = resolveLook(prefs)
        startScreen()
        updateController()
        touched = !controller
        browser = Browser(this, prefs, this)
        browser.restore()
        intent?.dataString?.let { if (it.startsWith("http")) { val t = browser.open(it, private = false); if (savedInstanceState == null && fromAnotherApp(intent)) guest = t } }
        HearthTheme.addListener(themeListener)
        if (!prefs.setupDone) setup = true else if (!prefs.tourDone) touring = true
        Updater.load(prefs)
        // With the animations off everything Compose moves by itself (a list that scrolls to the focused row) is there at once, as with
        // Android's own "Remove animations". What follows a finger still moves.
        val speed = object : MotionDurationScale {
            override val scaleFactor: Float get() = if (!prefs.animations) 0f
            else android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
        setContent(if (ownClock) window.decorView.createLifecycleAwareWindowRecomposer(speed, lifecycle) else null) {
            CompositionLocalProvider(LocalPal provides look.pal, LocalLook provides look) {
                // Firelight: the palette, the type and Wildfire's colours in Firelight's, for every screen
                app.hearth.wildfire.firelight.wildfire.ProvideFire { BrowserScreen(this) }
            }
        }
        if (!setup) Crash.take(this)?.let { dialog = Dlg.Crash(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        guest = null
        intent.dataString?.let { if (it.startsWith("http")) { overlay = Overlay.NONE; dialog = null; val t = browser.open(it, private = false); if (fromAnotherApp(intent)) guest = t } }
    }

    /** Animations, unless they are off here or Android's "Remove animations" is on. */
    val animated get() = prefs.animations && !stillness
    private var stillness by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        stillness = !android.animation.ValueAnimator.areAnimatorsEnabled()
        HearthTheme.show(this, this, prefs)
        hideSystemBars()
        if (overlay == Overlay.MENU) Notifs.rebind(this)
        // what Android allows may have changed in its settings
        settingsVersion++
        // back from Android's settings with the access turned on: nothing is left to do in its window
        if (dialog is Dlg.Access && Notifs.hasAccess(this)) dialog = null
        Updater.allowed(this, ::toast, ::backupThenUpdate)
        Updater.look(prefs)
        weeklyBackup()
        // with a controller in use, Wildfire starts out of touch mode, so the setup, a panel or a dialog shows its focus ring at
        // once instead of after the first button press
        if (controller && !onPage) window.decorView.post { leaveTouchMode() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (prefs.themeIndex == 3) updateLook()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) { hideSystemBars(); hatX.fresh(); hatY.fresh(); skipLeft = false; skipRight = false } else releasePad()
    }

    override fun onPause() {
        super.onPause()
        releasePad()
        HearthTheme.hide(this, this)
        browser.save()
    }

    override fun onDestroy() {
        HearthTheme.removeListener(themeListener)
        if (isFinishing) {
            browser.save()
            browser.closeAll()
            if (prefs.clearOnExit) { prefs.openTabs = ""; Engine.clearData(); History.clear() }
        }
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** A video in full screen goes on in a small window when leaving Wildfire. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (prefs.pip && browser.tab?.fullscreen == true) {
            runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().build()) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
    }

    /** Android's status and navigation bars stay hidden, as in Hearth: a swipe from the edge shows them for a moment. */
    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun updateLook() {
        look = resolveLook(prefs)
        startScreen()
        Sounds.apply(prefs)
        settingsVersion++
    }

    private var startScreenIs = 0

    /** Android's start screen, the window it shows while Wildfire loads, in the theme on screen now. Android keeps it for the next start. */
    private fun startScreen() {
        val theme = startTheme(look.pal)
        if (theme == startScreenIs) return
        startScreenIs = theme
        runCatching { splashScreen.setSplashScreenTheme(theme) }
    }

    /** Asks what is printed on the button that confirms: only the player can see it. */
    fun askLetter(then: () -> Unit = {}) {
        dialog = Dlg.Pick("Which letter is on that button?", letterNames, letterNames.indexOf(look.confirmLetter), glass = false) { prefs.letterIs(letterNames[it]); updateLook(); then() }
    }

    fun updateController() {
        FireController.start(this)
        settingsVersion++
    }

    // ---- what the screens call ----

    /**
     * A message at the bottom, one line that fits an upright phone: 3 seconds, 5 when it says what to do ([toDo]). [ok]: true for
     * done (a lit ember), false for failed (a coal), null for plain news. Never the text of an exception, and never one right
     * before another app takes the screen: nobody could read it. The chime is for news: with an ember or a coal it comes in place of the
     * sound of the press; plain words are silent right after a press, and chime when they come [later], by themselves or after a search.
     */
    fun toast(text: String, ok: Boolean? = null, toDo: Boolean = false, later: Boolean = false) {
        // away from Wildfire nobody reads it, and its chime would ring in another app: it comes on the way back
        if (away || pip) { waiting = { toast(text, ok, toDo, later = true) }; return }
        if (ok != null || later) Sounds.notice()
        show(text, ok, toDo)
    }

    /** The chime for news that stands on the screen already. Never in another app. */
    fun chime() { if (!away && !pip) Sounds.notice() }

    /** Something failed: [text] says what to do instead, and Android's own words go into the log, never on the screen. */
    fun failed(text: String, why: Throwable? = null) { if (why != null) android.util.Log.w("Wildfire", text, why); toast(text, ok = false) }

    /** Wildfire is not on the screen. */
    private var away = false
    /** The last message that came while Wildfire was away. */
    private var waiting: (() -> Unit)? = null
    /** The row of the downloads window the focus starts on: the one a question was about. */
    var downloadsAt = 0
    /** Downloads that finished and were not announced yet: one message for all of them. */
    private var finished = 0
    /** A download did not work, and nobody heard it yet: its coal is lit in the header. */
    private var failedOne = false
    /** Until then the message that waited can be read. */
    private var quietUntil = 0L

    override fun onStart() { super.onStart(); away = false }

    override fun onStop() { super.onStop(); away = true; closing = null; leaveWith = 0; forgetPress() }

    /** A button that is held when Wildfire goes to the back is let go elsewhere: nothing comes of it, now or later. */
    private fun forgetPress() {
        if (heldCode != 0) { handler.removeCallbacksAndMessages(null); heldCode = 0 }
        if (touchDown != 0L) { touch(MotionEvent.ACTION_CANCEL); touchDown = 0L; touchOnBars = false }
    }

    /** Called once a frame, so only on the screen. A video, or a page that fills the screen, is never talked over: it comes afterwards. */
    private fun tellWaiting() {
        if (pip) return
        if (dialog == null) question?.let { question = null; Sounds.notice(); dialog = it }
        waiting?.let { waiting = null; it(); quietUntil = messageUntil; return }
        val t = browser.tab
        val text = finishedText(finished)
        if ((text == null && !failedOne) || SystemClock.uptimeMillis() < quietUntil || setup || splash || touring || t?.fullscreen == true || t?.playing == true) return
        finished = 0
        // one chime, also when one finished and another did not
        failedOne = false
        if (text == null) { Sounds.notice(); return }
        toast(text, ok = true)
    }

    /** A value that just changed (zoom, text size): the same pill, without the sound of a message at every step. */
    private fun showValue(text: String) = show(text, null, false)

    private fun show(text: String, ok: Boolean?, toDo: Boolean) {
        message = Message(text, ok)
        messageUntil = SystemClock.uptimeMillis() + if (toDo) 5000L else app.hearth.wildfire.firelight.FireMessageSpec.SHOW_MS
    }

    fun startSafe(i: Intent) {
        try { startActivity(i) } catch (e: Exception) { failed("This can't be opened here. Look in Android settings", e) }
    }

    fun openTabs() {
        Sounds.select()
        captureThumb()
        tabsPrivate = browser.tab?.private == true
        overlay = Overlay.TABS
        cursorVisible = false
    }

    fun openMenu() {
        downloadsAt = 0
        Sounds.select()
        captureThumb()
        // always where it is used most: on what can be done with the page, on the start page on Wildfire's own
        qamTab = if (browser.tab?.isStart == false) QamTab.PAGE else QamTab.WILDFIRE
        overlay = Overlay.MENU
        qamInRail = false
        cursorVisible = false
        if (Notifs.hasAccess(this) && !Notifs.connected) Notifs.rebind(this)
    }

    fun openSettings() {
        settingsDetail = false
        overlay = Overlay.SETTINGS
        cursorVisible = false
    }

    fun close() {
        Sounds.closed()
        sliderCancel = null
        panel = Overlay.NONE
        removeFocused = null
    }

    /** For an entry of the quick menu that leads to another screen: the menu is gone at once. */
    fun leaveMenu() { close(); qamSlide.shut() }

    /** Select or B while the quick menu is on its way: it goes back to where it came from. */
    private fun turnMenu() { if (panel == Overlay.MENU) close() else { Sounds.select(); panel = Overlay.MENU } }

    /** From a page back to the cards, from the cards out of Settings. */
    fun settingsBack() {
        Sounds.back()
        if (settingsDetail) { parkSettings(); settingsDetail = false } else leaveSettings()
    }

    private fun leaveSettings() { sliderCancel = null; panel = Overlay.NONE; removeFocused = null }

    /** A card opens its page. */
    fun openSettingsPage(i: Int) { parkSettings(); settingsPage = i; settingsDetail = true }

    /** A finger on a page's tab. */
    fun showSettingsPage(i: Int) { if (i != settingsPage) { Sounds.tab(); openSettingsPage(i) } }

    /** L1 and R1: from page to page, round and round; from the cards they open the page that was open last. */
    fun turnSettings(by: Int) {
        Sounds.tab()
        openSettingsPage(if (settingsDetail) (settingsPage + by).mod(SettingsPages.cards.size) else settingsPage)
    }

    /** Normal or private tabs, in the tab view. */
    fun showPrivate(on: Boolean) { Sounds.tab(tabsPrivate != on); tabsPrivate = on }

    /** X, on a bookmark, visit, download, password, tab or notification. */
    private fun remove() { removeFocused?.let { Sounds.back(); it() } }

    /** An address, the bookmarks: opened with their button. */
    private fun ask(d: Dlg) { Sounds.select(); dialog = d }

    private fun parkSettings() { settingsParked = true; settingsPark.tryFocus() }

    fun closeDialog() {
        Sounds.back()
        when (val d = dialog) {
            is Dlg.Prompt -> answerPrompt(null)
            is Dlg.Confirm -> { dialog = null; d.onNo() }
            is Dlg.Bookmarks -> if (bookmarkFolder != null) bookmarkFolder = null else dialog = null
            is Dlg.Licences -> if (d.open >= 0) d.open = -1 else dialog = null
            else -> dialog = null
        }
        dialogScroll = null
    }

    fun switchTo(t: Tab) {
        captureThumb()
        val i = browser.tabs.indexOf(t)
        if (i >= 0) browser.current = i
        overlay = Overlay.NONE
    }

    fun newTab(private: Boolean) {
        captureThumb()
        browser.open(if (private) "" else prefs.homepage, private)
        overlay = Overlay.NONE
        dialog = null
    }

    fun go(typed: String) {
        val t = browser.tab
        if (t == null) browser.open(toUrl(typed, prefs), private = false) else browser.load(t, typed)
        dialog = null
        overlay = Overlay.NONE
        barsHidden = false
    }

    fun openUrl(url: String) = go(url)

    fun openUrlInNewTab(url: String) {
        browser.open(url, private = false)
        dialog = null
        overlay = Overlay.NONE
    }

    fun toggleBookmark() {
        val t = browser.tab ?: return
        if (t.isStart) return
        val list = prefs.bookmarks
        val saved = list.any { it.url == t.url }
        prefs.bookmarks = if (saved) list.filter { it.url != t.url } else list + Bookmark(t.label, t.url)
        toast(if (saved) "Removed from bookmarks" else "Saved to bookmarks", ok = true)
        settingsVersion++
    }

    fun removeBookmark(b: Bookmark) {
        prefs.bookmarks = prefs.bookmarks.filter { it != b }
        settingsVersion++
    }

    fun setFolder(b: Bookmark, folder: String) {
        prefs.bookmarks = prefs.bookmarks.map { if (it == b) it.copy(folder = folder) else it }
        if (folder.isNotEmpty()) prefs.emptyFolders = prefs.emptyFolders.lines().filter { it.isNotBlank() && it != folder }.joinToString("\n")
        toast(if (folder.isEmpty()) "Moved out of the folder" else "Moved to $folder", ok = true)
        settingsVersion++
    }

    /** Removes the folder; its bookmarks stay, outside any folder. */
    fun removeFolder(folder: String) {
        prefs.bookmarks = prefs.bookmarks.map { if (it.folder == folder) it.copy(folder = "") else it }
        prefs.emptyFolders = prefs.emptyFolders.lines().filter { it.isNotBlank() && it != folder }.joinToString("\n")
        bookmarkFolder = null
        settingsVersion++
    }

    private val pickBackup = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@registerForActivityResult
        val text = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.onFailure { android.util.Log.w("Wildfire", "A backup could not be read", it) }.getOrNull()
        askRestore(text)
    }

    /** What is in a picked file ([text], null when it can't be read): nothing is restored before this question was answered. */
    internal fun askRestore(text: String?) {
        if (text == null || !Backup.isOurs(text)) { toast("That is no Wildfire backup. Pick another file", ok = false); return }
        dialog = Dlg.Confirm(
            "Restore this backup?", "Its settings replace the ones you have now. Its bookmarks are added to yours. Passwords, history, downloads and open tabs stay as they are.", "Restore",
        ) { restore(text) }
    }

    private fun restore(text: String) {
        runCatching { Backup.restore(this, prefs, text) }
            .onSuccess { n ->
                Engine.applyLook(prefs); Engine.applyProtection(prefs); Engine.setAdBlock(prefs.adBlock)
                updateController(); updateLook()
                toast(if (n > 0) "Backup restored, $n bookmarks added" else "Backup restored", ok = true)
            }
            .onFailure { failed("This backup is damaged. Pick another one", it) }
    }

    /** Saves bookmarks and settings to Documents/Hearth/Wildfire. */
    fun backupNow() {
        runCatching { Backup.write(this, prefs) }
            .onSuccess { toast("Backup saved in ${Backup.FOLDER}", ok = true) }
            .onFailure { failed("The backup could not be saved. Make some room and try again", it) }
    }

    /** At the start and when Wildfire comes back to the front. It says nothing, as in Hearth. */
    private fun weeklyBackup() {
        if (!prefs.weeklyBackup || !prefs.setupDone || !Backup.due(prefs.backupAt.toLongOrNull() ?: 0L, System.currentTimeMillis())) return
        Backup.io.execute { Backup.weekly(applicationContext, prefs) }
    }

    /** What waits until no other window is open: the question after a backup before an update failed. */
    private var question: Dlg? = null

    /** "Update" was pressed and the download is there: a backup first, then [go] opens Android's installer. Silent when it works. */
    fun backupThenUpdate(go: () -> Unit) {
        Backup.io.execute {
            val ok = Backup.beforeUpdate(applicationContext, prefs)
            runOnUiThread { (instance ?: this).afterBackup(ok, go) }
        }
    }

    internal fun afterBackup(ok: Boolean, go: () -> Unit) {
        if (ok) go() else question = Dlg.Confirm("Update without a backup?", NO_BACKUP, "Update anyway", "Not now") { go() }
    }

    /** Android's file picker, opened in Documents/Hearth/Wildfire. */
    fun restoreBackup() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, Backup.folderUri())
        runCatching { pickBackup.launch(i) }.onFailure { failed(NO_PICKER, it) }
    }

    fun exportBookmarks() { runCatching { exportTo.launch("Wildfire bookmarks.html") }.onFailure { failed(NO_PICKER, it) } }

    fun importBookmarks() { runCatching { importFrom.launch(arrayOf("text/html", "text/plain", "application/octet-stream")) }.onFailure { failed(NO_PICKER, it) } }

    fun share() {
        val t = browser.tab ?: return
        if (t.isStart) return
        shareAddress(t.url, t.label, t.private)
    }

    /** The window "Share" for [url]. [name]: what the page or the link is called, null where nothing says it. */
    internal fun shareAddress(url: String, name: String?, private: Boolean, picture: Boolean = false) {
        val short = url.take(300).removePrefix("https://").removePrefix("http://").take(200)
        dialog = Dlg.Share(url, (name ?: host(url)).ifBlank { if (picture) "Picture" else "Link" }.take(200), short, host(url), picture, private)
    }

    /** Puts the page on the home screen, with the site's icon when it has one. */
    fun addShortcut() {
        val t = browser.tab ?: return
        if (t.isStart) return
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) { toast("This home screen takes no shortcuts. Use a bookmark", ok = false); return }
        val icon = Favicons.icons[host(t.url)]?.let { IconCompat.createWithBitmap(it.asAndroidBitmap()) }
            ?: IconCompat.createWithResource(this, R.mipmap.ic_launcher)
        val info = ShortcutInfoCompat.Builder(this, "site-" + t.url.hashCode())
            .setShortLabel(t.label.take(24))
            .setIcon(icon)
            .setIntent(Intent(Intent.ACTION_VIEW, Uri.parse(t.url), this, MainActivity::class.java))
            .build()
        runCatching { ShortcutManagerCompat.requestPinShortcut(this, info, null) }.onFailure { failed("The shortcut could not be added. Use a bookmark", it) }
    }

    /** Firefox's own reader view: the text of the page without the rest. */
    fun readerView() {
        val t = browser.tab ?: return
        if (t.isStart) return
        if (t.url.startsWith("about:reader")) { t.session.goBack(); return }
        t.session.loadUri("about:reader?url=" + Uri.encode(t.url))
    }

    fun openFind() {
        if (browser.tab?.isStart != false) return
        findOpen = true
        barsHidden = false
    }

    fun closeFind() {
        findOpen = false
        browser.tab?.session?.finder?.clear()
    }

    fun setTextSize(v: Int) {
        prefs.textSize = v
        Engine.applyLook(prefs)
        showValue("Text size $v%")
        settingsVersion++
    }

    /**
     * L2 and R2, and the buttons in the quick menu: the page one step smaller (-1) or bigger (1), around the cursor when it shows, else around
     * the middle; 0 goes back to 100%. Steps start at what the engine measures, so pinching counts too. Pressed while a step runs, they add up.
     */
    fun zoomStep(dir: Int) {
        val t = browser.tab ?: return
        val v = geckoView ?: return
        if (t.isStart) return
        if (zoomTab !== t) stopZoom()
        val from = if (zoom.running) zoom.target else t.zoom
        val goal = when {
            dir == 0 -> 1f
            dir > 0 -> (from * ZOOM_STEP).coerceAtMost(t.zoomMost)
            else -> if (from <= 1f) from else (from / ZOOM_STEP).coerceAtLeast(1f)
        }
        zoomTab = t
        val cursor = cursorVisible && onPageView(v)
        zoom.go(goal, t.zoom, if (cursor) cursorX else v.width / 2f, if (cursor) cursorY else (seenTop() + seenEnd(v)) / 2f, v.width, v.height, SystemClock.uptimeMillis())
        // nothing to do: said once, with what the page has
        if (!zoom.running) showZoom(t)
    }

    /** The page the made-up fingers are on. */
    private var zoomTab: Tab? = null
    private val zoom by lazy { ZoomStep(PageFingers(), resources.displayMetrics.density) }
    /** Since when L2 or R2 is held, or 0. */
    private var zoomHeld = 0L

    /** Takes the made-up fingers off the page: another tab, another page, or a real finger. */
    private fun stopZoom() { zoom.cancel(); zoomTab = null }

    /** Only what the engine measured is ever shown. */
    private fun showZoom(t: Tab) { val text = "Zoom ${(t.zoom * 100).roundToInt()}%"; if (message?.text != text || !zoom.running) showValue(text) }

    /** With every frame: the step that runs goes on, and a held L2 or R2 begins the next. */
    private fun zoomFrame(now: Long) {
        // a release may have gone to a window or to another app
        if (!onPage || findOpen || padActive()) { l2Down = false; r2Down = false }
        val t = zoomTab
        if (t != null && t !== browser.tab) stopZoom()
        else if (t != null && zoom.running) {
            val was = t.zoom
            zoom.frame(was, now)
            if (!zoom.running) { zoom.limit?.let { if (zoom.target > it) t.zoomMost = it }; showZoom(t) }
            else if (shownZoom != was) showZoom(t)
            shownZoom = was
        }
        if (l2Down == r2Down) { zoomHeld = 0L; return }
        if (zoomHeld == 0L) zoomHeld = now
        if (now - zoomHeld > HOLD_ZOOM && !zoom.running && !zoom.stuck) browser.tab?.let { if (if (l2Down) it.zoom > 1.01f else it.zoom < it.zoomMost * 0.99f) zoomStep(if (l2Down) -1 else 1) }
    }
    private var shownZoom = 1f

    override fun onZoom(tab: Tab, value: Float, byPlayer: Boolean) {
        val m = tab.measure ?: PageZoom(resources.displayMetrics.density).also { tab.measure = it }
        m.see(value, byPlayer, tab.url, geckoView?.width ?: 0)
        showMeasure(tab, m)
    }

    override fun onPageStarts(tab: Tab) { if (tab === zoomTab) stopZoom(); tab.scrollY = 0f; tab.bar.fresh(); if (tab === browser.tab) freshPage(); tab.measure?.starts(); tab.zoomMost = tab.engineMost }

    override fun onPagePaints(tab: Tab) { tab.measure?.paints(); if (tab === browser.tab) freshPage() }

    override fun onPageStops(tab: Tab) { tab.measure?.let { it.stops(tab.url, geckoView?.width ?: 0); showMeasure(tab, it) } }

    private fun showMeasure(tab: Tab, m: PageZoom) {
        // where it stopped before is its limit, until it gets past that or is another page
        if (m.most != tab.engineMost || m.now > tab.zoomMost * 1.005f) { tab.engineMost = m.most; tab.zoomMost = m.most }
        tab.zoom = m.now
    }

    /** Two fingers on the page, handed straight to the engine of the tab they began on. */
    private inner class PageFingers : ZoomFingers {
        private var began = 0L
        private var at = intArrayOf(0, 0, 0, 0)
        private val second = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        private val secondUp = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        private fun send(action: Int, count: Int) {
            val t = zoomTab ?: return
            val props = Array(count) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val coords = Array(count) { i -> MotionEvent.PointerCoords().apply { x = at[2 * i].toFloat(); y = at[2 * i + 1].toFloat(); pressure = 1f; size = 1f } }
            val e = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action, count, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            engineTouch?.invoke(t, e) ?: t.session.panZoomController.onTouchEvent(e)
            e.recycle()
        }
        override fun down(x1: Int, y1: Int, x2: Int, y2: Int) { began = SystemClock.uptimeMillis(); at = intArrayOf(x1, y1, x2, y2); send(MotionEvent.ACTION_DOWN, 1); send(second, 2) }
        override fun move(x1: Int, y1: Int, x2: Int, y2: Int) { at = intArrayOf(x1, y1, x2, y2); send(MotionEvent.ACTION_MOVE, 2) }
        override fun up() { send(secondUp, 2); send(MotionEvent.ACTION_UP, 1) }
        override fun cancel() = send(MotionEvent.ACTION_CANCEL, 2)
    }

    /** Hands every button and stick to the page, for web games. Select held for a second takes them back. */
    fun setPad(t: Tab, on: Boolean) {
        prefs.setPad(host(t.url), on)
        padSuspended = false
        if (on) toast("Hold Select to get the controller back", toDo = true) else toast("Wildfire has the controller")
        settingsVersion++
    }

    fun startTour() {
        overlay = Overlay.NONE
        dialog = null
        touring = true
    }

    fun startSetup() {
        overlay = Overlay.NONE
        dialog = null
        prefs.setupStep = 0
        setup = true
    }

    /** The setup's last button: the logo animation plays (unless animations are off), then the tour starts. */
    fun finishSetup() {
        setup = false
        setupBack = null
        prefs.setupDone = true
        prefs.setupStep = 0
        if (animated) splash = true else afterSplash()
    }

    /** Any button or a tap: its sound stops too, so it does not play on over the start page. */
    fun skipSplash() {
        FireSounds.stop(FireSound.SplashWildfire)
        endSplash()
    }

    fun endSplash() {
        if (!splash) return
        splash = false
        afterSplash()
    }

    private fun afterSplash() {
        if (emberAfterSetup) { emberAfterSetup = false; browser.open(EMBER_PAGE, private = false) }
        if (!prefs.tourDone) touring = true
    }

    /** Start, on any card of the tour, and "Skip tour" on its first. */
    fun skipTour() { Sounds.back(); endTour() }

    fun endTour() {
        touring = false
        prefs.tourDone = true
        tourBack = null
    }

    /** Wildfire's own brightness, 0 to 100. Android's brightness is used until it is changed here. */
    fun brightness(): Int {
        val b = window.attributes.screenBrightness
        if (b >= 0f) return (b * 100).toInt()
        val sys = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
        return sys * 100 / 255
    }

    fun setBrightness(v: Int) {
        window.attributes = window.attributes.apply { screenBrightness = (v / 100f).coerceIn(0.02f, 1f) }
    }

    fun answerPrompt(answer: Any?) {
        val d = dialog as? Dlg.Prompt ?: return
        dialog = null
        when (val p = d.prompt) {
            is PagePrompt.Message -> p.done()
            is PagePrompt.Question -> p.answer(answer == true)
            is PagePrompt.Choice -> p.pick(answer as? PagePrompt.Option)
            is PagePrompt.Several -> p.done(if (answer == true) p.selected() else null)
            is PagePrompt.TextInput -> p.answer(answer as? String)
        }
    }

    /** A small picture of the page, for the tab panel. */
    /** Where the web page is seen in the window, in pixels, without what the bars cover; null while none is there. */
    internal fun pageSeen(): android.graphics.Rect? {
        val v = geckoView ?: return null
        val t = browser.tab ?: return null
        if (t.isStart || v.width <= 0 || v.height <= 0 || !v.isAttachedToWindow) return null
        val at = IntArray(2); v.getLocationInWindow(at)
        val r = android.graphics.Rect(at[0], at[1], at[0] + v.width, at[1] + v.height)
        if (barsSlide.on) {
            val root = IntArray(2); composeView?.getLocationInWindow(root)
            val screen = root[1] + rootTop
            r.top = maxOf(r.top, (screen + barsSlide.seenTop).roundToInt())
            r.bottom = minOf(r.bottom, (screen + barsSlide.seenEnd).roundToInt())
        }
        // the hints that lie over its lower edge have a ground of their own
        r.bottom -= hintsOver.roundToInt()
        return r.takeIf { it.top < it.bottom }
    }

    /** Which part of the page view, [height] pixels high, one sees: where it begins in it and how high it is, without what the bars and the hints cover. */
    internal fun seenOfPage(height: Int, sliding: Boolean): Pair<Float, Float> {
        val from = if (sliding) (barsSlide.seenTop - barsSlide.pageTop).coerceAtLeast(0f) else 0f
        val to = (if (sliding) minOf(height.toFloat(), barsSlide.seenEnd - barsSlide.pageTop) else height.toFloat()) - hintsOver
        return from to (to - from).coerceAtLeast(0f)
    }

    /** A picture of what [pageSeen] says, for the glass of the menus. Only in memory. Null when the engine gives none: then they stay solid. */
    internal fun pagePicture(give: (Bitmap?) -> Unit) {
        val v = geckoView ?: return give(null)
        runCatching {
            v.capturePixels().accept({ bmp: Bitmap? ->
                val seen = pageSeen()
                give(if (bmp == null || seen == null) null else runCatching {
                    val at = IntArray(2); v.getLocationInWindow(at)
                    seenPart(bmp, seen.top - at[1], seen.height(), v.height)
                }.getOrNull())
            }, { give(null) })
        }.onFailure { give(null) }
    }

    private fun captureThumb() {
        val t = browser.tab ?: return
        val v = geckoView ?: return
        if (t.isStart || v.width == 0) return
        runCatching {
            v.capturePixels().accept({ bmp: Bitmap? ->
                if (bmp != null) {
                    val w = 360
                    val h = (bmp.height * w / bmp.width.coerceAtLeast(1)).coerceAtLeast(1)
                    t.thumb = Bitmap.createScaledBitmap(bmp, w, h, true).asImageBitmap()
                }
            }, { })
        }
    }

    /** A button pressed by touching its hint: goes the same way as the controller's own press. */
    fun press(key: String) {
        val code = when (key.uppercase()) {
            "A" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
            "B" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
            "X" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_Y else KeyEvent.KEYCODE_BUTTON_X
            "Y" -> if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_X else KeyEvent.KEYCODE_BUTTON_Y
            "L1" -> KeyEvent.KEYCODE_BUTTON_L1
            "R1" -> KeyEvent.KEYCODE_BUTTON_R1
            "L2" -> KeyEvent.KEYCODE_BUTTON_L2
            "R2" -> KeyEvent.KEYCODE_BUTTON_R2
            "L3" -> KeyEvent.KEYCODE_BUTTON_THUMBL
            "R3" -> KeyEvent.KEYCODE_BUTTON_THUMBR
            "START" -> KeyEvent.KEYCODE_BUTTON_START
            "SELECT" -> KeyEvent.KEYCODE_BUTTON_SELECT
            else -> return
        }
        val now = SystemClock.uptimeMillis()
        pressing = true
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
        pressing = false
    }

    fun hasGamepad(): Boolean = gamepad ?: InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val now = SystemClock.uptimeMillis()
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) closingTouched = closing
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fingerOn = true
                touched = true
                stopZoom()
                fingerAt = Offset(ev.x, ev.y)
                byDpad = false
                dpadLinks = null
            }
        }
        val taken = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) fingerOn = false
        // any tap takes the message away, except one on the hint "B": that was its second press, or it asked anew
        if ((ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) && closing === closingTouched) closing = null
        return taken
    }
    private var closingTouched: Closing? = null
    /** Where a finger came down last, in the window. */
    private var fingerAt: Offset? = null
    /** A finger is on the screen: what it came down on stays until it is let go. */
    internal var fingerOn by mutableStateOf(false)
        private set

    // ---- Browser.Events ----

    override fun context() = this

    /** Only the shown tab may ask, and only one thing at a time: everything else is answered as if Back was pressed. */
    private fun canAsk(tab: Tab) = tab == browser.tab && dialog == null && !touring && !setup && !splash

    override fun onPrompt(tab: Tab, prompt: PagePrompt) {
        if (!canAsk(tab)) {
            when (prompt) {
                is PagePrompt.Message -> prompt.done()
                is PagePrompt.Question -> prompt.answer(false)
                is PagePrompt.Choice -> prompt.pick(null)
                is PagePrompt.Several -> prompt.done(null)
                is PagePrompt.TextInput -> prompt.answer(null)
            }
            return
        }
        dialog = Dlg.Prompt(tab, prompt)
    }

    override fun onMessage(text: String, ok: Boolean?) = toast(text, ok)

    override fun onFullscreen(on: Boolean) {
        hideSystemBars()
        if (on) { findOpen = false; cursorVisible = false }
    }

    override fun onDownload(tab: Tab, response: WebResponse) {
        fun header(name: String) = response.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        val mime = header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
        val name = URLUtil.guessFileName(response.uri, header("Content-Disposition"), mime.ifEmpty { null })
        val reply = Reply(response)
        if (!canAsk(tab)) { runCatching { response.body?.close() }; return }
        dialog = Dlg.Confirm(
            "Download this file?", listOf(name, sizeText(reply.length)).filter { it.isNotEmpty() }.joinToString(" · "), "Download",
            onNo = { runCatching { response.body?.close() } },
        ) {
            val card = if (prefs.downloadsOnCard) Downloads.sdCard(this) else null
            toast(if (prefs.downloadsOnCard && card == null) "No SD card found, saving to internal storage" else "Download started")
            Downloads.start(this, prefs, reply, name, mime.ifEmpty { "application/octet-stream" }, card, response.uri, tab.url, tab.private)
        }
    }

    override fun onPermission(tab: Tab, what: SitePermission, answer: (Boolean) -> Unit) {
        if (!canAsk(tab)) { answer(false); return }
        dialog = Dlg.Confirm("${host(tab.url).ifEmpty { "This page" }} wants to ${what.question}", "", "Allow", "Don't allow", onNo = { answer(false) }) {
            answer(true)
            if (what == SitePermission.NOTIFICATIONS && !allowed(Ask.NOTES)) askFor(Ask.NOTES)
        }
    }

    override fun onAndroidPermissions(permissions: Array<String>, callback: GeckoSession.PermissionDelegate.Callback) {
        val t = browser.tab
        askForPage(permissions, callback, free = t != null && canAsk(t))
    }

    internal fun launchForPage(permissions: Array<String>, callback: GeckoSession.PermissionDelegate.Callback) {
        pendingPermissions?.reject()
        pendingPermissions = callback
        runCatching { askPermissions.launch(permissions) }.onFailure { pendingPermissions = null; callback.reject() }
    }

    /** When the engine last opened a long-press menu: holding A on a D-pad link waits for it before falling back. */
    private var contextAt = 0L

    /** What can be done with a held [link], and with the picture, video or sound ([what]) at [src]. */
    internal fun heldItems(tab: Tab, link: String?, src: String?, what: String?, label: String?): List<MenuItem> {
        // a file the page made itself has no address to fetch it from
        fun loads(url: String) = !url.startsWith("data:") && !url.startsWith("blob:")
        val items = ArrayList<MenuItem>()
        if (link != null) {
            items += MenuItem("Open in new tab", FireIcons.tabs) { openInBackground(link, tab.private) }
            if (!tab.private) items += MenuItem("Open in private tab", FireIcons.mask) { openInBackground(link, true) }
            items += MenuItem("Copy link", FireIcons.copy) { copyText(link, "Link copied") }
            items += MenuItem("Share link", FireIcons.share) { shareAddress(link, label, tab.private) }
            if (loads(link)) items += MenuItem("Download link", FireIcons.download) { downloadUrl(tab, link) }
            items += MenuItem("Save to bookmarks", FireIcons.bookmark) { saveBookmark(label ?: host(link), link) }
        }
        if (src != null && what == "picture") {
            items += MenuItem("Open picture in new tab", FireIcons.image) { openInBackground(src, tab.private) }
            if (loads(src)) items += MenuItem("Save picture", FireIcons.save) { downloadUrl(tab, src) }
            items += MenuItem("Copy picture address", FireIcons.copy) { copyText(src, "Picture address copied") }
            items += MenuItem("Share picture", FireIcons.share) { shareAddress(src, label, tab.private, picture = true) }
        } else if (src != null && what != null) {
            items += MenuItem("Open $what in new tab", if (what == "video") FireIcons.video else FireIcons.music) { openInBackground(src, tab.private) }
            items += MenuItem("Copy $what address", FireIcons.copy) { copyText(src, "Address copied") }
            if (loads(src)) items += MenuItem("Download $what", FireIcons.download) { downloadUrl(tab, src) }
        }
        return items
    }

    override fun onContextMenu(tab: Tab, element: GeckoSession.ContentDelegate.ContextElement) {
        contextAt = SystemClock.uptimeMillis()
        if (tab != browser.tab || dialog != null || overlay != Overlay.NONE) return
        val link = element.linkUri?.takeIf { it.isNotBlank() && !it.startsWith("javascript:") }
        val src = element.srcUri?.takeIf { it.isNotBlank() }
        val kind = element.type
        val label = (element.title ?: element.altText)?.trim()?.takeIf { it.isNotEmpty() }
        val what = when (kind) {
            GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE -> "picture"
            GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO -> "video"
            GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO -> "sound"
            else -> null
        }
        val items = heldItems(tab, link, src, what, label)
        if (items.isEmpty()) return
        // the press that opened it ends here: the page gets no click when A comes up
        if (touchDown != 0L) { touch(MotionEvent.ACTION_CANCEL); touchDown = 0L; touchOnBars = false }
        // where it stands: under the finger or the cursor. A link the D-pad went to says nothing about its place
        val at = when {
            touched -> fingerAt
            cursorVisible -> Offset(rootLeft + pageLeft + cursorX, rootTop + pageTop + cursorY)
            else -> null
        }
        cursorVisible = false
        val address = (link ?: src ?: "").removePrefix("https://").removePrefix("http://")
        dialog = Dlg.Menu((label ?: address).take(80), items, at)
    }

    /** A new tab behind the one shown, as other browsers open links from the long-press menu. */
    private fun openInBackground(url: String, private: Boolean) {
        browser.open(url, private, show = false, at = browser.current + 1)
        toast(if (private) "Opened in a private tab" else "Opened in a new tab", ok = true)
    }

    private fun copyText(text: String, done: String) {
        getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Wildfire", text))
        toast(done, ok = true)
    }

    private fun saveBookmark(title: String, url: String) {
        val list = prefs.bookmarks
        if (list.any { it.url == url }) { toast("Already in bookmarks"); return }
        prefs.bookmarks = list + Bookmark(title.take(80), url)
        toast("Saved to bookmarks", ok = true)
        settingsVersion++
    }

    /** Fetches the file as the page would and hands it to the usual download question. */
    private fun downloadUrl(tab: Tab, url: String) {
        val req = org.mozilla.geckoview.WebRequest.Builder(url).referrer(tab.url).build()
        runCatching {
            org.mozilla.geckoview.GeckoWebExecutor(browser.runtime).fetch(req, org.mozilla.geckoview.GeckoWebExecutor.FETCH_FLAGS_NONE)
                .accept({ r -> if (r != null) runOnUiThread { onDownload(tab, r) } }, { e -> runOnUiThread { failed(NO_DOWNLOAD, e) } })
        }.onFailure { failed(NO_DOWNLOAD, it) }
    }

    /** mailto:, tel:, intent: and the like go to the app that handles them. */
    override fun onExternal(tab: Tab, uri: String) {
        var fallback: String? = null
        val intent = try {
            if (uri.startsWith("intent:")) {
                Intent.parseUri(uri, Intent.URI_INTENT_SCHEME).also {
                    fallback = it.getStringExtra("browser_fallback_url")
                    it.component = null
                    it.selector = null
                }
            } else Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        } catch (e: Exception) { null }
        if (intent != null) {
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            try { startActivity(intent); return } catch (e: ActivityNotFoundException) { } catch (e: SecurityException) { }
        }
        val fb = fallback
        if (fb != null && fb.startsWith("http")) browser.load(tab, fb) else toast("No app here can open this link. Install one for it", ok = false)
    }

    override fun onMoved(tab: Tab, y: Float, zoomed: Boolean, byPlayer: Boolean) {
        val by = y - tab.scrollY
        tab.scrollY = y
        if (tab === browser.tab) geckoView?.let { v -> val (from, high) = seenOfPage(v.height, barsSlide.on); tab.bar.moved(y + from, high, tab.scrollZoom) }
        // zooming changes the place too, and is no scrolling
        if (tab !== browser.tab || zoomed || zoom.running || by >= 0f) return
        val now = SystemClock.uptimeMillis()
        // the D-pad went back to a link further up: the page moved up to it, so it stands at the top and no bar will cover it
        val dpad = now - dpadBackAt < 500
        if (dpad) { pushed(by); if (!barsHidden) barsSlide.settle() }
        // the top is reached by scrolling up
        if (atTop(tab) && barsRule.up && (dpad || byPlayer || now - pushedAt < 1500)) showBars()
    }

    override fun onBars(tab: Tab, show: Boolean) {
        if (tab !== browser.tab || !barsSlide.on) return
        if (show) showBars() else barsHidden = true
    }

    private fun atTop(tab: Tab?) = tab == null || tab.scrollY < 0.5f

    /** The bars come back; at the top of a page all of it stands below the header again. */
    private fun showBars() { barsHidden = false; if (atTop(browser.tab)) barsSlide.settle() }

    /** Another page, or another tab: with the bars, and nothing under the header. */
    private fun freshPage() { barsHidden = false; barsRule.fresh(); barsSlide.settle(); dpadLinks = 0; dpadBacks = 0; barsAgain = false }

    /** The player scrolls down the page by [by] pixels, or (negative) up, whether the page can follow or not: [BarsRule] and [BarsSlide] follow. */
    internal fun pushed(by: Float) {
        if (by == 0f || !barsSlide.on || barsGone && !barsHidden || !onPage) return
        pushedAt = SystemClock.uptimeMillis()
        barsRule.push(by / barsSlide.unit, barsHidden)?.let { barsHidden = it; if (!it && (byDpad || atTop(browser.tab))) barsSlide.settle(); return }
        if (!barsHidden) barsSlide.push(by)
    }

    /**
     * The D-pad went to the next link ([back]: the one before). The engine doesn't tell where that link is. Going on it may lie under the lower bar,
     * and at the end of a page the engine can't scroll it out from there: so the bars go at once. Going back they only come when it is
     * safe: when the page moved up to the link ([onMoved]), or at the top of a page with its first link reached again.
     */
    private fun dpadWent(back: Boolean) {
        byDpad = true
        if (!back) { dpadLinks = dpadLinks?.plus(1); dpadBacks = 0; pushed((BARS_WAY + 1) * barsSlide.unit); return }
        dpadBackAt = SystemClock.uptimeMillis()
        dpadLinks = dpadLinks?.minus(1)
        dpadBacks++
        if (!barsSlide.on) return
        if (!barsHidden) barsSlide.settle()
        else if (atTop(browser.tab) && (dpadLinks.let { it != null && it <= 0 } || dpadBacks >= 6)) { barsRule.fresh(); showBars() }
    }

    /** With every frame: the bars go on sliding, and the engine learns how much of the page they cover. */
    private fun barsFrame(dt: Float, now: Long) {
        val t = browser.tab
        if (t !== barsTab) { barsTab = t; freshPage(); byDpad = false; dpadLinks = null }
        // whatever opens over the page needs its hints. The link the D-pad chose may lie under a bar, so then they go again afterwards
        val open = !onPage || findOpen
        if (open && !wasOpen) barsAgain = barsHidden && byDpad
        if (open) barsHidden = false
        else if (wasOpen && barsAgain) { barsAgain = false; barsHidden = true }
        wasOpen = open
        // let go at the very top with a little of the page under the header: it comes out again
        if (!barsHidden && atTop(t) && barsSlide.down < 1f && !fingerOn && now - pushedAt > 250) barsSlide.settle()
        barsSlide.frame(dt, barsGone, animated)
        val v = geckoView ?: return
        val most = if (barsSlide.on) barsSlide.most else 0
        if (v !== toldView || most != toldMost) { toldView = v; toldMost = most; toldClip = 0; v.setDynamicToolbarMaxHeight(most) }
        // 0: they cover all they can, and as much less as is free again (GeckoDisplay.setVerticalClipping, as Firefox uses it)
        val clip = if (most > 0) barsSlide.covered - most else 0
        if (clip != toldClip) { toldClip = clip; v.setVerticalClipping(clip) }
    }

    /** R3 held: hides the bars and says how to get them back, or brings them back without a word. */
    private fun turnBarsByHand() {
        if (!onPage || findOpen || browser.tab?.fullscreen == true) return
        barsOff = !barsOff
        // the message only explains the press, so it is silent
        if (barsOff) { Sounds.select(); toast(BARS_HIDDEN) }
        else { Sounds.back(); if (message?.text == BARS_HIDDEN) message = null }
        // what scrolling did before counts no more
        barsRule.fresh()
        showBars()
    }

    override fun onFiles(mimeTypes: Array<String>?, multiple: Boolean, done: (List<Uri>?) -> Unit) {
        pendingFiles?.invoke(null)
        pendingFiles = done
        val mime = mimeTypes?.firstOrNull { it.contains('/') } ?: "*/*"
        runCatching { if (multiple) pickFiles.launch(mime) else pickFile.launch(mime) }.onFailure { pendingFiles = null; done(null) }
    }

    // ---- the controller ----

    /** Whether the page is on screen and takes the buttons: nothing open over it and not the start page. */
    private val onPage get() = overlay == Overlay.NONE && !menuUp && dialog == null && !touring && !setup && !splash && browser.tab?.isStart == false

    /** The page has the whole controller (web games). */
    private fun padActive(): Boolean {
        val t = browser.tab ?: return false
        return onPage && !findOpen && !padSuspended && prefs.isPad(host(t.url))
    }

    private fun isController(ev: KeyEvent): Boolean {
        val d = ev.device ?: return true
        if (d.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK) != 0) return true
        return d.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC
    }

    /** The D-pad cursor: hold L1 or R1. "Auto" turns it on only when no stick is connected. */
    private fun dpadCursorAllowed(): Boolean = when (prefs.cursorMode) {
        1 -> true
        2 -> false
        else -> !hasStick()
    }

    private fun hasStick(): Boolean = InputDevice.getDeviceIds().any { id ->
        val d = InputDevice.getDevice(id) ?: return@any false
        d.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK && d.getMotionRange(MotionEvent.AXIS_X) != null
    }

    private fun translated(ev: KeyEvent, code: Int, action: Int = ev.action) = KeyEvent(ev.downTime, ev.eventTime, action, code, 0, ev.metaState)

    /**
     * The message "again to close Wildfire": who asked last ([b]: B, else Android's back), and until when a second press of either closes.
     * Any other press or tap takes it away.
     */
    class Closing(val b: Boolean, val until: Long)
    var closing by mutableStateOf<Closing?>(null)
        private set
    /** The button that closes Wildfire when it is let go: its release belongs to Wildfire too, not to what comes to the front. */
    private var leaveWith = 0
    /** The page another app opened with a link: with no step left, back leads to that app. */
    private var guest: Tab? = null

    /** B ([b]) or Android's back: one step back, and where none is left it asks once more before it leaves. [key] is the button pressed. */
    private fun back(b: Boolean, key: Int) {
        if (goBack()) { closing = null; return }
        val now = SystemClock.uptimeMillis()
        val again = closing.let { it != null && now < it.until }
        if (again || (!setup && guest != null && guest === browser.tab)) { closing = null; leaveWith = key; return }
        // silent: it only explains the press
        closing = Closing(b, now + app.hearth.wildfire.firelight.FireMessageSpec.SHOW_MS)
    }

    /**
     * Whether [intent] is a link from another app. Hearth, the home screen (its shortcuts too) and Wildfire itself, for a site's notification,
     * don't count: from there it is a start.
     */
    private fun fromAnotherApp(intent: Intent): Boolean {
        if (intent.action != Intent.ACTION_VIEW || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return false
        val by = referrer ?: return false
        val app = if (by.scheme == "android-app") by.host.orEmpty() else return true
        if (app.isEmpty() || app == packageName || app.startsWith("app.hearth.home")) return false
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return runCatching { packageManager.queryIntentActivities(home, 0).none { it.activityInfo.packageName == app } }.getOrDefault(true)
    }

    /** Goes one step back: whatever is open closes first. False when there is nothing to go back to. */
    private fun goBack(): Boolean {
        if (splash) { skipSplash(); return true }
        if (touring) { tourBack?.invoke(); return true }
        sliderCancel?.let { Sounds.back(); it(); sliderCancel = null; return true }
        if (dialog != null) { closeDialog(); return true }
        // on its first step at the very first start there is nothing to go back to
        if (setup) { if (prefs.setupStep == 0 && !prefs.setupDone) return false; setupBack?.invoke(); return true }
        if (menuMoving) { turnMenu(); return true }
        when (overlay) {
            Overlay.MENU -> { if (!qamInRail && !touched) { qamRail?.invoke(); qamInRail = true } else close(); return true }
            Overlay.SETTINGS -> { settingsBack(); return true }
            Overlay.TABS -> { close(); return true }
            Overlay.NONE -> {}
        }
        if (findOpen) { closeFind(); return true }
        val t = browser.tab ?: return false
        if (t.fullscreen) { t.session.exitFullScreen(); return true }
        if (t.canBack) { t.session.goBack(); return true }
        return false
    }

    /**
     * A held button: [onHold] runs after [ms] if it is still down. Released earlier, [onTap] runs instead. Returns true when
     * the event was taken.
     */
    private fun held(code: Int, down: Boolean, first: Boolean, ms: Long, onHold: () -> Unit, onTap: () -> Unit): Boolean {
        if (down) {
            if (first) {
                heldCode = code
                heldFired = false
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ if (heldCode == code) { heldFired = true; onHold() } }, ms)
            }
            return true
        }
        if (heldCode == code) {
            handler.removeCallbacksAndMessages(null)
            heldCode = 0
            if (!heldFired) onTap()
        }
        return true
    }

    /** Confirm in Wildfire's own screens: a tap clicks the focused item, holding runs its long-press action. */
    private fun confirmKey(ev: KeyEvent, down: Boolean, first: Boolean): Boolean = held(ev.keyCode, down, first, 550, {
        val lp = LongPress.current
        if (lp != null) Sounds.press(lp) else clickFocused(ev)
    }) { clickFocused(ev) }

    private fun clickFocused(ev: KeyEvent) {
        super.dispatchKeyEvent(translated(ev, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN))
        super.dispatchKeyEvent(translated(ev, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP))
    }

    /** The diagnostic line: the last button press, where it went and what had the focus. */
    var diagLine by mutableStateOf("Diagnostic line: press a button")
    private var diagMove = ""
    /** The button that ended the tour, until it is let go. */
    private var endedTour = 0
    private var diagHat = false

    override fun dispatchKeyEvent(ev: KeyEvent): Boolean {
        if (!pressing) FireController.onKey(ev)
        // another button ends the repeating of a held direction, not the direction itself (L1 and the D-pad steer the cursor)
        if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0 && ev.keyCode !in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            hatDownAt = 0L
            // on Wildfire's own screens the left stick moves the focus too; on a page it is the cursor, which goes on
            if ((!onPage || findOpen) && (lx != 0f || ly != 0f)) { skipLeft = true; lx = 0f; ly = 0f }
        }
        if (!prefs.diag) return handleKey(ev)
        val branch = when {
            splash -> "splash"
            padActive() -> "page (controller to the page)"
            touring -> "tour"
            dialog != null -> "dialog " + dialog!!::class.simpleName
            setup -> "setup"
            overlay != Overlay.NONE -> "panel " + overlay.name.lowercase()
            findOpen -> "find bar"
            browser.tab?.isStart != false -> "start page"
            else -> "page"
        }
        diagMove = ""
        val hat = diagHat
        diagHat = false
        val r = handleKey(ev)
        if (ev.action == KeyEvent.ACTION_DOWN) {
            val d = ev.device
            val from = when {
                hat -> "hat (D-pad as axes)"
                d == null -> "no device"
                else -> d.name + " src=0x" + Integer.toHexString(ev.source)
            }
            val focus = currentFocus?.javaClass?.simpleName ?: "none"
            diagLine = KeyEvent.keyCodeToString(ev.keyCode).removePrefix("KEYCODE_") + " from " + from + " · " + branch +
                " · handled=" + r + (if (diagMove.isNotEmpty()) " · move=$diagMove" else "") +
                " · view focus=" + focus + " · compose has focus=" + (composeView?.hasFocus() ?: false) +
                " · page view has focus=" + (geckoView?.hasFocus() ?: false) + " · touch mode=" + (composeView?.isInTouchMode ?: false)
        }
        return r
    }

    private fun handleKey(ev: KeyEvent): Boolean {
        val up = ev.action == KeyEvent.ACTION_UP
        // the second press closes when the button is let go: Wildfire only goes to the back, as with Home. Tabs, downloads and what plays go on
        if (leaveWith != 0 && ev.keyCode == leaveWith) {
            if (up) { leaveWith = 0; if (ev.flags and KeyEvent.FLAG_CANCELED == 0) { leaves++; moveTaskToBack(true) } }
            return true
        }
        // Android took the press away, as when another app comes over Wildfire: no tap
        if (up && heldCode == ev.keyCode && ev.flags and KeyEvent.FLAG_CANCELED != 0) { forgetPress(); return true }
        // Start ended the tour: holding it on and letting go of it are not for the page behind
        if (endedTour != 0 && ev.keyCode == endedTour) {
            if (up) endedTour = 0
            if (up || ev.repeatCount > 0) return true
        }
        val isBack = ev.keyCode == KeyEvent.KEYCODE_BACK || ev.keyCode == (if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B)
        if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0 && !isBack) closing = null
        // while "Press the button you use to confirm" is open, the next A or B press decides it, as in Hearth
        if (dialog is Dlg.LearnConfirm && (ev.keyCode == KeyEvent.KEYCODE_BUTTON_A || ev.keyCode == KeyEvent.KEYCODE_BUTTON_B)) {
            if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0) {
                Sounds.select()
                prefs.ownButtons()
                prefs.confirmRight = ev.keyCode == KeyEvent.KEYCODE_BUTTON_B
                updateLook()
                askLetter { toast("Confirm button set", ok = true) }
            }
            return true
        }
        // the swapped layout swaps X and Y too, as in Hearth
        val code = when {
            !look.confirmRight -> ev.keyCode
            ev.keyCode == KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y
            ev.keyCode == KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X
            else -> ev.keyCode
        }
        val down = ev.action == KeyEvent.ACTION_DOWN
        val first = down && ev.repeatCount == 0
        val confirm = if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        val back = if (look.confirmRight) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        val isDpad = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

        // the system's back gesture or key: the same as B
        if (code == KeyEvent.KEYCODE_BACK) {
            if (first) back(false, ev.keyCode)
            return true
        }
        if (!isController(ev) && !isDpad) return super.dispatchKeyEvent(ev)
        // any controller button off a page ends touch mode, so the focus ring shows and A presses the focused item
        if (ev.action == KeyEvent.ACTION_DOWN && !onPage && !padActive()) leaveTouchMode()
        // off a page (start page, setup, panels, dialogs) the D-pad belongs to Wildfire's own screen: if the page view still holds
        // Android's focus, it would swallow the D-pad, so it lets go and the screen takes the focus back
        if (isDpad && !onPage && geckoView?.hasFocus() == true) {
            geckoView?.clearFocus()
            window.decorView.findViewById<android.view.View>(android.R.id.content)?.let { root ->
                (root as? android.view.ViewGroup)?.getChildAt(0)?.requestFocus()
            }
        }
        // the logo animation: any button skips it
        if (splash) { if (first) skipSplash(); return true }
        if (!pressing && ev.device != null) touched = false

        if (menuMoving && dialog == null && !touring && !setup) {
            if (first && (code == KeyEvent.KEYCODE_BUTTON_SELECT || code == back)) turnMenu()
            return true
        }

        // web games: everything goes to the page, Select held for a second takes the controller back
        if (padActive()) {
            if (code == KeyEvent.KEYCODE_BUTTON_SELECT) {
                return held(code, down, first, 1000, {
                    padSuspended = true
                    toast("Wildfire has the controller again")
                    openMenu()
                }) { forwardToPage(KeyEvent(ev.downTime, ev.eventTime, KeyEvent.ACTION_DOWN, code, 0)); forwardToPage(KeyEvent(ev.downTime, ev.eventTime, KeyEvent.ACTION_UP, code, 0)) }
            }
            forwardToPage(ev)
            return true
        }

        if (touring) {
            when (code) {
                back -> { if (first) tourBack?.invoke(); return true }
                confirm -> { if (!down) clickFocused(ev); return true }
                KeyEvent.KEYCODE_BUTTON_START -> { if (first) { endedTour = ev.keyCode; skipTour() }; return true }
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> return true
            }
            return uiKey(ev)
        }

        if (dialog != null) return dialogKey(ev, code, down, first, confirm, back)

        // the setup moves like a panel: the D-pad and A, B goes one step back
        if (setup) {
            when (code) {
                back -> { if (first) back(true, ev.keyCode); return true }
                confirm -> return confirmKey(ev, down, first)
            }
            if (isDpad) return uiKey(ev)
            return true
        }

        when (code) {
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (first) when (overlay) {
                    Overlay.TABS -> close()
                    Overlay.NONE -> openTabs()
                    else -> {}
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                if (first) when (overlay) {
                    Overlay.MENU -> close()
                    Overlay.NONE -> openMenu()
                    else -> {}
                }
                return true
            }
        }

        if (overlay != Overlay.NONE) return overlayKey(ev, code, down, first, confirm, back)

        if (findOpen) {
            when (code) {
                back -> { if (first) closeFind(); return true }
                confirm -> { if (!down) clickFocused(ev); return true }
            }
            return uiKey(ev)
        }

        // the start page: Wildfire's own tiles, moved through like a panel
        if (browser.tab?.isStart != false) {
            when (code) {
                confirm -> return confirmKey(ev, down, first)
                back -> { if (first) back(true, ev.keyCode); return true }
                KeyEvent.KEYCODE_BUTTON_X -> { if (first) ask(Dlg.Address); return true }
                KeyEvent.KEYCODE_BUTTON_Y -> { if (first) ask(Dlg.Bookmarks); return true }
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
                KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR -> return true
            }
            return uiKey(ev)
        }

        return pageKey(ev, code, down, first, confirm, back, isDpad)
    }

    /** The Compose screen and its focus, so the D-pad can move through Wildfire's own screens directly. */
    var composeView: android.view.View? = null
    var focusManager: androidx.compose.ui.focus.FocusManager? = null

    /** The last press of the D-pad led nowhere, and it is still held or was not followed by one that did. */
    private var atEdge = false

    /**
     * The D-pad on Wildfire's own screens (start page, setup, tour, panels, dialogs): it moves the focus itself instead of handing
     * the key to Android, which on some handhelds gives it to the page view underneath, where it is lost. Other keys go on as before.
     */
    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
    private fun uiKey(ev: KeyEvent): Boolean {
        val dir = when (ev.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> androidx.compose.ui.focus.FocusDirection.Up
            KeyEvent.KEYCODE_DPAD_DOWN -> androidx.compose.ui.focus.FocusDirection.Down
            KeyEvent.KEYCODE_DPAD_LEFT -> androidx.compose.ui.focus.FocusDirection.Left
            KeyEvent.KEYCODE_DPAD_RIGHT -> androidx.compose.ui.focus.FocusDirection.Right
            else -> return super.dispatchKeyEvent(ev)
        }
        // a slider: the one of a dialog takes left and right, one being changed in the quick menu all four
        val across = dir == androidx.compose.ui.focus.FocusDirection.Left || dir == androidx.compose.ui.focus.FocusDirection.Right
        if ((sideways && across) || sliderCancel != null) return super.dispatchKeyEvent(ev)
        val fm = focusManager ?: return super.dispatchKeyEvent(ev)
        if (ev.action != KeyEvent.ACTION_DOWN) { atEdge = false; return true }
        val answered = Sounds.count
        if (geckoView?.hasFocus() == true) geckoView?.clearFocus()
        leaveTouchMode()
        val moved = runCatching { fm.moveFocus(dir) }
        diagMove = moved.exceptionOrNull()?.let { "error " + it.javaClass.simpleName } ?: if (moved.getOrDefault(false)) "yes" else "no"
        if (!moved.getOrDefault(false)) {
            // nothing had the focus yet: the first item takes it, as a first D-pad press does in Hearth
            val entered = runCatching { fm.moveFocus(androidx.compose.ui.focus.FocusDirection.Enter) }.getOrDefault(false)
            diagMove += if (entered) ", enter=yes" else ", enter=no"
        }
        // led nowhere: it sounds like the end, once, also while the direction is held
        val nowhere = Sounds.count == answered
        if (nowhere && !atEdge) Sounds.edge()
        atEdge = nowhere
        return true
    }

    /**
     * Android stays in "touch mode" after the screen was touched, and in touch mode nothing on Wildfire's own screens can take the
     * focus. A real key press would end it, but the Retroid's D-pad comes as hat movement, which Wildfire turns into key presses
     * itself, so Android never notices: this ends touch mode by hand and gives Wildfire's screen the focus.
     */
    private fun leaveTouchMode() {
        val v = composeView ?: return
        if (v.isInTouchMode) v.requestFocusFromTouch() else if (!v.hasFocus()) v.requestFocus()
    }

    private fun forwardToPage(ev: KeyEvent) {
        val v = geckoView ?: return
        if (ev.action == KeyEvent.ACTION_DOWN) v.onKeyDown(ev.keyCode, ev) else v.onKeyUp(ev.keyCode, ev)
    }

    private fun dialogKey(ev: KeyEvent, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int): Boolean {
        val d = dialog
        when (code) {
            back -> { if (first) back(true, ev.keyCode); return true }
            // on the address field A opens the keyboard; on a suggestion it opens that, like every other item
            confirm -> return if (d is Dlg.Address && !addressOnRow) held(ev.keyCode, down, first, 550, { addressKeyboard?.invoke() }) { addressKeyboard?.invoke() }
            else confirmKey(ev, down, first)
            KeyEvent.KEYCODE_BUTTON_X -> { if (first && (d is Dlg.Bookmarks || d is Dlg.History || d is Dlg.Downloads || d is Dlg.Passwords)) remove(); return true }
            KeyEvent.KEYCODE_BUTTON_Y -> { if (first && d is Dlg.Bookmarks) { Sounds.back(); dialog = null; bookmarkFolder = null }; return true }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val s = dialogScroll
                if ((d is Dlg.Changes || d is Dlg.About || (d is Dlg.Licences && d.open >= 0)) && s != null) { if (down) s(if (code == KeyEvent.KEYCODE_DPAD_UP) -1 else 1); return true }
            }
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (d is Dlg.Licences && down) dialogScroll?.invoke(if (code == KeyEvent.KEYCODE_BUTTON_L1) -1 else 1)
                return true
            }
            // Start goes to what was typed while typing an address, is "Done" in a list of several and the way out of "Press the button"; in every other dialog it does nothing
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (first && d is Dlg.Address && addressTyped.isNotBlank()) { Sounds.select(); go(addressTyped) }
                if (first && d is Dlg.Prompt && d.prompt is PagePrompt.Several) { Sounds.select(); answerPrompt(true) }
                // while it waits for the button that confirms, A and B are both the answer: Start is the way out
                if (first && d is Dlg.LearnConfirm) closeDialog()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR -> return true
        }
        return uiKey(ev)
    }

    private fun overlayKey(ev: KeyEvent, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int): Boolean {
        when (code) {
            back -> { if (first) back(true, ev.keyCode); return true }
            confirm -> return confirmKey(ev, down, first)
        }
        when (overlay) {
            Overlay.TABS -> when (code) {
                KeyEvent.KEYCODE_BUTTON_X -> { if (first) remove(); return true }
                KeyEvent.KEYCODE_BUTTON_Y -> { if (first) { Sounds.select(); newTab(tabsPrivate) }; return true }
                KeyEvent.KEYCODE_BUTTON_L1 -> { if (first) showPrivate(false); return true }
                KeyEvent.KEYCODE_BUTTON_R1 -> { if (first) showPrivate(true); return true }
            }
            Overlay.MENU -> when (code) {
                KeyEvent.KEYCODE_BUTTON_X -> { if (first && qamTab == QamTab.NOTIFICATIONS) remove(); return true }
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                    if (first) {
                        Sounds.tab()
                        val tabs = qamTabs
                        qamTab = tabs[(tabs.indexOf(qamTab) + (if (code == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1)).mod(tabs.size)]
                        qamRail?.invoke(); qamInRail = true
                    }
                    return true
                }
            }
            Overlay.SETTINGS -> when (code) {
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                    if (first) turnSettings(if (code == KeyEvent.KEYCODE_BUTTON_R1) 1 else -1)
                    return true
                }
            }
            Overlay.NONE -> {}
        }
        when (code) {
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR -> return true
        }
        return uiKey(ev)
    }

    private fun pageKey(ev: KeyEvent, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int, isDpad: Boolean): Boolean {
        val t = browser.tab ?: return true
        if (t.fullscreen && fullScreenKey(t, code, down, first, confirm, back)) return true
        if (isDpad) {
            if (shoulderHeld != 0 && dpadCursorAllowed()) {
                // D-pad cursor: the frame loop moves it while the direction is held
                if (down) dpadHeld += code else dpadHeld -= code
                showCursor()
                return true
            }
            if (down) {
                cursorVisible = false
                val backwards = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_LEFT
                pageKeyPress(t, KeyEvent.KEYCODE_TAB, if (backwards) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
                dpadWent(backwards)
            }
            return true
        }
        when (code) {
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> {
                shoulderHeld = if (down) shoulderHeld or bit(code) else shoulderHeld and bit(code).inv()
                return true
            }
            confirm, KeyEvent.KEYCODE_BUTTON_THUMBL -> {
                if (cursorVisible) {
                    if (first) touch(MotionEvent.ACTION_DOWN)
                    if (!down) touch(MotionEvent.ACTION_UP)
                } else if (code == confirm) {
                    return held(code, down, first, 550, {
                        // the focused link's long-press menu: the menu key, then Shift+F10, as a keyboard asks for it
                        val asked = SystemClock.uptimeMillis()
                        pageKeyPress(t, KeyEvent.KEYCODE_MENU, 0)
                        menuHandler.postDelayed({
                            if (contextAt < asked) pageKeyPress(t, KeyEvent.KEYCODE_F10, KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON)
                        }, 250)
                        menuHandler.postDelayed({ if (contextAt < asked) toast("Nothing here has a long-press menu") }, 700)
                    }) { pageKeyPress(t, KeyEvent.KEYCODE_ENTER, 0) }
                }
                return true
            }
            back -> { if (first) back(true, ev.keyCode); return true }
            KeyEvent.KEYCODE_BUTTON_X -> return held(code, down, first, 500, { Sounds.select(); openFind() }) { ask(Dlg.Address) }
            KeyEvent.KEYCODE_BUTTON_Y -> { if (first) ask(Dlg.Bookmarks); return true }
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> {
                val left = code == KeyEvent.KEYCODE_BUTTON_L2
                if (left) l2Down = down else r2Down = down
                if (first) {
                    if (l2Down && r2Down) zoomStep(0) else zoomStep(if (left) -1 else 1)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_THUMBR -> return held(code, down, first, 550, { turnBarsByHand() }) { t.session.panZoomController.scrollToTop(); pushed(-(BARS_WAY + 1) * barsSlide.unit) }
        }
        return true
    }

    /**
     * A video in full screen: A plays and pauses, left and right seek, up and down are Android's volume, B leaves. It goes through the
     * engine's own controls, never through the item the page has selected: that is often still the full-screen button, which a key
     * would press again. Where a page has no such controls, the keys go to the page. With the cursor showing A clicks, as on any page.
     */
    private fun fullScreenKey(t: Tab, code: Int, down: Boolean, first: Boolean, confirm: Int, back: Int): Boolean {
        val m = t.media
        fun can(feature: Long) = m != null && t.mediaCan and feature != 0L
        when (code) {
            back -> if (first) t.session.exitFullScreen()
            confirm -> when {
                cursorVisible -> return false
                !first -> {}
                can(if (t.playing) MediaSession.Feature.PAUSE else MediaSession.Feature.PLAY) -> if (t.playing) m?.pause() else m?.play()
                else -> pageKeyPress(t, KeyEvent.KEYCODE_SPACE, 0)
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> if (down) { if (can(MediaSession.Feature.SEEK_BACKWARD)) m?.seekBackward() else pageKeyPress(t, code, 0) }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) { if (can(MediaSession.Feature.SEEK_FORWARD)) m?.seekForward() else pageKeyPress(t, code, 0) }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> if (down) getSystemService(android.media.AudioManager::class.java)?.adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC,
                if (code == KeyEvent.KEYCODE_DPAD_UP) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI,
            )
            else -> return false
        }
        return true
    }

    private fun bit(code: Int) = if (code == KeyEvent.KEYCODE_BUTTON_L1) 1 else 2

    private fun pageKeyPress(t: Tab, code: Int, meta: Int) {
        val now = SystemClock.uptimeMillis()
        val input = t.session.textInput
        input.onKeyDown(code, KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        input.onKeyUp(code, KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val joystick = ev.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!joystick || ev.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(ev)
        if (padActive()) { geckoView?.onGenericMotionEvent(ev); return true }
        lx = dead(ev.getAxisValue(MotionEvent.AXIS_X)); ly = dead(ev.getAxisValue(MotionEvent.AXIS_Y))
        rx = dead(ev.getAxisValue(MotionEvent.AXIS_Z)); ry = dead(ev.getAxisValue(MotionEvent.AXIS_RZ))
        if (skipLeft) { if (lx == 0f && ly == 0f) skipLeft = false else { lx = 0f; ly = 0f } }
        if (skipRight) { if (rx == 0f && ry == 0f) skipRight = false else { rx = 0f; ry = 0f } }
        // a D-pad that reports itself as a hat: turn it into D-pad keys
        val hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X).let { if (abs(it) > 0.5f) sign(it).toInt() else 0 }
        val hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y).let { if (abs(it) > 0.5f) sign(it).toInt() else 0 }
        val ox = hatX.now; val oy = hatY.now
        if (hatX.read(hx)) { hatKey(ox, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, false); hatKey(hatX.now, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, true) }
        if (hatY.read(hy)) { hatKey(oy, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, false); hatKey(hatY.now, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, true) }
        if (lx != 0f || ly != 0f) cursorIdleSince = SystemClock.uptimeMillis()
        // a real tilt or D-pad press, not the stick's noise at rest
        if (touched && (lx != 0f || ly != 0f || rx != 0f || ry != 0f || hx != 0 || hy != 0)) touched = false
        return true
    }

    /** When the D-pad (as a hat) went down, when it repeats next, and how often it has repeated. */
    private var hatDownAt = 0L
    private var hatNext = 0L
    private var hatRepeat = 0

    /**
     * Whatever direction is held ends here: called when the keyboard opens or closes and when Wildfire loses the screen. The
     * release may go to the keyboard or to another app, and without it the focus would run on by itself.
     */
    fun releasePad() {
        val x = hatX.now; val y = hatY.now
        hatX.end(); hatY.end()
        hatKey(x, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, false)
        hatKey(y, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, false)
        hatDownAt = 0L
        dpadHeld.clear()
        l2Down = false; r2Down = false
        skipLeft = lx != 0f || ly != 0f
        skipRight = rx != 0f || ry != 0f
        lx = 0f; ly = 0f; rx = 0f; ry = 0f
    }

    private fun hatKey(v: Int, neg: Int, pos: Int, down: Boolean) {
        if (v == 0) return
        diagHat = true
        val now = SystemClock.uptimeMillis()
        if (down) { hatDownAt = now; hatNext = now + 380; hatRepeat = 0 }
        dispatchKeyEvent(KeyEvent(now, now, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, if (v < 0) neg else pos, 0))
    }

    private fun dead(v: Float) = if (abs(v) < 0.18f) 0f else v

    /** Where the page view starts inside the screen, and the screen's size, in pixels: set by the screen's layout. */
    var pageLeft = 0f
    var pageTop = 0f
    var screenW = 0f
    /** Where that screen starts in the window: beside a camera, when the phone is held sideways. */
    var rootLeft = 0f
    var rootTop = 0f
    var screenH = 0f
    /** The press that is held went to Wildfire's own bars, not to the page. */
    private var touchOnBars = false

    private fun showCursor() {
        if (!cursorVisible) {
            val v = geckoView
            if (v != null && (cursorX > v.width || cursorY > v.height)) { cursorX = v.width / 2f; cursorY = (seenTop() + seenEnd(v)) / 2f }
            cursorVisible = true
        }
        cursorIdleSince = SystemClock.uptimeMillis()
    }

    /** Called once a frame by the screen. [dt] in seconds. */
    fun frame(dt: Float) {
        val now = SystemClock.uptimeMillis()
        if (message != null && now > messageUntil) message = null
        if (closing.let { it != null && now >= it.until }) closing = null
        // one message at a time: what else there is to say waits
        if (closing == null) tellWaiting()
        // a new version: said once, and never over a video, the setup or the tour
        if (message == null && closing == null && !setup && !splash && !touring && !pip && browser.tab?.fullscreen != true) Updater.untold()?.let {
            Updater.tell(prefs)
            toast(newVersion(it), toDo = true, later = true)
        }
        zoomFrame(now)
        barsFrame(dt, now)
        val v = geckoView

        // a held D-pad keeps moving, as a key held on other controllers does: after a short pause, then faster the longer it is held.
        // The Retroid sends its D-pad as a hat, which says nothing more while it is held, so Wildfire repeats it itself
        val hatCode = when {
            hatY.now < 0 -> KeyEvent.KEYCODE_DPAD_UP
            hatY.now > 0 -> KeyEvent.KEYCODE_DPAD_DOWN
            hatX.now < 0 -> KeyEvent.KEYCODE_DPAD_LEFT
            hatX.now > 0 -> KeyEvent.KEYCODE_DPAD_RIGHT
            else -> 0
        }
        if (hatCode != 0 && hatDownAt != 0L && now >= hatNext) {
            hatRepeat++
            diagHat = true
            dispatchKeyEvent(KeyEvent(hatDownAt, now, KeyEvent.ACTION_DOWN, hatCode, hatRepeat))
            hatNext = now + if (now - hatDownAt > 1500) 55 else 110
        }

        // the sticks wait too while the quick menu is on its way
        if (menuMoving && dialog == null) return
        if (!onPage || findOpen) {
            // in panels and on the start page the left stick moves the focus, like the D-pad
            stickNavigate(now)
            return
        }
        if (padActive()) { hintsUp = false; return }
        val t = browser.tab ?: return
        if (v == null) return

        // the cursor: left stick, or the D-pad while L1 or R1 is held
        var mx = lx; var my = ly
        if (dpadHeld.isNotEmpty()) {
            if (KeyEvent.KEYCODE_DPAD_LEFT in dpadHeld) mx -= 0.7f
            if (KeyEvent.KEYCODE_DPAD_RIGHT in dpadHeld) mx += 0.7f
            if (KeyEvent.KEYCODE_DPAD_UP in dpadHeld) my -= 0.7f
            if (KeyEvent.KEYCODE_DPAD_DOWN in dpadHeld) my += 0.7f
            if (shoulderHeld == 0) dpadHeld.clear()
        }
        if (mx != 0f || my != 0f) {
            showCursor()
            byDpad = false
            dpadLinks = null
            val speed = (700f + 450f * prefs.cursorSpeed) * resources.displayMetrics.density / 2.5f
            // a light tilt moves slowly for precise aiming, a full tilt fast
            cursorX += mx * abs(mx) * speed * dt
            cursorY += my * abs(my) * speed * dt
            // with the bars there the cursor moves over them too, to press their buttons; with them away it stays on the page
            val all = !barsGone && screenH > 0f
            val least = if (all) -pageTop else seenTop()
            val most = (if (all) screenH - pageTop else seenEnd(v)) - 1f
            val over = cursorY - cursorY.coerceIn(least, maxOf(least, most))
            cursorY -= over
            cursorX = if (all) cursorX.coerceIn(-pageLeft, screenW - pageLeft - 1f) else cursorX.coerceIn(0f, v.width - 1f)
            // pushed on at the edge it scrolls
            if (over != 0f) { scroll(t, 0f, over); pushed(over) }
            if (onPageView(v)) hover(v)
        } else if (cursorVisible && now - cursorIdleSince > 4000 && touchDown == 0L) {
            cursorVisible = false
        }

        hintsUp = cursorVisible && (now - cursorIdleSince < HINTS_STAY || onHints(v))

        // scrolling: right stick, further tilt scrolls faster, and held all the way it gets faster and faster
        if (rx != 0f || ry != 0f) {
            val speed = (900f + 700f * prefs.scrollSpeed) * resources.displayMetrics.density / 2.5f * scrollPace.times(rx, ry, now)
            byDpad = false
            wheel(v, rx * abs(rx) * speed * dt, ry * abs(ry) * speed * dt)
            if (abs(ry) >= abs(rx)) pushed(ry * abs(ry) * speed * dt)
        }
    }

    /** What the bars leave of the page, in the page's pixels. */
    private fun seenTop() = if (barsSlide.on) maxOf(0f, barsSlide.seenTop - barsSlide.pageTop) else 0f
    private fun seenEnd(v: GeckoView) = if (barsSlide.on) minOf(v.height.toFloat(), barsSlide.seenEnd - barsSlide.pageTop) else v.height.toFloat()

    private fun onPageView(v: GeckoView) = cursorX >= 0f && cursorY >= seenTop() && cursorX < v.width && cursorY < seenEnd(v) && !onHints(v)

    /** On the hints that lie over the page: a press there is theirs, not the page's. */
    private fun onHints(v: GeckoView) = hintsOver > 0f && cursorY >= seenEnd(v) - hintsOver

    /**
     * Right stick: turns like a mouse wheel over the cursor (or the middle of the page), so a pop-up or box with its own scrolling
     * scrolls when the pointer is over it, and the page everywhere else.
     */
    private fun wheel(v: GeckoView, dx: Float, dy: Float) {
        val x = if (cursorVisible && onPageView(v)) cursorX else v.width / 2f
        val y = if (cursorVisible && onPageView(v)) cursorY else (seenTop() + seenEnd(v)) / 2f
        val f = android.view.ViewConfiguration.get(this).scaledVerticalScrollFactor.coerceAtLeast(1f)
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x; this.y = y
            setAxisValue(MotionEvent.AXIS_VSCROLL, -dy / f)
            setAxisValue(MotionEvent.AXIS_HSCROLL, dx / f)
        })
        val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 1, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
        val used = v.dispatchGenericMotionEvent(ev)
        ev.recycle()
        if (!used) browser.tab?.let { scroll(it, dx, dy) }
    }

    private fun scroll(t: Tab, dx: Float, dy: Float) {
        t.session.panZoomController.scrollBy(
            ScreenLength.fromPixels(dx.toDouble()), ScreenLength.fromPixels(dy.toDouble()), PanZoomController.SCROLL_BEHAVIOR_AUTO,
        )
    }

    private fun stickNavigate(now: Long) {
        val dir = when {
            ly < -0.6f && abs(ly) >= abs(lx) -> KeyEvent.KEYCODE_DPAD_UP
            ly > 0.6f && abs(ly) >= abs(lx) -> KeyEvent.KEYCODE_DPAD_DOWN
            lx < -0.6f -> KeyEvent.KEYCODE_DPAD_LEFT
            lx > 0.6f -> KeyEvent.KEYCODE_DPAD_RIGHT
            else -> 0
        }
        if (dir == 0) { stickDir = 0; return }
        if (dir != stickDir) { stickDir = dir; stickNext = now + 380 } else if (now < stickNext) return else stickNext = now + 110
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, dir, 0))
        dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, dir, 0))
    }

    /** A touch at the cursor: down when the button goes down, up when it comes up, so pressing and holding works too. */
    private fun touch(action: Int) {
        val v = geckoView ?: return
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) { stopZoom(); touchDown = now; touchOnBars = !onPageView(v) }
        if (touchDown == 0L) return
        if (touchOnBars) {
            // the bars are Wildfire's own: the press goes to the screen at the cursor, as a finger would
            val root = (window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content))?.getChildAt(0)
            val loc = IntArray(2)
            v.getLocationInWindow(loc)
            val rl = IntArray(2)
            root?.getLocationInWindow(rl)
            val ev = MotionEvent.obtain(touchDown, now, action, cursorX + loc[0] - rl[0], cursorY + loc[1] - rl[1], 0)
            ev.source = InputDevice.SOURCE_TOUCHSCREEN
            root?.dispatchTouchEvent(ev)
            ev.recycle()
            if (action == MotionEvent.ACTION_UP) { touchDown = 0L; touchOnBars = false }
            cursorIdleSince = now
            return
        }
        val ev = MotionEvent.obtain(touchDown, now, action, cursorX, cursorY, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        ownTouch = true
        v.dispatchTouchEvent(ev)
        ownTouch = false
        ev.recycle()
        if (action == MotionEvent.ACTION_UP) touchDown = 0L
        cursorIdleSince = now
    }

    /** Tells the page where the cursor is, so menus that open on hover open. */
    private fun hover(v: GeckoView) {
        val now = SystemClock.uptimeMillis()
        if (touchOnBars || !onPageView(v)) return
        if (touchDown != 0L) {
            val ev = MotionEvent.obtain(touchDown, now, MotionEvent.ACTION_MOVE, cursorX, cursorY, 0)
            ev.source = InputDevice.SOURCE_TOUCHSCREEN
            ownTouch = true
            v.dispatchTouchEvent(ev)
            ownTouch = false
            ev.recycle()
            return
        }
        val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_MOVE, cursorX, cursorY, 0)
        ev.source = InputDevice.SOURCE_MOUSE
        v.dispatchGenericMotionEvent(ev)
        ev.recycle()
    }
}

/** The part of a picture of the page that is [high] pixels high and begins [top] below the upper edge of its view, which is [of] high. */
internal fun seenPart(page: Bitmap, top: Int, high: Int, of: Int): Bitmap {
    val k = page.height.toFloat() / of
    val y = (top * k).roundToInt().coerceIn(0, page.height - 1)
    return Bitmap.createBitmap(page, 0, y, page.width, (high * k).roundToInt().coerceIn(1, page.height - y))
}
