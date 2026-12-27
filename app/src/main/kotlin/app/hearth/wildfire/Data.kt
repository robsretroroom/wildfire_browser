package app.hearth.wildfire

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.hearth.wildfire.firelight.FireDownload
import app.hearth.wildfire.firelight.FireUpdate
import app.hearth.wildfire.firelight.FireUpdateAnswer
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
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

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

// ---- downloads ----

enum class DState { RUNNING, DONE, FAILED }

class Download(val name: String, val mime: String, total: Long) {
    var total by mutableLongStateOf(total)
    var done by mutableLongStateOf(0L)
    var state by mutableStateOf(DState.RUNNING)
    @Volatile var uri: Uri? = null
    /** Tells this download apart from every other one while Wildfire runs. */
    val id = count.incrementAndGet()
    /** How it ended: 0 while it runs, 1 when the file is complete, 2 when it was stopped. The first to say so wins, on whichever thread. */
    private val end = AtomicInteger(0)
    val stopped get() = end.get() == 2
    fun complete() = end.compareAndSet(0, 1)
    fun stop() = end.compareAndSet(0, 2)
    /** What is still being read, so stopping does not wait for the next piece. */
    @Volatile var body: InputStream? = null

    private companion object { val count = AtomicInteger() }
}

/** Files saved from pages, to the Download folder of the internal storage or of the SD card ([Prefs.downloadsOnCard]). */
object Downloads {
    val items = mutableStateListOf<Download>()

    /** Android's name for the SD card that is in the device now, null without one. The tests put their own here. */
    var sdCard: (Context) -> String? = { ctx ->
        runCatching {
            ctx.getSystemService(StorageManager::class.java).storageVolumes
                .firstOrNull { !it.isPrimary && it.isRemovable && it.state == Environment.MEDIA_MOUNTED && it.mediaStoreVolumeName != null }?.mediaStoreVolumeName
        }.getOrNull()
    }

    fun load(prefs: Prefs) {
        items.clear()
        prefs.downloads.lines().forEach { line ->
            val p = line.split('\t')
            if (p.size == 3) items.add(Download(p[0], p[2], -1).apply { state = DState.DONE; uri = Uri.parse(p[1]) })
        }
    }

    private fun save(prefs: Prefs) {
        prefs.downloads = items.filter { it.state == DState.DONE && it.uri != null }.take(100).joinToString("\n") { "${it.name.replace('\t', ' ')}\t${it.uri}\t${it.mime}" }
    }

    /** Takes [d] off the list; its file stays. One that still runs is stopped first, and its unfinished file is deleted. */
    fun remove(ctx: Context, prefs: Prefs, d: Download) {
        if (d.state == DState.RUNNING && d.stop()) {
            val app = ctx.applicationContext
            // ends a read that waits for the page's server; not on this thread, as closing may wait for it
            kotlin.concurrent.thread(name = "stop download") {
                runCatching { d.body?.close() }
                drop(app, d)
            }
        }
        items.remove(d)
        save(prefs)
    }

    /** Takes every finished and failed download off the list. The files stay, and what still runs goes on. */
    fun clear(prefs: Prefs) { items.removeAll { it.state != DState.RUNNING }; save(prefs) }

    /** Deletes the unfinished file of [d]. */
    private fun drop(app: Context, d: Download) { d.uri?.let { u -> runCatching { app.contentResolver.delete(u, null, null) } } }

    /** Saves [body] as [name]: on [card], the SD card's name from [sdCard], or on the internal storage without one. */
    fun start(ctx: Context, prefs: Prefs, body: InputStream?, name: String, mime: String, total: Long, card: String?, onDone: (Download) -> Unit) {
        val d = Download(name, mime, total)
        items.add(0, d)
        if (body == null) { d.state = DState.FAILED; return }
        d.body = body
        val app = ctx.applicationContext
        io.execute {
            try {
                if (d.stopped) throw java.io.IOException("stopped")
                val cv = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val folder = MediaStore.Downloads.getContentUri(card ?: MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val target = app.contentResolver.insert(folder, cv) ?: throw java.io.IOException("no place to save")
                d.uri = target
                val out: java.io.OutputStream = app.contentResolver.openOutputStream(target) ?: throw java.io.IOException("cannot write")
                var count = 0L
                var last = 0L
                body.use { input ->
                    out.use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (!d.stopped) {
                            val r = input.read(buf)
                            if (r < 0) break
                            o.write(buf, 0, r)
                            count += r
                            val now = System.currentTimeMillis()
                            if (now - last > 250) { last = now; val c = count; main.post { d.done = c } }
                        }
                    }
                }
                // a stopped one ends its stream like a finished one does: it must never count as complete
                if (!d.complete()) throw java.io.IOException("stopped")
                app.contentResolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                val c = count
                main.post {
                    d.done = c; if (d.total <= 0) d.total = c
                    d.state = DState.DONE
                    save(prefs)
                    onDone(d)
                }
            } catch (e: Exception) {
                runCatching { body.close() }
                drop(app, d)
                main.post { d.state = DState.FAILED }
            } finally {
                d.body = null
            }
        }
    }

