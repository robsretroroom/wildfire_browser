package app.hearth.wildfire

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebResponse

/** The one Firefox engine of the app. Android allows only one per process. */
object Engine {
    private var runtime: GeckoRuntime? = null

    /** uBlock Origin, put into the APK by the build (see .github/workflows/build.yml). */
    private const val UBLOCK_ID = "uBlock0@raymondhill.net"
    private const val UBLOCK_PATH = "resource://android/assets/extensions/ublock/"

    /** Whether uBlock Origin is running: null while it is starting, then true or false. */
    var adBlocker by mutableStateOf<Boolean?>(null)
        private set

    fun get(ctx: Context, prefs: Prefs): GeckoRuntime {
        runtime?.let { return it }
        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(blocking(prefs.protection))
            .preferredColorScheme(if (prefs.darkSites) GeckoRuntimeSettings.COLOR_SCHEME_DARK else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
            .automaticFontSizeAdjustment(false)
            .fontSizeFactor(prefs.textSize / 100f)
            .aboutConfigEnabled(false)
            .build()
        val r = GeckoRuntime.create(ctx.applicationContext, settings)
        runtime = r
        installAdBlocker(ctx, r)
        return r
    }

    private fun blocking(level: Int): ContentBlocking.Settings {
        val strict = level == 1
        return ContentBlocking.Settings.Builder()
            .antiTracking(if (strict) ContentBlocking.AntiTracking.STRICT else ContentBlocking.AntiTracking.DEFAULT)
            .enhancedTrackingProtectionLevel(if (strict) ContentBlocking.EtpLevel.STRICT else ContentBlocking.EtpLevel.DEFAULT)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .build()
    }

    fun applyProtection(prefs: Prefs) {
        val r = runtime ?: return
        val s = r.settings.contentBlocking
        val strict = prefs.protection == 1
        s.setAntiTracking(if (strict) ContentBlocking.AntiTracking.STRICT else ContentBlocking.AntiTracking.DEFAULT)
        s.setEnhancedTrackingProtectionLevel(if (strict) ContentBlocking.EtpLevel.STRICT else ContentBlocking.EtpLevel.DEFAULT)
    }

    fun applyLook(prefs: Prefs) {
        val r = runtime ?: return
        r.settings.setPreferredColorScheme(if (prefs.darkSites) GeckoRuntimeSettings.COLOR_SCHEME_DARK else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
        r.settings.setFontSizeFactor(prefs.textSize / 100f)
    }

    private fun installAdBlocker(ctx: Context, r: GeckoRuntime) {
        val bundled = runCatching { ctx.assets.list("extensions/ublock")?.isNotEmpty() == true }.getOrDefault(false)
        if (!bundled) { adBlocker = false; return }
        r.webExtensionController.ensureBuiltIn(UBLOCK_PATH, UBLOCK_ID).accept(
            { adBlocker = true },
            { e -> Log.w("Wildfire", "uBlock Origin did not start", e); adBlocker = false },
        )
    }

    /** Cookies, site data, cache and history: everything a site could remember. */
    fun clearData(): GeckoResult<Void>? = runtime?.storageController?.clearData(StorageController.ClearFlags.ALL)
}

/** One tab: a page of Firefox's engine, and what the screens show about it. */
class Tab(val session: GeckoSession, val private: Boolean) {
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var progress by mutableIntStateOf(100)
    /** Trackers blocked on this page. */
    var blocked by mutableIntStateOf(0)
    var desktop by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)
    /** Nothing loaded yet: the start page shows instead. */
    val isStart get() = url.isEmpty() || url == "about:blank"
    val label get() = title.ifBlank { host(url).ifBlank { "New tab" } }
}

fun host(url: String): String = runCatching { android.net.Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

/** What was typed in the address bar: an address, or words to search for. */
fun toUrl(typed: String, prefs: Prefs): String {
    val t = typed.trim()
    if (t.isEmpty()) return ""
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t) || t.startsWith("about:")) return t
    val looksLikeHost = !t.contains(' ') && (t.contains('.') || t.startsWith("localhost")) && !t.endsWith('.')
    return if (looksLikeHost) "https://$t" else prefs.searchUrl(t)
}

