package app.hearth.wildfire

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import app.hearth.wildfire.firelight.FireLetters
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A saved page: on the start page and in Bookmarks (Y). [folder] is empty for a bookmark outside any folder. */
data class Bookmark(val title: String, val url: String, val folder: String = "")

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
/** Whether a controller is in use: Auto notices one by itself (the kit's FireControllerMode, in its order). */
val layoutNames = listOf("Auto", "On", "Off")
val textSizes = listOf(50, 67, 80, 90, 100, 110, 120, 133, 150, 170, 200)
/** D-pad cursor (hold L1 or R1): only on devices without sticks, always, or never. */
val cursorModeNames = listOf("Auto", "Always", "Off")
/** When the button hints show: always, on web pages only while the cursor moves, or never. */
val hintNames = listOf("Always", "With the cursor", "Off")
val hintSubs = listOf(null, "Hidden on web pages until you move it", null)
const val HINTS_CURSOR = 1
const val HINTS_OFF = 2
val protectionNames = listOf("Standard", "Strict")
/** The choices of "Button layout": the letter printed on the button that confirms. */
val buttonLayoutNames = listOf("A confirms", "B confirms")
/** The choices of "Letter on the button". */
val letterNames = listOf("A", "B")

/**
 * Wildfire's own settings. Whatever shows one is drawn again as soon as it changes: reading a setting also reads its [Tick], which
 * every change moves on. A part of the screen that is given nothing but the activity would otherwise never notice.
 */
class Prefs(ctx: Context, version: String = BuildConfig.VERSION_NAME) {
    private val app: Context = ctx.applicationContext
    private val p: SharedPreferences = ctx.applicationContext.getSharedPreferences("wildfire", Context.MODE_PRIVATE)
    /** What belongs to this device alone, in a file of its own: a backup reads only the other one. */
    private val device: SharedPreferences = ctx.applicationContext.getSharedPreferences("wildfire-device", Context.MODE_PRIVATE)

    // Look
    /** Use Hearth's colours. Wildfire's own theme and accent stay saved. Off on a new install, as in Cauldron and Ember. */
    var matchHearth by bool("matchHearth", false)
    /** "See-through menus", Wildfire's own choice. Hearth's counts while Match Hearth is on ([glass]). */
    var seeThrough by bool("seeThrough", false)
    /** What Hearth says of it: 0 or 1; -1 without Hearth, or with one that does not send it. */
    var hearthSeeThrough by int("hearthSeeThrough", -1, device)
    /** Hearth's value while Wildfire matches it, else null: then Wildfire's own counts. */
    val hearthGlass: Boolean? get() = if (matchHearth && hearthSeeThrough >= 0) hearthSeeThrough == 1 else null
    /** Whether the menus are see-through right now. */
    val glass: Boolean get() = hearthGlass ?: seeThrough
    /** The app that an address was shared with last. */
    var shareLast by str("shareLast", "", device)
    var themeIndex by int("theme", 1)
    var accent by int("accent", 0)
    /** The button hints at the bottom ([hintNames]). Who had them off before there were three choices keeps them off. */
    var hintMode by int("hintMode", if (p.getBoolean("showHints", true)) 0 else HINTS_OFF)
    val showHints get() = hintMode != HINTS_OFF
    var animations by bool("animations", true)
    /** Hide the bars while scrolling down a page. */
    var hideBars by bool("hideBars", true)
    /** "Controller" ([layoutNames]). */
    var layoutMode by int("layoutMode", 0)

    // Sound and vibration
    var sounds by bool("sounds", true)
    /** How loud Wildfire's own sounds are, 0 to 100. Hearth's value counts while Match Hearth is on and Hearth is installed ([Sounds.hearthVolume]). */
    var soundVolume by int("soundVolume", 60)
    var haptics by bool("haptics", false)
    /** Ask sites for their dark design (prefers-color-scheme). */
    var darkSites by bool("darkSites", true)

    // Controller
    /** Use Hearth's confirm button. Wildfire's own choice, confirmRight, stays saved. */
    var hearthLayout by bool("hearthLayout", false)
    /** KEYCODE_BUTTON_B confirms and A goes back, instead of the other way round. */
    var confirmRight by bool("confirmRight", false)
    /**
     * Whether the controller's print is what Android reports: "same", "swapped" (A says B and X says Y), or "" while nobody answered
     * "Which letter is on that button?". It is about the controller, so it stays when the other button confirms.
     */
    var letterPrint by str("letterPrint", "")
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
    var suggestions by bool("suggestions", false)

