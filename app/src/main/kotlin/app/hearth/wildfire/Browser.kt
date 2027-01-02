package app.hearth.wildfire

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.TranslationsController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
import org.mozilla.geckoview.WebResponse

/** The one Firefox engine of the app. Android allows only one per process. */
object Engine {
    var runtime: GeckoRuntime? = null
        private set

    /** uBlock Origin, put into the APK by the build as its signed release (see .github/workflows/build.yml). */
    private const val UBLOCK_ID = "uBlock0@raymondhill.net"
    private const val UBLOCK_XPI = "resource://android/assets/extensions/ublock.xpi"
    private var ublock: WebExtension? = null

    /** Whether uBlock Origin is running: null while it is starting, then true or false. */
    var adBlocker by mutableStateOf<Boolean?>(null)
        private set
    /** Why uBlock Origin is not running, when it could not start. */
    var adBlockError by mutableStateOf<String?>(null)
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
        r.settings.setForceUserScalableEnabled(prefs.zoomEverywhere)
        r.settings.setLoginAutofillEnabled(prefs.savePasswords)
        Passwords.load(ctx.applicationContext, prefs)
        r.autocompleteStorageDelegate = Passwords
        r.webNotificationDelegate = object : WebNotificationDelegate {
            override fun onShowNotification(notification: WebNotification) { SiteNotifications.show(ctx.applicationContext, notification) }
            override fun onCloseNotification(notification: WebNotification) { SiteNotifications.close(ctx.applicationContext, notification) }
        }
        installAdBlocker(ctx, r, prefs)
        ScrollScript.log = prefs.diag
        ScrollScript.start(r)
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
        r.settings.setForceUserScalableEnabled(prefs.zoomEverywhere)
        r.settings.setLoginAutofillEnabled(prefs.savePasswords)
        Passwords.enabled = prefs.savePasswords
    }

    /**
     * Installs uBlock Origin the way Firefox installs an add-on, from its signed file in the app, once; later starts find it
     * installed. A newer copy in a newer Wildfire replaces the older one. (As a built-in extension Firefox refuses it as invalid.)
     */
    private fun installAdBlocker(ctx: Context, r: GeckoRuntime, prefs: Prefs) {
        val c = r.webExtensionController
        c.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension, permissions: Array<String>, origins: Array<String>, dataCollectionPermissions: Array<String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse>? =
                GeckoResult.fromValue(WebExtension.PermissionPromptResponse(extension.id == UBLOCK_ID, true, false))

            // a newer uBlock Origin may ask for new permissions; only uBlock Origin is ever updated
            override fun onUpdatePrompt(
                extension: WebExtension, permissions: Array<String>, origins: Array<String>, dataCollectionPermissions: Array<String>,
            ): GeckoResult<AllowOrDeny>? = GeckoResult.fromValue(if (extension.id == UBLOCK_ID) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
        }
        val bundled = runCatching { ctx.assets.open("extensions/ublock.xpi").close(); true }.getOrDefault(false)
        val want = runCatching { ctx.assets.open("extensions/ublock.version").bufferedReader().use { it.readText().trim() } }.getOrDefault("")
        fun fail(e: Throwable?) {
            Log.w("Wildfire", "uBlock Origin did not start", e)
            adBlocker = false
            adBlockError = e?.message?.removePrefix("Unexpected error: ")?.take(120) ?: "Unknown error"
        }
        fun install() {
            c.install(UBLOCK_XPI).accept({ ext -> if (ext != null) ready(c, ext, prefs) else fail(null) }, { e -> fail(e) })
        }
        c.list().accept({ list ->
            val have = list?.firstOrNull { it.id == UBLOCK_ID }
            when {
                have != null && (!bundled || want.isEmpty() || !Updater.isNewer(want, have.metaData.version)) -> ready(c, have, prefs)
                bundled -> install()
                else -> { adBlocker = false; adBlockError = "Not in this build" }
            }
        }, { e -> if (bundled) install() else fail(e) })
    }

    private fun ready(c: WebExtensionController, ext: WebExtension, prefs: Prefs) {
        ublock = ext
        adBlockError = null
        if (!ext.metaData.allowedInPrivateBrowsing) c.setAllowedInPrivateBrowsing(ext, true).accept({ it?.let { e -> ublock = e } }, { })
        val on = ext.metaData.enabled
        if (on != prefs.adBlock) setAdBlock(prefs.adBlock) else adBlocker = on
        checkAdBlockUpdate(prefs)
    }

    /** The installed uBlock Origin version, for Settings. */
    val adBlockVersion: String? get() = ublock?.metaData?.version

    /**
     * Between Wildfire versions: once a day, looks for a newer uBlock Origin on its GitHub releases (where the build takes it
     * from) and installs it the same way. Its filter lists update themselves anyway.
     */
    fun checkAdBlockUpdate(prefs: Prefs, force: Boolean = false, done: ((String, Boolean?) -> Unit)? = null) {
        val now = System.currentTimeMillis()
        if (!force && now - (prefs.addonChecked.toLongOrNull() ?: 0L) < 24 * 3600_000L) return
        val have = ublock ?: run { done?.invoke("uBlock Origin is not running. Open Wildfire again", false); return }
        prefs.addonChecked = now.toString()
        Net.get("https://api.github.com/repos/gorhill/uBlock/releases/latest", mapOf("Accept" to "application/vnd.github+json")) { bytes ->
            val rel = runCatching { org.json.JSONObject(String(bytes ?: ByteArray(0))) }.getOrNull()
            if (rel == null) { done?.invoke("GitHub can't be reached. Try again later", false); return@get }
            val tag = rel.optString("tag_name")
            val assets = rel.optJSONArray("assets")
            var url: String? = null
            if (assets != null) for (i in 0 until assets.length()) {
                val name = assets.getJSONObject(i).optString("name")
                if (name.endsWith(".firefox.signed.xpi")) { url = assets.getJSONObject(i).optString("browser_download_url"); break }
            }
            val c = runtime?.webExtensionController
            if (url == null || c == null || tag.isEmpty() || !Updater.isNewer(tag, have.metaData.version)) {
                done?.invoke("uBlock Origin ${have.metaData.version} is the newest", null); return@get
            }
            c.install(url).accept({ ext ->
                if (ext != null) { ready(c, ext, prefs); done?.invoke("uBlock Origin updated to ${ext.metaData.version}", true) }
            }, { e -> Log.w("Wildfire", "uBlock Origin update failed", e); done?.invoke("uBlock Origin was not updated. Try again later", false) })
        }
    }

    /** Turns uBlock Origin on or off, as Firefox's add-on switch does. */
    fun setAdBlock(on: Boolean) {
        val c = runtime?.webExtensionController ?: return
        val ext = ublock ?: return
        val r = if (on) c.enable(ext, WebExtensionController.EnableSource.USER) else c.disable(ext, WebExtensionController.EnableSource.USER)
        r.accept({ e -> if (e != null) ublock = e; adBlocker = on }, { e -> Log.w("Wildfire", "uBlock Origin switch failed", e); adBlockError = e?.message?.take(120) })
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
    /** The last page did not load to its end: the ember goes out instead of lighting up. */
    var failed by mutableStateOf(false)
    /** Counts what turned out to be a file: that is no page, so the ember in the address bar starts anew. */
    var files by mutableIntStateOf(0)
    /** Trackers blocked on this page. */
    var blocked by mutableIntStateOf(0)
    var desktop by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)
    /** The engine's own controls of the video or sound playing here, or null; what they can do ([MediaSession.Feature]); and whether it plays. */
    var media: MediaSession? = null
    var mediaCan = 0L
    var playing = false
    /** A small picture of the page, for the tab panel. */
    var thumb by mutableStateOf<ImageBitmap?>(null)
    /** An app that can open this page, such as a video app: its name and how to start it. */
    var app by mutableStateOf<Pair<String, Intent>?>(null)
    /** How far down the page is scrolled, in pixels, and the engine's zoom there. */
    var scrollY = 0f
    var scrollZoom = 0f
    /** What its scroll bar shows. */
    val bar = PageBar()
    /** How big the page is, as the engine measures it: 1 = as it came. L2 and R2, pinching and a double tap all count. */
    var zoom by mutableStateOf(1f)
    /** As big as it gets, in the same measure. */
    var zoomMost by mutableStateOf(PageZoom.MOST)
    /** What 100% is here. */
    var measure: PageZoom? = null
    /** [zoomMost] as the engine has it, without a place where the page stopped before. */
    internal var engineMost = PageZoom.MOST
    /** The page's language as Firefox detected it, and the language to translate into ("en", "de" …). */
    var pageLang by mutableStateOf<String?>(null)
    var userLang by mutableStateOf<String?>(null)
    /** Shown in [userLang] instead of its own language. */
    var translated by mutableStateOf(false)
    /** Nothing loaded yet: the start page shows instead. */
    val isStart get() = url.isEmpty() || url == "about:blank"
    val loading get() = progress < 100 && !isStart
    val label get() = title.ifBlank { host(url).ifBlank { "New tab" } }
}