/** All open tabs, and which one is shown. */
class Browser(private val ctx: Context, private val prefs: Prefs, private val events: Events) {
    interface Events {
        fun onPrompt(tab: Tab, prompt: PagePrompt)
        fun onMessage(text: String)
        fun onFullscreen(on: Boolean)
    }

    val runtime: GeckoRuntime = Engine.get(ctx, prefs)
    val tabs = mutableStateListOf<Tab>()
    var current by mutableIntStateOf(0)
    val tab: Tab? get() = tabs.getOrNull(current)

    fun restore() {
        val saved = prefs.openTabs.lines().filter { it.isNotBlank() }
        saved.forEach { open(it, private = false, show = false) }
        if (tabs.isEmpty()) open("", private = false, show = false)
        current = prefs.currentTab.coerceIn(0, tabs.lastIndex)
    }

    fun save() {
        prefs.openTabs = tabs.filter { !it.private && !it.isStart }.joinToString("\n") { it.url }
        val normal = tabs.filter { !it.private }
        prefs.currentTab = normal.indexOf(tab).coerceAtLeast(0)
    }

    private fun newSession(private: Boolean, desktop: Boolean = false): GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(private)
            .userAgentMode(if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .build(),
    )

    /** Opens a tab and, with [show], switches to it. An empty [url] shows the start page. */
    fun open(url: String, private: Boolean, show: Boolean = true, at: Int = tabs.size): Tab {
        val s = newSession(private)
        val t = Tab(s, private)
        attach(t)
        s.open(runtime)
        val i = at.coerceIn(0, tabs.size)
        tabs.add(i, t)
        if (show) current = i else if (i <= current && tabs.size > 1) current++
        if (url.isNotEmpty()) { t.url = url; s.loadUri(url) }
        return t
    }

    fun close(t: Tab) {
        val i = tabs.indexOf(t)
        if (i < 0) return
        tabs.removeAt(i)
        t.session.close()
        if (current > i) current--
        if (tabs.isEmpty()) open("", private = false) else current = current.coerceIn(0, tabs.lastIndex)
    }

    fun load(t: Tab, typed: String) {
        val url = toUrl(typed, prefs)
        if (url.isEmpty()) return
        t.url = url
        t.session.loadUri(url)
    }

    fun setDesktop(t: Tab, on: Boolean) {
        t.desktop = on
        t.session.settings.setUserAgentMode(if (on) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        t.session.settings.setViewportMode(if (on) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
        t.session.reload()
    }

    fun closeAll() {
        tabs.forEach { it.session.close() }
        tabs.clear()
    }

    private fun attach(t: Tab) {
        val s = t.session
        s.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                t.url = url.orEmpty()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { t.canBack = canGoBack }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { t.canForward = canGoForward }

            // a link that wants a new window opens in a new tab next to this one
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val s2 = newSession(t.private)
                val t2 = Tab(s2, t.private)
                attach(t2)
                t2.url = uri
                tabs.add((tabs.indexOf(t) + 1).coerceIn(0, tabs.size), t2)
                current = tabs.indexOf(t2)
                return GeckoResult.fromValue(s2)
            }
        }
        s.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) { t.progress = 5; t.blocked = 0 }
            override fun onPageStop(session: GeckoSession, success: Boolean) { t.progress = 100 }
            override fun onProgressChange(session: GeckoSession, progress: Int) { t.progress = progress }
        }
        s.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) { t.title = title.orEmpty() }
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                t.fullscreen = fullScreen
                events.onFullscreen(fullScreen)
            }
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                events.onMessage("Downloads come in a later version")
            }
            override fun onCrash(session: GeckoSession) {
                events.onMessage("The page crashed")
                session.open(runtime)
            }
        }
        s.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) { t.blocked++ }
        }
        s.promptDelegate = Prompts(t, events)
    }
}