    // Sites
    /** What a new normal tab opens; empty for Wildfire's start page. Private tabs always open the start page. */
    var homepage by str("homepage", "")
    /** Offer to open links in the app that handles them, such as a video app. */
    var openInApps by bool("openInApps", true)
    /** A playing video goes on in a small window when leaving Wildfire. */
    var pip by bool("pip", true)
    /** Sites shown as on a computer, and sites that get the whole controller: host names, one per line. */
    var desktopHosts by str("desktopHosts", "")
    var padHosts by str("padHosts", "")

    // Updates and first start
    /** "Check automatically". */
    var checkUpdates by bool("checkUpdates", true)
    /** When GitHub was last asked, in milliseconds; the newer version it had (see Updater), and the one a message was shown for. */
    var updateChecked by str("updateChecked", "0")
    var updateFound by str("updateFound", "")
    var updateTold by str("updateTold", "")
    /** Also offers test versions (beta, rc), as in Hearth. At first on in a test version and off in a full one; once it was set, that counts. */
    var preReleases by bool("preReleases", Updater.isTest(version))
    var tourDone by bool("tourDone", false)
    /** The first-time setup is done. Someone who already took the tour of an earlier version skips it. */
    var setupDone by bool("setupDone", p.getBoolean("tourDone", false))
    /** What Android was asked for already ([Ask.key], one per line). It belongs to this device, so no backup has it. */
    private var askedFor by str("askedFor", "")
    var asked: Set<String>
        get() = askedFor.lines().filter { it.isNotEmpty() }.toSet()
        set(v) { askedFor = v.joinToString("\n") }
    /** The setup step to come back to, if Wildfire closes during the setup. */
    var setupStep by int("setupStep", 0)
    /** When uBlock Origin was last checked for a newer version, in milliseconds. */
    var addonChecked by str("addonChecked", "0")

    // Backup
    /** "Weekly backup" ([Backup.weekly]). On at first, as in the other Firelight apps. */
    var weeklyBackup by bool("weeklyBackup", true)
    /** When the last backup was made, in milliseconds. */
    var backupAt by str("backupAt", "0")

    // Passwords
    /** Offer to save a password after signing in, and fill it in next time. */
    var savePasswords by bool("savePasswords", true)
    /** Zoom any site, also those that turn zooming off (as Firefox's "Zoom on all websites"). */
    var zoomEverywhere by bool("zoomEverywhere", true)
    /** A line at the bottom that shows each button press and where it went, to find controller problems. */
    var diag by bool("diagLine", false)
    /** Downloads go to the SD card's Download folder, while there is a card. */
    var downloadsOnCard by bool("downloadsOnCard", false)
    /** The list of downloads, newest first ([Downloads]). */
    var downloads by str("downloads", "")

    /** Text size of pages, in percent (the quick menu and Settings). */
    var textSize by int("textSize", 100)

    /** The last look Hearth sent (see HearthLook.save) and its confirm button: "bottom", "right" or "". */
    var hearthLook by str("hearthLook", "")
    var hearthConfirm by str("hearthConfirm", "")
    /** The letter Hearth's player says is printed on that button: "A", "B", or "" (nobody answered, or an older Hearth). */
    var hearthLetter by str("hearthLetter", "")
    /** Hearth's "Sound volume", 0 to 100; -1 without Hearth, or with one that does not send it. */
    var hearthVolume by int("hearthVolume", -1)

    /** The open normal tabs, one address per line, so they come back after a restart. Private tabs are never saved. */
    var openTabs by str("openTabs", "")
    var currentTab by int("currentTab", 0)