fun host(url: String): String = runCatching { Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

/** What was typed in the address bar: an address, or words to search for. */
fun toUrl(typed: String, prefs: Prefs): String {
    val t = typed.trim()
    if (t.isEmpty()) return ""
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t) || t.startsWith("about:")) return t
    val looksLikeHost = !t.contains(' ') && (t.contains('.') || t.startsWith("localhost")) && !t.endsWith('.')
    return if (looksLikeHost) "https://$t" else prefs.searchUrl(t)
}

/** Addresses that Firefox opens itself. Everything else (mailto:, tel:, intent:, market: …) goes to the app that handles it. */
private val webSchemes = setOf("http", "https", "about", "data", "blob", "file", "javascript", "moz-extension", "resource", "view-source", "chrome")

/** What a page can ask to use. */
enum class SitePermission(val question: String) {
    LOCATION("know your location"),
    NOTIFICATIONS("send you notifications"),
    CAMERA("use your camera"),
    MICROPHONE("use your microphone"),
    CAMERA_AND_MICROPHONE("use your camera and microphone"),
    STORAGE("keep its data on this device"),
    PROTECTED_MEDIA("play protected videos (DRM)"),
    COOKIES("use its cookies on other sites"),
    VR("use virtual reality devices"),
}

/** All open tabs, and which one is shown. */
class Browser(private val ctx: Context, private val prefs: Prefs, private val events: Events) {
    interface Events {
        fun onPrompt(tab: Tab, prompt: PagePrompt)
        fun onMessage(text: String, ok: Boolean? = null)
        fun onFullscreen(on: Boolean)
        fun onDownload(tab: Tab, response: WebResponse)
        /** A long press on a link, picture, video or sound: the long-press menu. */
        fun onContextMenu(tab: Tab, element: GeckoSession.ContentDelegate.ContextElement)
        fun onPermission(tab: Tab, what: SitePermission, answer: (Boolean) -> Unit)
        fun onAndroidPermissions(permissions: Array<String>, callback: GeckoSession.PermissionDelegate.Callback)
        fun onExternal(tab: Tab, uri: String)
        /** The page stands [y] pixels from its top now; [byPlayer]: scrolling or a pinch did it, not the page. */
        fun onMoved(tab: Tab, y: Float, zoomed: Boolean, byPlayer: Boolean)
        /** The engine wants the bars there ([show]: the page became too short to scroll) or away (they cover the field typed in). */
        fun onBars(tab: Tab, show: Boolean)
        /** The engine shows the page at [value] screen pixels for one CSS pixel; [byPlayer]: a pinch or a double tap did it. */
        fun onZoom(tab: Tab, value: Float, byPlayer: Boolean)
        fun onPageStarts(tab: Tab)
        fun onPagePaints(tab: Tab)
        fun onPageStops(tab: Tab)
        fun onFiles(mimeTypes: Array<String>?, multiple: Boolean, done: (List<Uri>?) -> Unit)
        fun context(): Context
    }

