package app.hearth.wildfire

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.hearth.wildfire.firelight.FireDownload
import app.hearth.wildfire.firelight.FireUpdate
import app.hearth.wildfire.firelight.FireUpdateAnswer
import app.hearth.wildfire.firelight.fireStillDownloading
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebRequest
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

private val main = Handler(Looper.getMainLooper())
private val io = Executors.newFixedThreadPool(3)

/** Fetches small things (site icons, search suggestions, the newest version) through Firefox's engine, without cookies. */
object Net {
    private var executor: GeckoWebExecutor? = null

    /** Calls [done] on the main thread with the body, or null when it failed. Bodies over [limit] bytes count as failed. */
    fun get(url: String, headers: Map<String, String> = emptyMap(), limit: Int = 512 * 1024, done: (ByteArray?) -> Unit) {
        val rt = Engine.runtime ?: return done(null)
        val ex = executor ?: GeckoWebExecutor(rt).also { executor = it }
        val b = WebRequest.Builder(url)
        headers.forEach { (k, v) -> b.header(k, v) }
        runCatching {
            ex.fetch(b.build(), GeckoWebExecutor.FETCH_FLAGS_ANONYMOUS).accept({ r ->
                if (r == null || r.statusCode !in 200..299) { done(null); return@accept }
                val body = r.body ?: run { done(null); return@accept }
                io.execute {
                    val bytes = runCatching {
                        body.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                if (out.size() > limit) throw java.io.IOException("too big")
                            }
                            out.toByteArray()
                        }
                    }.getOrNull()
                    main.post { done(bytes) }
                }
            }, { done(null) })
        }.onFailure { done(null) }
    }
}

// ---- history ----

class Visit(val url: String, val title: String, val time: Long)

/** The pages visited in normal tabs, newest first. Kept on this device only; private tabs never add to it. */
object History {
    val items = mutableStateListOf<Visit>()
    private var file: File? = null
    private const val MAX = 2000

    fun load(ctx: Context) {
        val f = File(ctx.filesDir, "history.tsv")
        file = f
        val lines = runCatching { f.readLines() }.getOrDefault(emptyList())
        items.clear()
        lines.mapNotNullTo(items) { line ->
            val p = line.split('\t')
            if (p.size == 3) Visit(p[2], p[1], p[0].toLongOrNull() ?: 0L) else null
        }
    }

    private fun save() {
        val f = file ?: return
        val snapshot = items.toList()
        io.execute {
            runCatching {
                f.writeText(snapshot.joinToString("\n") { "${it.time}\t${it.title.replace('\t', ' ').replace('\n', ' ')}\t${it.url}" })
            }
        }
    }

    fun add(url: String, title: String) {
        if (!url.startsWith("http")) return
        items.removeAll { it.url == url }
        items.add(0, Visit(url, title, System.currentTimeMillis()))
        while (items.size > MAX) items.removeAt(items.lastIndex)
        save()
    }

    fun setTitle(url: String, title: String) {
        if (title.isBlank()) return
        val i = items.indexOfFirst { it.url == url }
        if (i in 0..9 && items[i].title != title) { items[i] = Visit(url, title, items[i].time); save() }
    }

    fun remove(v: Visit) { items.remove(v); save() }
    fun clear() { items.clear(); save() }

    /** Up to [n] visited pages whose address or title contains [text]. */
    fun matches(text: String, n: Int = 4): List<Visit> {
        val t = text.trim().lowercase()
        if (t.isEmpty()) return emptyList()
        return items.asSequence().filter { it.url.lowercase().contains(t) || it.title.lowercase().contains(t) }.take(n).toList()
    }
}

/** What is said of a version that was found by itself. */
internal fun newVersion(version: String) = "Wildfire $version is available. See Settings, System"

/** One message for all downloads that finished, or null when none did. */
fun finishedText(count: Int): String? = when (count) {
    0 -> null
    1 -> "Download finished"
    else -> "$count downloads finished"
}

fun sizeText(bytes: Long): String = when {
    bytes < 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f", bytes / 1048576.0).removeSuffix(".0") + " MB"
    else -> String.format(java.util.Locale.US, "%.2f GB", bytes / 1073741824.0)
}

// ---- site icons ----

/**
 * Each site's own icon, asked from the site itself (its touch icon, else its favicon), without cookies, and kept on this
 * device. Sites without one show a letter instead.
 */
object Favicons {
    val icons = mutableStateMapOf<String, ImageBitmap>()
    private val tried = HashSet<String>()