    private val bookmarkTick = Tick()
    var bookmarks: List<Bookmark>
        get() = bookmarkTick.read { p.getString("bookmarks", null) ?: defaultBookmarks }.lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size >= 2 && parts[1].isNotBlank()) Bookmark(parts[0], parts[1], parts.getOrElse(2) { "" }) else null
        }
        set(v) {
            fun clean(t: String) = t.replace('\t', ' ').replace('\n', ' ')
            p.edit().putString("bookmarks", v.joinToString("\n") { "${clean(it.title)}\t${it.url}\t${clean(it.folder)}" }).apply()
            bookmarkTick.move()
        }

    /** Folders without a bookmark in them yet, so a new folder shows up before anything is moved into it. */
    var emptyFolders by str("emptyFolders", "")

    /** Every folder, in the order they were made. */
    val folders: List<String>
        get() = (bookmarks.map { it.folder }.filter { it.isNotEmpty() } + emptyFolders.lines().filter { it.isNotBlank() }).distinct()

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
        private val tick = Tick()
        override fun getValue(thisRef: Any?, property: KProperty<*>) = tick.read { p.getBoolean(k, d) }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) { p.edit().putBoolean(k, value).apply(); tick.move() }
    }
    private fun int(k: String, d: Int, p: SharedPreferences = this.p) = object : ReadWriteProperty<Any?, Int> {
        private val tick = Tick()
        override fun getValue(thisRef: Any?, property: KProperty<*>) = tick.read { p.getInt(k, d) }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) { p.edit().putInt(k, value).apply(); tick.move() }
    }
    private fun str(k: String, d: String, p: SharedPreferences = this.p) = object : ReadWriteProperty<Any?, String> {
        private val tick = Tick()
        override fun getValue(thisRef: Any?, property: KProperty<*>) = tick.read { p.getString(k, d) ?: d }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) { p.edit().putString(k, value).apply(); tick.move() }
    }

    /** Counts the changes of one setting. Made with the settings themselves, never while a screen is being drawn. */
    private class Tick {
        private val count = mutableIntStateOf(0)
        fun <T> read(value: () -> T): T { count.intValue; return value() }
        fun move() { count.intValue++ }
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

/** What the screens look like right now, which button confirms, and whether the controller's print differs from what Android reports ([FireLetters]). */
data class Look(val pal: Pal, val confirmRight: Boolean, val swapped: Boolean = false) {
    val letters get() = FireLetters(confirmRight, swapped)
    // every hint and every sentence that names a button takes its letter from here: the printed one
    val confirmLetter get() = letters.confirm
    val backLetter get() = letters.back
    /** When the button Android calls B confirms, X and Y change places too, as in Hearth. */
    val xLetter get() = letters.printed(if (confirmRight) "Y" else "X")
    val yLetter get() = letters.printed(if (confirmRight) "X" else "Y")
}

/** From Wildfire's settings alone, so it is quick; HearthTheme keeps what Hearth sent there. */
fun resolveLook(prefs: Prefs): Look {
    val pal = (if (prefs.matchHearth) HearthLook.load(prefs.hearthLook)?.pal else null) ?: palette(prefs.theme, prefs.accent)
    val right = when (if (prefs.hearthLayout) prefs.hearthConfirm else "") {
        "bottom" -> false
        "right" -> true
        else -> prefs.confirmRight
    }
    // with Hearth's layout its letter counts too; an older Hearth has none, then it is Wildfire's own
    val hearths = if (prefs.hearthLayout && prefs.hearthConfirm.isNotEmpty()) prefs.hearthLetter else ""
    return Look(pal, right, if (hearths.isNotEmpty()) FireLetters.from(right, hearths).swapped else prefs.letterPrint == "swapped")
}

/** Before the player sets a button here: what Hearth said until now becomes Wildfire's own, and Hearth's layout is off. */
fun Prefs.ownButtons() {
    if (!hearthLayout) return
    val now = resolveLook(this)
    confirmRight = now.confirmRight
    if (hearthConfirm.isNotEmpty() && hearthLetter.isNotEmpty()) letterPrint = if (now.swapped) "swapped" else "same"
    hearthLayout = false
}

/** "Button layout": from now on the button with [letter] printed on it confirms. */
fun Prefs.confirmWith(letter: String) { ownButtons(); confirmRight = FireLetters(swapped = letterPrint == "swapped").printed(letter) == "B" }

/**
 * The answer to "Which letter is on that button?", about the button that confirms. Hearth's layout stays on: it says which button,
 * and this what is printed on it. Asked only when Hearth sends no letter, so one it sent before it was removed is forgotten.
 */
fun Prefs.letterIs(letter: String) {
    letterPrint = if (FireLetters.from(resolveLook(this).confirmRight, letter).swapped) "swapped" else "same"
    if (hearthLayout) hearthLetter = ""
}
