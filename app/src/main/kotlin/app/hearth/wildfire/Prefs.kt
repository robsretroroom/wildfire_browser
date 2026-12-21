package app.hearth.wildfire

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A saved page: on the start page and in Bookmarks (Y). */
data class Bookmark(val title: String, val url: String)

val searchNames = listOf("DuckDuckGo", "Startpage", "Brave Search", "Ecosia", "Google")
private val searchUrls = listOf(
    "https://duckduckgo.com/?q=",
    "https://www.startpage.com/sp/search?query=",
    "https://search.brave.com/search?q=",
    "https://www.ecosia.org/search?q=",
    "https://www.google.com/search?q=",
)

/** Where the search engine suggests words while typing, or null when it has no such address. Each returns ["query", ["a", "b"]]. */
val suggestUrls = listOf(
    "https://duckduckgo.com/ac/?type=list&q=",
    null,
    "https://search.brave.com/api/suggest?q=",
    "https://ac.ecosia.org/autocomplete?type=list&q=",
    "https://suggestqueries.google.com/complete/search?client=firefox&q=",
)

val speedNames = listOf("Slow", "Normal", "Fast")
/** How Wildfire is used: Auto follows the last input, as Hearth does. */
val layoutNames = listOf("Auto", "On", "Off")
val soundNames = listOf("Ember wood", "Hearth glow", "Chime")
val textSizes = listOf(50, 67, 80, 90, 100, 110, 120, 133, 150, 170, 200)
/** D-pad cursor (hold L1 or R1): only on devices without sticks, always, or never. */
val cursorModeNames = listOf("Auto", "Always", "Off")
val protectionNames = listOf("Standard", "Strict")

/** Wildfire's own settings. */
class Prefs(ctx: Context) {
    private val app: Context = ctx.applicationContext
    private val p: SharedPreferences = ctx.applicationContext.getSharedPreferences("wildfire", Context.MODE_PRIVATE)

    // Look
    /** Use Hearth's colours. Wildfire's own theme and accent stay saved. Off on a new install, as in Cauldron and Ember. */
    var matchHearth by bool("matchHearth", false)
    var themeIndex by int("theme", 1)
    var accent by int("accent", 0)
    var showHints by bool("showHints", true)
    var animations by bool("animations", true)
    /** Hide the bars while scrolling down a page. */
    var hideBars by bool("hideBars", true)
    /** Auto, controller or touch layout. */
    var layoutMode by int("layoutMode", 0)

    // Sound and vibration
    var sounds by bool("sounds", true)
    var soundStyle by int("soundStyle", 0)
    var haptics by bool("haptics", false)
    /** Ask sites for their dark design (prefers-color-scheme). */
    var darkSites by bool("darkSites", true)

    // Controller
    /** Use Hearth's confirm button. Wildfire's own choice, confirmRight, stays saved. */
    var hearthLayout by bool("hearthLayout", false)
    /** KEYCODE_BUTTON_B confirms and A goes back, instead of the other way round. */
    var confirmRight by bool("confirmRight", false)
    var cursorMode by int("cursorMode", 0)
    var cursorSpeed by int("cursorSpeed", 1)
    var scrollSpeed by int("scrollSpeed", 1)

    // Privacy
    var protection by int("protection", 1)
    var clearOnExit by bool("clearOnExit", false)

    // Privacy
    /** uBlock Origin on or off. */
    var adBlock by bool("adBlock", true)

    // Search
    var search by int("search", 0)
    /** Ask the search engine for suggestions while typing. Never in private tabs. */
    var suggestions by bool("suggestions", true)

    // Sites
    /** Offer to open links in the app that handles them, such as a video app. */
    var openInApps by bool("openInApps", true)
    /** A playing video goes on in a small window when leaving Wildfire. */
    var pip by bool("pip", true)
    /** Sites shown as on a computer, and sites that get the whole controller: host names, one per line. */
    var desktopHosts by str("desktopHosts", "")
    var padHosts by str("padHosts", "")