    /** Opens a finished file in the app that handles its type. False when no app can. */
    fun open(ctx: Context, d: Download): Boolean {
        val u = d.uri ?: return false
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(u, d.mime.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(i) }.isSuccess
    }
}

fun sizeText(bytes: Long): String = when {
    bytes < 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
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
    private var page = ""
    private var looking = false
    /** Someone waits for the answer of the running look. */
    private var asked = false
    /** The version the message at the start was shown for. */
    private var told = ""
    private var apkUrl: String? = null
    private var shaUrl: String? = null
    /** Download progress from 0 to 100, or -1 when no download runs. */
    var progress by mutableStateOf(-1)
    /** Whether GitHub said how big the running download is. */
    var sizeKnown by mutableStateOf(false)

    /** Android's screen for allowing installs is open: back in Wildfire, [allowed] says how to go on. */
    private var asking = false

    /** Back in Wildfire: says what comes next if it may install updates now. */
    fun allowed(ctx: Context, say: Say) {
        if (!asking) return
        asking = false
        if (ctx.packageManager.canRequestPackageInstalls()) say("Now press Update again", null, true)
    }

    /** Downloads the new version and opens Android's installer. [say] gets lines to show. */
    fun install(ctx: Context, say: Say) {
        val url = apkUrl ?: return say("This release has no file to install", false, false)
        if (progress >= 0) return say("The update is already downloading", null, false)
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            runCatching {
                asking = true
                ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { asking = false; say("Android has no screen for this here", false, false) }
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
                result.onFailure { out.delete(); if (damaged) say("The update file was damaged. Try again", false, true) else say("The update could not be downloaded", false, false) }
                result.onSuccess {
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", out)
                    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(i) }.onFailure { say("Android's installer did not open", false, false) }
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
     * The newest release that is newer than [current], from GitHub's list of [releases] (newest first): the numbered ones only, and
     * test versions only with [preReleases]. Null when there is none.
     */
    fun newest(releases: JSONArray, current: String, preReleases: Boolean): JSONObject? =
        (0 until releases.length()).map { releases.getJSONObject(it) }
            .firstOrNull { it.optString("tag_name").startsWith("v") && !it.optBoolean("draft") && (preReleases || !it.optBoolean("prerelease")) }
            ?.takeIf { isNewer(it.optString("tag_name"), current) }

    /** The update as the kit's row and dialog show it; [installed] is Wildfire's version. */
    fun state(installed: String) = FireUpdate(
        "Wildfire", installed, BuildConfig.UPDATE_NAME, answer, available,
        if (progress < 0) null else FireDownload(if (sizeKnown) progress / 100f else null),
    )

    /** Where GitHub says what changed: in the version that was found, else in the one that is installed. */
    fun changes(): String = if (available != null && page.isNotEmpty()) page else "$RELEASES/tag/v${BuildConfig.VERSION_NAME}"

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
        if (BuildConfig.FIRELIGHT) { asked = false; if (pressed) answer = FireUpdateAnswer.UpToDate; return }
        if (looking) return
        looking = true
        Net.get("https://api.github.com/repos/robsretroroom/wildfire_browser/releases?per_page=30", mapOf("Accept" to "application/vnd.github+json")) { bytes ->
            val waiting = asked
            looking = false
            asked = false
            val list = bytes?.let { runCatching { JSONArray(String(it)) }.getOrNull() }
            // no answer is no look: it tries again the next time Wildfire comes to the front
            if (list == null) { answer = if (waiting) FireUpdateAnswer.Unreachable else null; return@get }
            prefs.updateChecked = System.currentTimeMillis().toString()
            take(prefs, newest(list, BuildConfig.VERSION_NAME, prefs.preReleases)?.let(::found))
            answer = if (available == null) FireUpdateAnswer.UpToDate else null
            // who pressed the row sees it there
            if (waiting) tell(prefs)
        }
    }

    /** What is kept of a release. */
    private fun found(r: JSONObject): JSONObject {
        val o = JSONObject().put("tag", r.optString("tag_name")).put("pre", r.optBoolean("prerelease")).put("page", r.optString("html_url")).put("notes", r.optString("body"))
        val assets = r.optJSONArray("assets") ?: return o
        for (j in 0 until assets.length()) {
            val name = assets.getJSONObject(j).optString("name")
            val link = assets.getJSONObject(j).optString("browser_download_url")
            if (name.endsWith(".apk") && !name.contains("debug")) o.put("apk", link)
            if (name.endsWith(".apk.sha256")) o.put("sha", link)
        }
        return o
    }

    private fun take(prefs: Prefs, o: JSONObject?) {
        prefs.updateFound = o?.toString() ?: ""
        available = o?.optString("tag")?.removePrefix("v")
        page = o?.optString("page").orEmpty()
        notes = o?.optString("notes").orEmpty()
        apkUrl = o?.optString("apk")?.ifEmpty { null }
        shaUrl = o?.optString("sha")?.ifEmpty { null }
    }

    private const val RELEASES = "https://github.com/robsretroroom/wildfire_browser/releases"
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
            .setSmallIcon(R.drawable.ic_launcher_mono)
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