    fun request(ctx: Context, host: String) {
        if (host.isEmpty() || host in tried) return
        tried += host
        val f = File(File(ctx.filesDir, "icons").apply { mkdirs() }, host.replace(Regex("[^a-zA-Z0-9.-]"), "_") + ".png")
        io.execute {
            val saved = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull()
            if (saved != null) { val img = saved.asImageBitmap(); main.post { icons[host] = img }; return@execute }
            main.post {
                fetch(listOf("https://$host/apple-touch-icon.png", "https://$host/favicon.ico")) { bmp ->
                    if (bmp != null) {
                        icons[host] = bmp.asImageBitmap()
                        io.execute { runCatching { FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
                    }
                }
            }
        }
    }

    private fun fetch(urls: List<String>, done: (Bitmap?) -> Unit) {
        if (urls.isEmpty()) { done(null); return }
        Net.get(urls[0], limit = 256 * 1024) { bytes ->
            val bmp = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
            if (bmp != null && bmp.width >= 16) done(Bitmap.createScaledBitmap(bmp, 96, 96, true)) else fetch(urls.drop(1), done)
        }
    }
}

/** The icon of [host] once it is known; asks for it the first time. */
@Composable
fun favicon(host: String): ImageBitmap? {
    val ctx = LocalContext.current
    LaunchedEffect(host) { Favicons.request(ctx, host) }
    return Favicons.icons[host]
}

// ---- search suggestions ----

object Suggest {
    /** The search engine's suggestions for [text], on the main thread. Empty when there are none. */
    fun get(prefs: Prefs, text: String, done: (List<String>) -> Unit) {
        val url = prefs.suggestUrl(text) ?: return done(emptyList())
        Net.get(url, limit = 64 * 1024) { bytes ->
            val list = runCatching {
                val arr = JSONArray(String(bytes ?: ByteArray(0)))
                val words = arr.getJSONArray(1)
                (0 until words.length()).map { words.getString(it) }
            }.getOrDefault(emptyList())
            done(list.take(5))
        }
    }
}

// ---- messages ----

/** A line at the bottom of the screen: [ok] true for done, false for failed, null for plain news. */
class Message(val text: String, val ok: Boolean?)

/** Shows a message: its text, whether something is done (true), failed (false) or neither (null), and whether it says what to do. */
typealias Say = (text: String, ok: Boolean?, toDo: Boolean) -> Unit

// ---- updates ----

/**
 * Looks for a newer version on GitHub, once a day at most. Asked to, it downloads the APK, checks it against the release's
 * SHA-256 and hands it to Android's installer, which asks before installing. Nothing is installed by itself.
 */
object Updater {
    /** The newer version that was found, null without one. It is saved, as GitHub is only asked once a day. */
    var available by mutableStateOf<String?>(null)
    /** What GitHub says about [available], for its dialog. */
    var notes by mutableStateOf("")
    /** What the last look said, for the end of the row. */
    var answer by mutableStateOf<FireUpdateAnswer?>(null)
    private var looking = false
    /** There is news after a press: the answer of a look, or the update is loaded. For the chime; what has a message of its own doesn't call it. */
    var onNews: (() -> Unit)? = null
    /** Someone waits for the answer of the running look. */
    private var asked = false
    /** The version the message at the start was shown for. */
    private var told = ""
    internal var apkUrl: String? = null
    private var shaUrl: String? = null
    /** Download progress from 0 to 100, or -1 when no download runs. */
    var progress by mutableStateOf(-1)
    /** Whether GitHub said how big the running download is. */
    var sizeKnown by mutableStateOf(false)

    /** Android's screen for allowing installs is open: back in Wildfire, [allowed] says how to go on. */
    private var asking = false

    /** Back in Wildfire: the update goes on by itself if Android allows installing now. */
    fun allowed(ctx: Context, say: Say, before: (go: () -> Unit) -> Unit = { it() }) {
        if (!asking) return
        asking = false
        if (ctx.packageManager.canRequestPackageInstalls()) install(ctx, say, before)
    }

    /** What a press on the row says while the update loads, or null while nothing does. A second download would write into the same file. */
    fun stillLoading(): String? = if (progress < 0) null else fireStillDownloading(if (sizeKnown) progress / 100f else null)

    /**
     * Downloads the new version and opens Android's installer. [say] gets lines to show. [before] comes in between: it does what has to be done first,
     * and goes on with what it is given. [why] is asked when Android doesn't allow installing yet: it says what comes, and goes on to Android's settings.
     */
    fun install(ctx: Context, say: Say, before: (go: () -> Unit) -> Unit = { it() }, why: (go: () -> Unit) -> Unit = { it() }) {
        val url = apkUrl ?: return say("This version has no file yet. Try again later", false, false)
        stillLoading()?.let { return say(it, null, false) }
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            why {
                runCatching {
                    asking = true
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.onFailure { asking = false; Log.w("Wildfire", "No screen for installing apps", it); say("This can't be opened here. Look in Android settings", false, false) }
            }
            return
        }
        val sha = shaUrl
        val dir = File(ctx.filesDir, "update").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "Wildfire-${available ?: "update"}.apk")
        sizeKnown = false
        progress = 0
        say("Downloading the update…", null, false)
        var damaged = false
        io.execute {
            val result = runCatching {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 15_000; c.readTimeout = 30_000; c.instanceFollowRedirects = true
                val total = c.contentLengthLong
                main.post { sizeKnown = total > 0 }
                val md = java.security.MessageDigest.getInstance("SHA-256")
                c.inputStream.use { input ->
                    FileOutputStream(out).use { o ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var shown = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n); md.update(buf, 0, n)
                            done += n
                            val pc = if (total > 0) (done * 100 / total).toInt() else 0
                            if (pc != shown) { shown = pc; main.post { progress = pc } }
                        }
                    }
                }
                val got = md.digest().joinToString("") { "%02x".format(it) }
                if (sha != null) {
                    val want = java.net.URL(sha).readText().trim().substringBefore(' ').lowercase()
                    if (want.length == 64 && want != got) { damaged = true; error("checksum") }
                }
            }
            main.post {
                progress = -1
                result.onFailure {
                    Log.w("Wildfire", "The update failed", it)
                    out.delete(); if (damaged) say("The update file was damaged. Try again", false, true) else say("The update could not be downloaded. Try again later", false, false)
                }
                result.onSuccess {
                    onNews?.invoke()
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", out)
                    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    before { runCatching { ctx.startActivity(i) }.onFailure { Log.w("Wildfire", "The installer did not open", it); say("Android's installer did not open. Try again", false, false) } }
                }
            }
        }
    }

    private fun parts(v: String): Pair<List<Int>, Int> {
        val clean = v.trimStart('v', 'V').removeSuffix("-debug")
        val main = clean.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val pre = clean.substringAfter('-', "")
        // a version without beta, rc or alpha comes after all of them
        val rank = if (pre.isEmpty()) Int.MAX_VALUE else (Regex("\\d+").find(pre)?.value?.toIntOrNull() ?: 0) + when {
            pre.startsWith("rc") -> 2_000_000
            pre.startsWith("beta") -> 1_000_000
            else -> 0
        }
        return main to rank
    }

    fun isNewer(remote: String, current: String): Boolean {
        val (a, ra) = parts(remote)
        val (b, rb) = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return ra > rb
    }

    /**
     * The highest version of GitHub's list of [releases] that is newer than [current]: the numbered ones only, test versions only with
     * [preReleases], and only with a file to install. Null when there is none. The list's own order says nothing: it puts rc9 before
     * the rc10 of the same day.
     */
    fun newest(releases: JSONArray, current: String, preReleases: Boolean): JSONObject? =
        (0 until releases.length()).map { releases.getJSONObject(it) }
            .filter { it.optString("tag_name").startsWith("v") && !it.optBoolean("draft") && (preReleases || !it.optBoolean("prerelease")) && hasApk(it) }
            .maxWithOrNull { a, b ->
                val x = a.optString("tag_name")
                val y = b.optString("tag_name")
                if (isNewer(x, y)) 1 else if (isNewer(y, x)) -1 else 0
            }
            ?.takeIf { isNewer(it.optString("tag_name"), current) }

    private fun isApk(name: String) = name.endsWith(".apk") && !name.contains("debug")

    private fun hasApk(r: JSONObject): Boolean = r.optJSONArray("assets")?.let { a -> (0 until a.length()).any { isApk(a.getJSONObject(it).optString("name")) } } == true

    /** Whether [version] is a test version (alpha, beta, rc). */
    fun isTest(version: String): Boolean = version.removeSuffix("-debug").contains('-')

    /** The update as the kit's row and dialog show it; [installed] is Wildfire's version. */
    fun state(installed: String) = FireUpdate(
        "Wildfire", installed, BuildConfig.UPDATE_NAME, answer, available,
        if (progress < 0) null else FireDownload(if (sizeKnown) progress / 100f else null),
    )

    /** Whether it is time for the look of the day: [last] is when GitHub was last asked. A clock that was set back does not stop it. */
    fun due(last: Long, now: Long): Boolean = now - last !in 0 until DAY

    /** The version there is still a message to show for, once for each. */
    fun untold(): String? = available?.takeIf { it != told }

    fun tell(prefs: Prefs) { told = available ?: return; prefs.updateTold = told }

    /** What an earlier start found, as long as it still counts. */
    fun load(prefs: Prefs) {
        told = prefs.updateTold
        val o = runCatching { JSONObject(prefs.updateFound) }.getOrNull()
        take(prefs, o?.takeIf { isNewer(it.optString("tag"), BuildConfig.VERSION_NAME) && (prefs.preReleases || !it.optBoolean("pre")) })
    }

    /** At the start and when Wildfire comes back to the front: once a day, with "Check automatically" on. */
    fun look(prefs: Prefs) {
        if (prefs.checkUpdates && progress < 0 && due(prefs.updateChecked.toLongOrNull() ?: 0L, System.currentTimeMillis())) check(prefs, pressed = false)
    }

    /** Forgets what was found. */
    fun forget(prefs: Prefs) { take(prefs, null); answer = null }

    /** Looks for a newer version now. [pressed]: the row says what came of it, also when nothing is new or GitHub does not answer. */
    fun check(prefs: Prefs, pressed: Boolean) {
        if (pressed) { asked = true; answer = FireUpdateAnswer.Looking }
        // the Firelight alpha is its own app: the normal releases are not updates of it
        if (BuildConfig.FIRELIGHT) { asked = false; if (pressed) { answer = FireUpdateAnswer.UpToDate; onNews?.invoke() }; return }
        if (looking) return
        looking = true
        Net.get("https://api.github.com/repos/robsretroroom/wildfire_browser/releases?per_page=30", mapOf("Accept" to "application/vnd.github+json")) { bytes ->
            val waiting = asked
            looking = false
            asked = false
            answered(prefs, bytes, waiting)
        }
    }

    /** GitHub's list of releases is there, or null without one. [waiting]: someone pressed for it. */
    internal fun answered(prefs: Prefs, bytes: ByteArray?, waiting: Boolean) {
        val list = bytes?.let { runCatching { JSONArray(String(it)) }.getOrNull() }
        // no answer is no look: it tries again the next time Wildfire comes to the front
        if (list == null) answer = if (waiting) FireUpdateAnswer.Unreachable else null
        else {
            prefs.updateChecked = System.currentTimeMillis().toString()
            take(prefs, newest(list, BuildConfig.VERSION_NAME, prefs.preReleases)?.let(::found))
            answer = if (available == null) FireUpdateAnswer.UpToDate else null
            // who pressed the row sees it there
            if (waiting) tell(prefs)
        }
        if (waiting) onNews?.invoke()
    }

    /** What is kept of a release. */
    private fun found(r: JSONObject): JSONObject {
        val o = JSONObject().put("tag", r.optString("tag_name")).put("pre", r.optBoolean("prerelease")).put("notes", r.optString("body"))
        val assets = r.optJSONArray("assets") ?: return o
        for (j in 0 until assets.length()) {
            val name = assets.getJSONObject(j).optString("name")
            val link = assets.getJSONObject(j).optString("browser_download_url")
            if (isApk(name)) o.put("apk", link)
            if (name.endsWith(".apk.sha256")) o.put("sha", link)
        }
        return o
    }

    private fun take(prefs: Prefs, o: JSONObject?) {
        prefs.updateFound = o?.toString() ?: ""
        available = o?.optString("tag")?.removePrefix("v")
        notes = o?.optString("notes").orEmpty()
        apkUrl = o?.optString("apk")?.ifEmpty { null }
        shaUrl = o?.optString("sha")?.ifEmpty { null }
    }

    private const val DAY = 24 * 3600_000L
}

// ---- notifications of websites ----

/** Shows a site's notification as an Android notification. Touching it opens Wildfire. */
object SiteNotifications {
    private const val CHANNEL = "sites"

    fun show(ctx: Context, n: WebNotification) {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Notifications of websites", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(n.title ?: "Wildfire")
            .setContentText(n.text ?: "")
            .setContentIntent(open)
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(ctx).notify(n.tag.hashCode(), b.build()) }
    }

    fun close(ctx: Context, n: WebNotification) {
        runCatching { NotificationManagerCompat.from(ctx).cancel(n.tag.hashCode()) }
    }
}