    // Updates and first start
    var checkUpdates by bool("checkUpdates", true)
    var tourDone by bool("tourDone", false)
    /** The finished downloads: name, address of the file and its type, tab-separated, newest first. */
    var downloads by str("downloads", "")

    /** Text size of pages, in percent (L2 / R2). */
    var textSize by int("textSize", 100)

    /** The last look Hearth sent (see HearthLook.save) and its confirm button: "bottom", "right" or "". */
    var hearthLook by str("hearthLook", "")
    var hearthConfirm by str("hearthConfirm", "")

    /** The open normal tabs, one address per line, so they come back after a restart. Private tabs are never saved. */
    var openTabs by str("openTabs", "")
    var currentTab by int("currentTab", 0)

    var bookmarks: List<Bookmark>
        get() = (p.getString("bookmarks", null) ?: defaultBookmarks).lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size == 2 && parts[1].isNotBlank()) Bookmark(parts[0], parts[1]) else null
        }
        set(v) { p.edit().putString("bookmarks", v.joinToString("\n") { "${it.title.replace('\t', ' ').replace('\n', ' ')}\t${it.url}" }).apply() }

    var theme: ThemeMode
        get() = if (themeIndex == 3) {
            val night = app.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            if (night == android.content.res.Configuration.UI_MODE_NIGHT_YES) ThemeMode.DARK else ThemeMode.LIGHT
        } else ThemeMode.entries.getOrElse(themeIndex) { ThemeMode.DARK }
        set(v) { themeIndex = v.ordinal }

    fun hostSet(list: String): Set<String> = list.lines().filter { it.isNotBlank() }.toSet()
    fun isDesktop(host: String) = host.isNotEmpty() && host in hostSet(desktopHosts)
    fun isPad(host: String) = host.isNotEmpty() && host in hostSet(padHosts)
    fun setDesktop(host: String, on: Boolean) { desktopHosts = (if (on) hostSet(desktopHosts) + host else hostSet(desktopHosts) - host).joinToString("\n") }
    fun setPad(host: String, on: Boolean) { padHosts = (if (on) hostSet(padHosts) + host else hostSet(padHosts) - host).joinToString("\n") }

    fun suggestUrl(query: String): String? = suggestUrls.getOrNull(search)?.let { it + android.net.Uri.encode(query) }

    fun searchUrl(query: String): String =
        searchUrls.getOrElse(search) { searchUrls[0] } + android.net.Uri.encode(query)

    private fun bool(k: String, d: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = p.getBoolean(k, d)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) { p.edit().putBoolean(k, value).apply() }
    }
    private fun int(k: String, d: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = p.getInt(k, d)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) { p.edit().putInt(k, value).apply() }
    }
    private fun str(k: String, d: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = p.getString(k, d) ?: d
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) { p.edit().putString(k, value).apply() }
    }

    private companion object {
        val defaultBookmarks = listOf(
            "r/SBCGaming\thttps://www.reddit.com/r/SBCGaming/",
            "Hearth\thttps://github.com/robsretroroom/hearth_frontend",
            "SteamGridDB\thttps://www.steamgriddb.com/",
            "Wikipedia\thttps://en.m.wikipedia.org/",
        ).joinToString("\n")
    }
}

/** What the screens look like right now, and which button confirms. */
data class Look(val pal: Pal, val confirmRight: Boolean) {
    val confirmLetter get() = if (confirmRight) "B" else "A"
    val backLetter get() = if (confirmRight) "A" else "B"
    /** In the swapped layout X and Y swap too, as in Hearth. */
    val xLetter get() = if (confirmRight) "Y" else "X"
    val yLetter get() = if (confirmRight) "X" else "Y"
}

/** From Wildfire's settings alone, so it is quick; HearthTheme keeps what Hearth sent there. */
fun resolveLook(prefs: Prefs): Look {
    val pal = (if (prefs.matchHearth) HearthLook.load(prefs.hearthLook)?.pal else null) ?: palette(prefs.theme, prefs.accent)
    val right = when (if (prefs.hearthLayout) prefs.hearthConfirm else "") {
        "bottom" -> false
        "right" -> true
        else -> prefs.confirmRight
    }
    return Look(pal, right)
}
