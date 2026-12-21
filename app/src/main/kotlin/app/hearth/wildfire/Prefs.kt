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

val speedNames = listOf("Slow", "Normal", "Fast")
/** D-pad cursor (hold L1 or R1): only on devices without sticks, always, or never. */
val cursorModeNames = listOf("Auto", "Always", "Off")
val protectionNames = listOf("Standard", "Strict")

/** Wildfire's own settings. */
class Prefs(ctx: Context) {
    private val p: SharedPreferences = ctx.applicationContext.getSharedPreferences("wildfire", Context.MODE_PRIVATE)

    // Look
    /** Use Hearth's colours. Wildfire's own theme and accent stay saved. Off on a new install, as in Cauldron and Ember. */
    var matchHearth by bool("matchHearth", false)
    var themeIndex by int("theme", 1)
    var accent by int("accent", 0)
    var showHints by bool("showHints", true)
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

    // Search
    var search by int("search", 0)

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
        get() = ThemeMode.entries.getOrElse(themeIndex) { ThemeMode.DARK }
        set(v) { themeIndex = v.ordinal }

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