    val runtime: GeckoRuntime = Engine.get(ctx, prefs)
    val tabs = mutableStateListOf<Tab>()
    var current by mutableIntStateOf(0)
    val tab: Tab? get() = tabs.getOrNull(current)

    fun restore() {
        val saved = prefs.openTabs.lines().filter { it.isNotBlank() }
        saved.forEach { open(it, private = false, show = false) }
        if (tabs.isEmpty()) open(prefs.homepage, private = false, show = false)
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
        val desktop = prefs.isDesktop(host(url))
        val s = newSession(private, desktop)
        val t = Tab(s, private)
        t.desktop = desktop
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
        if (tabs.isEmpty()) open(prefs.homepage, private = false) else current = current.coerceIn(0, tabs.lastIndex)
    }

    fun load(t: Tab, typed: String) {
        val url = toUrl(typed, prefs)
        if (url.isEmpty()) return
        t.url = url
        t.session.loadUri(url)
    }

    private fun applyDesktop(t: Tab, on: Boolean) {
        t.desktop = on
        t.session.settings.setUserAgentMode(if (on) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
        t.session.settings.setViewportMode(if (on) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
    }

    /** Desktop site for this tab, remembered for the site. */
    fun setDesktop(t: Tab, on: Boolean) {
        applyDesktop(t, on)
        if (!t.private) prefs.setDesktop(host(t.url), on)
        t.session.reload()
    }

    /**
     * Translates the page on this device with Firefox's own translation models: nothing is sent to a server. The first
     * time a language is used, its model is downloaded (a few MB). [say] gets lines to show.
     */
    fun translate(t: Tab, say: Say) {
        val st = t.session.sessionTranslation ?: return say("This page can't be translated. Reload it first", false, false)
        if (t.translated) {
            st.restoreOriginalPage().accept({ t.translated = false; say("Showing the original", true, false) }, { e -> Log.w("Wildfire", "The original failed", e); say("Reload the page to see the original", false, false) })
            return
        }
        val from = t.pageLang
        val to = t.userLang ?: java.util.Locale.getDefault().language
        if (from == null) return say("The language isn't known yet. Try again in a moment", false, false)
        if (from.substringBefore('-') == to.substringBefore('-')) return say("This page is already in your language", null, false)
        val options = TranslationsController.SessionTranslation.TranslationOptions.Builder().downloadModel(true).build()
        say("Translating… the first time takes longer", null, false)
        st.translate(from, to, options).accept({ t.translated = true; say("Translated", true, false) }, { e ->
            Log.w("Wildfire", "Translation failed", e)
            say("The page could not be translated. Try again", false, false)
        })
    }

    fun closeAll() {
        tabs.forEach { it.session.close() }
        tabs.clear()
    }

    /** The apps, other than browsers, that open [url] themselves. Empty for most pages. */
    private fun appFor(url: String): Pair<String, Intent>? {
        val pm = ctx.packageManager
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        val handlers = runCatching { pm.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull().orEmpty()
        if (handlers.isEmpty()) return null
        val browsers = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.invalid/")).addCategory(Intent.CATEGORY_BROWSABLE), PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull().orEmpty().map { it.activityInfo.packageName }.toSet()
        val app = handlers.firstOrNull { it.activityInfo.packageName != ctx.packageName && it.activityInfo.packageName !in browsers } ?: return null
        val name = runCatching { app.loadLabel(pm).toString() }.getOrDefault(app.activityInfo.packageName)
        return name to Intent(view).setPackage(app.activityInfo.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun attach(t: Tab) {
        val s = t.session
        ScrollScript.listen(t)
        s.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                t.url = url.orEmpty()
                t.measure?.moved(t.url)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { t.canBack = canGoBack }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { t.canForward = canGoForward }

            override fun onLoadRequest(session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny>? {
                val uri = request.uri
                val scheme = uri.substringBefore(':').lowercase()
                if (scheme !in webSchemes) {
                    events.onExternal(t, uri)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (scheme == "http" || scheme == "https") {
                    // a site shown as on a computer stays so; the setting goes with the site, not the tab
                    val wantDesktop = prefs.isDesktop(host(uri))
                    if (wantDesktop != t.desktop) applyDesktop(t, wantDesktop)
                    t.app = if (prefs.openInApps && request.hasUserGesture && !request.isRedirect) appFor(uri) else null
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            // a link that wants a new window opens in a new tab next to this one
            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val s2 = newSession(t.private, prefs.isDesktop(host(uri)))
                val t2 = Tab(s2, t.private)
                attach(t2)
                t2.url = uri
                tabs.add((tabs.indexOf(t) + 1).coerceIn(0, tabs.size), t2)
                current = tabs.indexOf(t2)
                return GeckoResult.fromValue(s2)
            }
        }
        s.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) { t.failed = false; t.progress = 5; t.blocked = 0; t.translated = false; t.pageLang = null; events.onPageStarts(t) }
            override fun onPageStop(session: GeckoSession, success: Boolean) { t.failed = !success; t.progress = 100; events.onPageStops(t) }
            override fun onProgressChange(session: GeckoSession, progress: Int) { t.progress = progress }
        }
        s.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                t.title = title.orEmpty()
                if (!t.private) History.setTitle(t.url, t.title)
            }
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                t.fullscreen = fullScreen
                events.onFullscreen(fullScreen)
            }
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) { t.files++; events.onDownload(t, response) }
            override fun onFirstContentfulPaint(session: GeckoSession) { events.onPagePaints(t) }
            override fun onShowDynamicToolbar(geckoSession: GeckoSession) { events.onBars(t, true) }
            override fun onHideDynamicToolbar(geckoSession: GeckoSession) { events.onBars(t, false) }
            override fun onCloseRequest(session: GeckoSession) { close(t) }
            override fun onContextMenu(session: GeckoSession, screenX: Int, screenY: Int, element: GeckoSession.ContentDelegate.ContextElement) {
                events.onContextMenu(t, element)
            }
            override fun onCrash(session: GeckoSession) {
                events.onMessage("The page crashed. Reload it", ok = false)
                session.open(runtime)
            }
        }
        s.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) { t.media = mediaSession }
            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) { t.media = null; t.mediaCan = 0L; t.playing = false }
            override fun onFeatures(session: GeckoSession, mediaSession: MediaSession, features: Long) { t.mediaCan = features }
            override fun onPlay(session: GeckoSession, mediaSession: MediaSession) { t.media = mediaSession; t.playing = true }
            override fun onPause(session: GeckoSession, mediaSession: MediaSession) { t.playing = false }
            override fun onStop(session: GeckoSession, mediaSession: MediaSession) { t.playing = false }
        }
        s.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onVisited(session: GeckoSession, url: String, lastVisitedURL: String?, flags: Int): GeckoResult<Boolean>? {
                if (!t.private && flags and GeckoSession.HistoryDelegate.VISIT_TOP_LEVEL != 0) History.add(url, t.title)
                return GeckoResult.fromValue(true)
            }
        }
        s.setCompositorScrollDelegate(object : GeckoSession.CompositorScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, update: GeckoSession.ScrollPositionUpdate) {
                val byPlayer = update.source == GeckoSession.ScrollPositionUpdate.SOURCE_USER_INTERACTION
                events.onZoom(t, update.zoom, byPlayer)
                val zoomed = update.zoom != t.scrollZoom
                t.scrollZoom = update.zoom
                events.onMoved(t, update.scrollY * update.zoom, zoomed, byPlayer)
            }
        })
        s.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) { t.blocked++ }
        }
        s.translationsSessionDelegate = object : TranslationsController.SessionTranslation.Delegate {
            override fun onTranslationStateChange(session: GeckoSession, translationState: TranslationsController.SessionTranslation.TranslationState?) {
                val d = translationState?.detectedLanguages ?: return
                t.pageLang = d.docLangTag
                t.userLang = d.userLangTag
            }
        }
        s.permissionDelegate = Permissions(t, events)
        s.promptDelegate = Prompts(t, events)
    }
}

