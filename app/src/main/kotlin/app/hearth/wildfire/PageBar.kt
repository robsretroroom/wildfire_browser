package app.hearth.wildfire

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import app.hearth.wildfire.firelight.FireScrollBar
import app.hearth.wildfire.firelight.FireScrollBarState
import app.hearth.wildfire.firelight.wildfire.LocalFire
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import kotlin.math.roundToInt

// A TRIAL (branch scroll-bar-test): Wildfire's own scroll bar over web pages. See assets/scrollbar.

/**
 * What one tab knows for its scroll bar. There is always one bar, never two and never none: the engine's stays until the script beside the page has told how high
 * the page is ([told]) and that the engine's bar is hidden ([engineBarGone]); only then it is [ours]. When the script goes ([ends]) the engine's is back.
 * Each page has a line of its own to the script, so what an older page still says counts no more.
 */
class PageBar {
    val state = FireScrollBarState()
    /** In the page's own unit (CSS pixels), 0 while it isn't known. */
    var height by mutableFloatStateOf(0f); private set
    /** The script of this page is there. */
    var runs by mutableStateOf(false); private set
    var engineGone by mutableStateOf(false); private set
    private var line: Any? = null
    /** Screen pixels for one of the page's own, as the engine said it last. */
    private var zoom = 0f

    val ours: Boolean get() = runs && engineGone && height > 0f

    fun begins(line: Any) { this.line = line; runs = true; height = 0f; engineGone = false; state.gone() }

    /** True: Wildfire has the height now, and the engine's bar can go. */
    fun told(line: Any, height: Float): Boolean {
        if (line !== this.line || !(height > 0f) || height.isInfinite()) return false
        val first = this.height <= 0f
        this.height = height
        if (ours && zoom > 0f) state.length(height * zoom)
        return first
    }

    fun engineBarGone(line: Any, gone: Boolean) { if (line === this.line) engineGone = gone }

    fun ends(line: Any) { if (line === this.line) { this.line = null; runs = false; height = 0f; engineGone = false; state.gone() } }

    /** Another page begins to load. The old one may still be there for a while, and so is its script: it shows the bar again when it is moved. */
    fun fresh() = state.gone()

    /** The part one sees begins [at] pixels from the top of the page and is [seen] pixels high; the engine shows the page at [zoom]. */
    fun moved(at: Float, seen: Float, zoom: Float) {
        this.zoom = zoom
        if (!ours || zoom <= 0f) return
        state.length(height * zoom)
        state.moved(at, seen)
        ScrollScript.log { "at $at seen $seen whole ${height * zoom} zoom $zoom" }
    }

    /** For the line for diagnostics. */
    fun says(): String = "Scroll bar: " + when {
        ScrollScript.error != null -> "the script was refused, ${ScrollScript.error}"
        !ScrollScript.there -> "the script is not there yet"
        !runs -> "the script doesn't run here"
        else -> "the script runs"
    } + " · height " + (if (height > 0f) "${height.roundToInt()} px" else "unknown") + " · " + (if (ours) "Wildfire's bar" else "the engine's bar")
}

/** The small extension beside the pages, built into the app. */
object ScrollScript {
    const val ID = "scrollbar@wildfire.hearth.app"
    private const val PLACE = "resource://android/assets/scrollbar/"
    private const val NAME = "scrollbar"

    private var ext: WebExtension? = null
    private val waiting = mutableListOf<Tab>()
    var there by mutableStateOf(false); private set
    /** What the engine said when it refused it. Nothing else is tried then: the engine's bar stays. */
    var error by mutableStateOf<String?>(null); private set
    /** With the line for diagnostics on: what happens also goes to Android's log. Numbers only, never an address. */
    var log = false

    private fun log(what: String) = log { what }
    internal inline fun log(what: () -> String) { if (log) Log.i("WildfireBar", what()) }

    fun start(r: GeckoRuntime) {
        val c = r.webExtensionController
        fun ready(e: WebExtension) { ext = e; there = true; log("ready, private ${e.metaData.allowedInPrivateBrowsing}"); waiting.forEach { listen(it, e) }; waiting.clear() }
        fun refused(e: Throwable?) { Log.w("WildfireBar", "refused", e); error = e?.message?.take(120) ?: "no reason given" }
        c.ensureBuiltIn(PLACE, ID).accept({ e ->
            if (e == null) refused(null)
            else if (e.metaData.allowedInPrivateBrowsing) ready(e)
            else c.setAllowedInPrivateBrowsing(e, true).accept({ ready(it ?: e) }, { ready(e) })
        }, { refused(it) })
    }

    fun listen(t: Tab) { val e = ext; if (e == null) waiting += t else listen(t, e) }

    private fun listen(t: Tab, e: WebExtension) {
        t.session.webExtensionController.setMessageDelegate(e, object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                // only the script beside the page itself, never something else of the extension
                if (!port.sender.isTopLevel || port.sender.environmentType != WebExtension.MessageSender.ENV_TYPE_CONTENT_SCRIPT) { port.disconnect(); return }
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val m = message as? JSONObject ?: return
                        if (m.has("height")) { log("height ${m.optInt("height")}"); if (t.bar.told(port, m.optDouble("height", 0.0).toFloat())) port.postMessage(JSONObject().put("have", true)) }
                        if (m.has("gone")) { log("engine's bar gone ${m.optBoolean("gone")}"); t.bar.engineBarGone(port, m.optBoolean("gone")) }
                    }
                    override fun onDisconnect(port: WebExtension.Port) { log("script ends"); t.bar.ends(port) }
                })
                log("script begins, private ${t.private}")
                t.bar.begins(port)
                port.postMessage(JSONObject().put("tell", true))
            }
        }, NAME)
    }
}

/** The bar of [tab] over the part of the page one sees, drawn while nothing lies over the page ([free]). This lies in the page's own box, which begins at [BarsSlide.pageTop] while the bars slide. */
@Composable
internal fun PageScrollBar(a: MainActivity, tab: Tab, sliding: Boolean, free: Boolean) = key(tab) {
    // the kit's bar shows when it comes onto the screen with an earlier movement: a tab one comes back to begins without one
    DisposableEffect(Unit) { onDispose { tab.bar.fresh() } }
    // the bars slide, or the hints come, while the page stands still, as at its end: one sees another part of it then. Only for a bar that was moved already
    LaunchedEffect(sliding) {
        snapshotFlow { a.geckoView?.let { a.seenOfPage(it.height, sliding) } }.collect { p -> if (p != null && tab.bar.state.moves > 0) tab.bar.moved(tab.scrollY + p.first, p.second, tab.scrollZoom) }
    }
    Layout(modifier = Modifier.drawWithContent { if (free) drawContent() }, content = { FireScrollBar(tab.bar.state, LocalFire.current, Modifier.fillMaxSize(), LocalAnim.current) }) { parts, c ->
        val (from, high) = a.seenOfPage(c.maxHeight, sliding)
        val bar = parts.map { it.measure(Constraints.fixed(c.maxWidth, high.roundToInt().coerceAtLeast(0))) }
        layout(c.maxWidth, c.maxHeight) { bar.forEach { it.place(0, from.roundToInt()) } }
    }
}