/** A page's wishes to use the camera, the location and so on: Wildfire asks, Firefox remembers the answer for the site. */
private class Permissions(private val tab: Tab, private val events: Browser.Events) : GeckoSession.PermissionDelegate {
    override fun onAndroidPermissionsRequest(session: GeckoSession, permissions: Array<out String>?, callback: GeckoSession.PermissionDelegate.Callback) {
        if (permissions.isNullOrEmpty()) { callback.grant(); return }
        events.onAndroidPermissions(Array(permissions.size) { permissions[it] }, callback)
    }

    override fun onContentPermissionRequest(session: GeckoSession, perm: GeckoSession.PermissionDelegate.ContentPermission): GeckoResult<Int>? {
        val allow = GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
        val deny = GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
        val what = when (perm.permission) {
            GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> SitePermission.LOCATION
            GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> SitePermission.NOTIFICATIONS
            GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> SitePermission.STORAGE
            GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> SitePermission.PROTECTED_MEDIA
            GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> SitePermission.COOKIES
            GeckoSession.PermissionDelegate.PERMISSION_XR -> SitePermission.VR
            // videos with sound wait for a tap; silent ones may play, as in Firefox
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> return GeckoResult.fromValue(deny)
            GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> return GeckoResult.fromValue(allow)
            else -> return GeckoResult.fromValue(deny)
        }
        val r = GeckoResult<Int>()
        events.onPermission(tab, what) { yes -> r.complete(if (yes) allow else deny) }
        return r
    }

    override fun onMediaPermissionRequest(
        session: GeckoSession, uri: String,
        video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
        callback: GeckoSession.PermissionDelegate.MediaCallback,
    ) {
        val v: GeckoSession.PermissionDelegate.MediaSource? = video?.firstOrNull { it.source == GeckoSession.PermissionDelegate.MediaSource.SOURCE_CAMERA } ?: video?.firstOrNull()
        val a: GeckoSession.PermissionDelegate.MediaSource? = audio?.firstOrNull()
        if (v == null && a == null) { callback.reject(); return }
        val what = when {
            v != null && a != null -> SitePermission.CAMERA_AND_MICROPHONE
            v != null -> SitePermission.CAMERA
            else -> SitePermission.MICROPHONE
        }
        events.onPermission(tab, what) { yes -> if (yes) callback.grant(v, a) else callback.reject() }
    }
}
