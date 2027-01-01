package app.hearth.wildfire

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import org.mozilla.geckoview.WebResponse
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

private val main = Handler(Looper.getMainLooper())

/** RUNNING; PAUSED by hand; WAITING for the connection, it goes on by itself; FAILED, it needs a press; DONE: the file is complete. */
enum class DState { RUNNING, PAUSED, WAITING, FAILED, DONE }

/** A server's answer: its status, its headers and the file, from [body]. */
class Reply(val status: Int, private val headers: Map<String, String>, val body: InputStream?) {
    constructor(r: WebResponse) : this(r.statusCode, r.headers, r.body)

    fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.trim()

    /** The file is packed for the way (gzip): the length the server names is not the file's, and a part of it can't be asked for. */
    private val packed get() = header("Content-Encoding").let { !it.isNullOrEmpty() && !it.equals("identity", ignoreCase = true) }

    /** How long the whole file is, or -1 when that is not known. */
    val length get() = if (packed) -1L else header("Content-Length")?.toLongOrNull() ?: -1L

    /** What tells this very file apart from a newer one at the same address, or null. A weak ETag does not promise the same bytes. */
    val mark get() = header("ETag")?.takeIf { it.startsWith('"') } ?: header("Last-Modified")

    /** The server gives parts of the file, and says which file it is: it can go on where it stopped. */
    val parts get() = !packed && header("Accept-Ranges").equals("bytes", ignoreCase = true) && mark != null

    /** Where the part begins that came, and how long the whole file is ("bytes 100-999/1000"); -1 where it doesn't say. */
    val range: Pair<Long, Long> get() {
        val m = Regex("bytes (\\d+)-\\d+/(\\d+|\\*)").find(header("Content-Range").orEmpty()) ?: return -1L to -1L
        return (m.groupValues[1].toLongOrNull() ?: -1L) to (m.groupValues[2].toLongOrNull() ?: -1L)
    }
}

/** A file saved from a page. [url] and [referrer] are where it comes from, [private] a private tab: then neither is kept on this device. */
class Download(val name: String, val mime: String, total: Long, val url: String = "", val referrer: String = "", val private: Boolean = false, val card: String? = null) {
    var total by mutableLongStateOf(total)
    var done by mutableLongStateOf(0L)
    var state by mutableStateOf(DState.RUNNING)
    /** The server can go on where it stopped. */
    var parts by mutableStateOf(false)
    /** See [Reply.mark]. */
    var mark: String? = null
    @Volatile var uri: Uri? = null
    /** Tells this download apart from every other one while Wildfire runs. */
    val id = count.incrementAndGet()

    /** Raised by everything that ends what runs now (a pause, removing it, going on): only who still has the newest number may write or say how it ended. */
    internal val turn = AtomicInteger()
    /** What is still being read, so stopping does not wait for the next piece. */
    @Volatile internal var body: InputStream? = null
    /** Counts in [Downloads.progress]: it loads, or has loaded since the first of those that load now. */
    internal var together by mutableStateOf(false)
    /** How often it tried to go on without getting anything. */
    internal var tries = 0

    val complete get() = state == DState.DONE

    /** What its button does, or null for none. */
    val word: String? get() = when (state) {
        DState.RUNNING -> "Pause"
        DState.DONE -> null
        else -> if (parts) "Continue" else if (url.isNotEmpty()) "Start again" else null
    }

    /** The line under its name. */
    val line: String get() {
        val size = if (total > 0) "${sizeText(done)} of ${sizeText(total)}" else "${sizeText(done)} so far"
        return when (state) {
            DState.RUNNING -> size
            DState.PAUSED -> "Paused \u00B7 $size"
            DState.WAITING -> "Waiting \u00B7 $size"
            DState.FAILED -> if (done > 0) "Failed \u00B7 $size" else "Failed"
            DState.DONE -> sizeText(total)
        }
    }

    private companion object { val count = AtomicInteger() }
}

/** Where the files lie. The tests have a folder of their own instead of Android's. */
interface DownloadStore {
    /** Makes the unfinished file, on [card] or on the internal storage without one. */
    fun create(ctx: Context, name: String, mime: String, card: String?): Uri?
    /** Writes on from [at]; what lies behind it is cut off. */
    fun open(ctx: Context, uri: Uri, at: Long): OutputStream
    /** How much of the unfinished file is there, or null when it is gone. */
    fun size(ctx: Context, uri: Uri): Long?
    /** The file is complete: from now on other apps see it. */
    fun finish(ctx: Context, uri: Uri)
    fun delete(ctx: Context, uri: Uri)
}

/** Android's Download folder. An unfinished file is "pending" there: only Wildfire sees it, and Android deletes it when nothing happened to it for a week. */
object MediaDownloads : DownloadStore {
    override fun create(ctx: Context, name: String, mime: String, card: String?): Uri? = ctx.contentResolver.insert(
        MediaStore.Downloads.getContentUri(card ?: MediaStore.VOLUME_EXTERNAL_PRIMARY),
        ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        },
    )

    override fun open(ctx: Context, uri: Uri, at: Long): OutputStream {
        val file = ctx.contentResolver.openFileDescriptor(uri, "rw") ?: throw IOException("cannot write")
        val out = android.os.ParcelFileDescriptor.AutoCloseOutputStream(file)
        try { out.channel.truncate(at); out.channel.position(at) } catch (e: Exception) { out.close(); throw e }
        return out
    }

    override fun size(ctx: Context, uri: Uri): Long? = runCatching { ctx.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } }.getOrNull()?.takeIf { it >= 0 }

    override fun finish(ctx: Context, uri: Uri) {
        ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }

    override fun delete(ctx: Context, uri: Uri) { runCatching { ctx.contentResolver.delete(uri, null, null) } }
}

/**
 * Files saved from pages, to the Download folder of the internal storage or of the SD card ([Prefs.downloadsOnCard]). They go on where they
 * stopped, also after Wildfire was closed, when the server can do that. Everything here is called on the main thread; only the bytes come on another one.
 */
object Downloads {
    val items = mutableStateListOf<Download>()

    /** Android's name for the SD card that is in the device now, null without one. The tests put their own here. */
    var sdCard: (Context) -> String? = { ctx ->
        runCatching {
            ctx.getSystemService(StorageManager::class.java).storageVolumes
                .firstOrNull { !it.isPrimary && it.isRemovable && it.state == Environment.MEDIA_MOUNTED && it.mediaStoreVolumeName != null }?.mediaStoreVolumeName
        }.getOrNull()
    }
    var store: DownloadStore = MediaDownloads
    /** Asks the server for [Download.url] with these headers, as the page would; null: no answer. The tests ask their own small server. */
    var ask: (Download, Map<String, String>, (Reply?) -> Unit) -> Unit = ::askEngine
    /** There is a connection to the internet. */
    var online: (Context) -> Boolean = { ctx -> runCatching { ctx.getSystemService(ConnectivityManager::class.java).activeNetwork != null }.getOrDefault(true) }
    /** Keeps Wildfire going in the background while something loads. */
    var keepAlive: (Context) -> Unit = { DownloadService.start(it) }
    /** A file is complete. */
    var onDone: (() -> Unit)? = null
    /** One did not work and needs a press. */
    var onFailed: (() -> Unit)? = null
    /** How long to wait before the next try, in milliseconds; after the last one it needs a press, until the connection comes back. */
    var pauses = listOf(1_000L, 5_000L, 15_000L, 30_000L, 60_000L)

    /** Something loads, or waits for the connection to go on. */
    val busy get() = items.any { it.state == DState.RUNNING || it.state == DState.WAITING }

    /** At least one file loads right now. */
    val running get() = items.any { it.state == DState.RUNNING }

    /** How far all files that load are together, 0 to 1; a finished one counts until the last of them is done. Null when nothing loads, or a size is not known. */
    val progress: Float? get() {
        if (!running) return null
        val all = items.filter { it.together && (it.state == DState.RUNNING || it.complete) }
        if (all.isEmpty() || all.any { it.total <= 0 && !it.complete }) return null
        val size = all.sumOf { if (it.complete) it.done else it.total }
        return if (size <= 0) null else (all.sumOf { it.done }.toDouble() / size).toFloat()
    }

    /** How the last ones ended, once nothing loads: true for well, false when one failed, null when there is nothing to say (paused, waiting, taken off the list). */
    val ended: Boolean? get() {
        val all = items.filter { it.together }
        return if (running || all.isEmpty()) null else if (all.any { it.state == DState.FAILED }) false else if (all.all { it.complete }) true else null
    }

    private var loaded = false
    private var watching: ConnectivityManager.NetworkCallback? = null

    // ---- the list, kept over a restart ----

    /** Reads the list once: when the screen is made anew, what loads goes on. What Wildfire's end interrupted goes on by itself. */
    fun load(ctx: Context, prefs: Prefs) {
        if (loaded) return
        loaded = true
        val app = ctx.applicationContext
        items.clear()
        items.addAll(read(prefs.downloads))
        watch(app, prefs)
        items.filter { it.state == DState.WAITING }.forEach { retry(app, prefs, it) }
    }

    /** As if Wildfire was just started: for the tests. */
    internal fun forget() { items.clear(); loaded = false }

    private fun save(prefs: Prefs) {
        val done = items.filter { it.complete && it.uri != null }.take(100).toSet()
        val list = JSONArray()
        items.filter { it in done || !it.complete }.forEach { d ->
            val o = JSONObject().put("name", d.name).put("mime", d.mime).put("total", d.total).put("done", d.done).put("uri", d.uri?.toString().orEmpty())
            // one that loads goes on after a restart
            o.put("state", (if (d.state == DState.RUNNING) DState.WAITING else d.state).name)
            if (d.card != null) o.put("card", d.card)
            // nothing of a private tab's pages is kept: such a file can't go on after a restart
            if (!d.private && !d.complete) o.put("url", d.url).put("referrer", d.referrer).put("parts", d.parts).put("mark", d.mark.orEmpty())
            list.put(o)
        }
        prefs.downloads = list.toString()
    }

    private fun read(saved: String): List<Download> {
        // up to 0.3.0-rc7: only what is done, one line each
        if (!saved.startsWith("[")) return saved.lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size == 3) Download(p[0], p[2], -1).apply { state = DState.DONE; uri = Uri.parse(p[1]) } else null
        }
        val list = runCatching { JSONArray(saved) }.getOrNull() ?: return emptyList()
        return (0 until list.length()).mapNotNull { list.optJSONObject(it) }.map { o ->
            Download(o.optString("name"), o.optString("mime"), o.optLong("total", -1), o.optString("url"), o.optString("referrer"), card = o.optString("card").ifEmpty { null }).apply {
                done = o.optLong("done")
                uri = o.optString("uri").ifEmpty { null }?.let(Uri::parse)
                parts = o.optBoolean("parts")
                mark = o.optString("mark").ifEmpty { null }
                val was = runCatching { DState.valueOf(o.optString("state")) }.getOrDefault(DState.FAILED)
                state = if (was == DState.WAITING && !parts) DState.FAILED else was
            }
        }
    }

    // ---- what the player does ----

    /** Saves the file a page gave ([reply]): on [card], the SD card's name from [sdCard], or on the internal storage without one. */
    fun start(ctx: Context, prefs: Prefs, reply: Reply, name: String, mime: String, card: String?, url: String = "", referrer: String = "", private: Boolean = false): Download {
        val app = ctx.applicationContext
        val web = url.startsWith("http://") || url.startsWith("https://")
        val d = Download(name, mime, reply.length, if (web) url else "", referrer, private, card)
        items.add(0, d)
        val body = reply.body
        if (body == null) { d.state = DState.FAILED; save(prefs); return d }
        adopt(d, reply)
        d.parts = d.parts && web
        run(app, prefs, d, d.turn.incrementAndGet(), body, 0L)
        return d
    }

    /** What the button of [d] does: Pause, Continue or Start again. False when its SD card is not in the device: then nothing changes. */
    fun press(ctx: Context, prefs: Prefs, d: Download): Boolean {
        val app = ctx.applicationContext
        if (d.state == DState.RUNNING) { pause(prefs, d); return true }
        if (d.word == null) return true
        if (!cardThere(app, d)) return false
        d.tries = 0
        goOn(app, prefs, d)
        return true
    }

    fun pause(prefs: Prefs, d: Download) {
        if (d.state != DState.RUNNING && d.state != DState.WAITING) return
        halt(d)
        d.state = DState.PAUSED
        save(prefs)
    }

    /** Everything that loads or waits is paused: Android gives a download six hours a day in the background. */
    fun pauseAll(prefs: Prefs) = items.filter { it.state == DState.RUNNING || it.state == DState.WAITING }.forEach { pause(prefs, it) }

    /** Takes [d] off the list. A finished file stays; of an unfinished one what is loaded so far is deleted. */
    fun remove(ctx: Context, prefs: Prefs, d: Download) {
        val app = ctx.applicationContext
        val whole = d.complete
        halt(d)
        items.remove(d)
        save(prefs)
        if (!whole) thread(name = "remove download") {
            // the lock: a file that is just being made is known afterwards
            val file = synchronized(d) { d.uri }
            if (file != null) store.delete(app, file)
        }
    }

    /** Takes every finished download off the list. The files stay, and so does everything that is not complete. */
    fun clear(prefs: Prefs) { items.removeAll { it.complete }; save(prefs) }

    // ---- how it loads ----

    private fun cardThere(app: Context, d: Download) = d.card == null || sdCard(app) == d.card

    /** Ends what runs for [d]. Closing may wait for the server, so not on this thread. */
    private fun halt(d: Download) {
        d.turn.incrementAndGet()
        val body = d.body ?: return
        d.body = null
        thread(name = "stop download") { runCatching { body.close() } }
    }

    /** [d] loads now. When nothing else does, the percent begins anew with it. */
    private fun loads(d: Download) {
        val goesOn = d.together && (d.state == DState.RUNNING || d.state == DState.WAITING)
        if (!goesOn && items.none { it !== d && (it.state == DState.RUNNING || it.state == DState.WAITING) }) items.forEach { it.together = false }
        d.together = true
        d.state = DState.RUNNING
    }

    private fun adopt(d: Download, reply: Reply) {
        d.total = reply.length
        d.mark = reply.mark
        d.parts = reply.parts && d.url.isNotEmpty()
    }

    /** Asks for the rest of [d], or for all of it when there is nothing to go on from. */
    private fun goOn(app: Context, prefs: Prefs, d: Download) {
        val mine = d.turn.incrementAndGet()
        loads(d)
        save(prefs)
        keepAlive(app)
        thread(name = "download") {
            // the lock: what ran before has written its last byte
            val there = synchronized(d) { d.uri?.let { store.size(app, it) } }
            main.post {
                if (d.turn.get() != mine) return@post
                if (there == null) d.uri = null
                val from = if (d.parts && there != null) there else 0L
                if (from > 0 && from == d.total) { settle(app, prefs, d, mine, from); return@post }
                val mark = d.mark
                val part = from > 0 && mark != null
                d.done = if (part) from else d.done
                val headers = if (part && mark != null) mapOf("Range" to "bytes=$from-", "If-Range" to mark, "Accept-Encoding" to "identity") else emptyMap()
                ask(d, headers) { reply ->
                    if (d.turn.get() != mine) { close(reply); return@ask }
                    val body = reply?.body
                    when {
                        reply == null -> lost(app, prefs, d)
                        // a page in place of the file: the address was only good once, or wants a new sign-in
                        !part && isPage(reply.header("Content-Type")) && !isPage(d.mime) -> { close(reply); fail(prefs, d) }
                        !part && reply.status in 200..299 && body != null -> { adopt(d, reply); d.done = 0; run(app, prefs, d, mine, body, 0L) }
                        part && reply.status == 206 && body != null && reply.range.first == from && (reply.range.second == d.total || reply.range.second < 0 || d.total <= 0) -> {
                            if (d.total <= 0) d.total = reply.range.second
                            run(app, prefs, d, mine, body, from)
                        }
                        // too much to do, or a fault that passes
                        reply.status >= 500 || reply.status == 408 || reply.status == 429 -> { close(reply); lost(app, prefs, d) }
                        // the file is another one now, or the server gives no parts: nothing is deleted before the player starts it again
                        part && reply.status in listOf(200, 206, 416) -> { close(reply); d.parts = false; fail(prefs, d) }
                        else -> { close(reply); fail(prefs, d) }
                    }
                }
            }
        }
    }

    private fun isPage(type: String?) = type != null && type.substringBefore(';').trim().equals("text/html", ignoreCase = true)

    private fun close(reply: Reply?) { val b = reply?.body ?: return; thread(name = "stop download") { runCatching { b.close() } } }

    /** Writes [body] into the file of [d], from [from] on. */
    private fun run(app: Context, prefs: Prefs, d: Download, mine: Int, body: InputStream, from: Long) {
        loads(d)
        d.body = body
        save(prefs)
        keepAlive(app)
        thread(name = "download") {
            var count = from
            var writes = true
            val seen = java.util.concurrent.atomic.AtomicLong(from)
            val told = java.util.concurrent.atomic.AtomicBoolean(true)
            try {
                val out = synchronized(d) {
                    if (d.turn.get() != mine) throw IOException("stopped")
                    writes = false
                    val file = d.uri ?: store.create(app, d.name, d.mime, d.card)?.also { d.uri = it } ?: throw IOException("no place to save")
                    store.open(app, file, from).also { writes = true }
                }
                main.post { if (d.turn.get() == mine) save(prefs) }
                body.use { input ->
                    out.use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            synchronized(d) {
                                if (d.turn.get() != mine) throw IOException("stopped")
                                writes = false
                                o.write(buf, 0, n)
                                writes = true
                            }
                            count += n
                            // four times a second at most, and always the newest number, also when nothing comes after it
                            seen.set(count)
                            if (told.compareAndSet(true, false)) main.postDelayed({ told.set(true); if (d.turn.get() == mine) { d.done = seen.get(); d.tries = 0 } }, 250)
                        }
                    }
                }
            } catch (e: Exception) {
                runCatching { body.close() }
                val c = count
                val full = !writes
                main.post {
                    if (d.turn.get() != mine) return@post
                    if (c > from) d.tries = 0
                    d.done = c
                    // no room left, or the card is gone: trying again by itself would not help
                    if (full) fail(prefs, d) else lost(app, prefs, d)
                }
                return@thread
            }
            val c = count
            main.post { if (d.turn.get() == mine) { if (c > from) d.tries = 0; settle(app, prefs, d, mine, c) } }
        }
    }

    /** The server sent all it had: the file is only done when its size is right. Cut off, it goes on; too long, it is another file. */
    private fun settle(app: Context, prefs: Prefs, d: Download, mine: Int, size: Long) {
        d.body = null
        d.done = size
        val file = d.uri
        if (d.total > 0 && size < d.total) { lost(app, prefs, d); return }
        if (file == null || (d.total > 0 && size > d.total)) { d.parts = false; fail(prefs, d); return }
        thread(name = "download") {
            val ok = runCatching { store.finish(app, file) }.isSuccess
            main.post {
                if (d.turn.get() != mine) return@post
                if (!ok) { fail(prefs, d); return@post }
                d.total = size
                d.state = DState.DONE
                save(prefs)
                onDone?.invoke()
            }
        }
    }

    private fun fail(prefs: Prefs, d: Download) { d.turn.incrementAndGet(); d.body = null; d.state = DState.FAILED; save(prefs); onFailed?.invoke() }

    /** The connection broke. It goes on by itself where it stopped, when the server can do that. */
    private fun lost(app: Context, prefs: Prefs, d: Download) {
        if (!d.parts) { fail(prefs, d); return }
        d.turn.incrementAndGet()
        d.body = null
        d.state = DState.WAITING
        save(prefs)
        retry(app, prefs, d)
    }

    /** Tries again after a while; without a connection it only waits for one ([watch]). */
    private fun retry(app: Context, prefs: Prefs, d: Download) {
        keepAlive(app)
        val mine = d.turn.get()
        if (!online(app)) return
        val wait = pauses.getOrNull(d.tries) ?: run { fail(prefs, d); return }
        d.tries++
        main.postDelayed({ if (d.turn.get() == mine && d.state == DState.WAITING) { if (cardThere(app, d)) goOn(app, prefs, d) else fail(prefs, d) } }, wait)
    }

    /** The connection is back: everything that waits goes on at once. */
    internal fun connected(app: Context, prefs: Prefs) = items.filter { it.state == DState.WAITING }.forEach { if (cardThere(app, it)) { it.tries = 0; goOn(app, prefs, it) } }

    private fun watch(app: Context, prefs: Prefs) {
        if (watching != null) return
        val back = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { main.post { connected(app, prefs) } }
        }
        runCatching { app.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(back); watching = back }
    }

    /** Through Firefox's engine, so the site sees the same browser and its sign-in as when the page gave the file. */
    private fun askEngine(d: Download, headers: Map<String, String>, done: (Reply?) -> Unit) {
        val rt = Engine.runtime ?: return done(null)
        val b = WebRequest.Builder(d.url)
        if (d.referrer.isNotEmpty()) b.referrer(d.referrer)
        headers.forEach { (k, v) -> b.header(k, v) }
        val flags = if (d.private) GeckoWebExecutor.FETCH_FLAGS_PRIVATE else GeckoWebExecutor.FETCH_FLAGS_NONE
        runCatching { GeckoWebExecutor(rt).fetch(b.build(), flags).accept({ r -> done(r?.let(::Reply)) }, { done(null) }) }.onFailure { done(null) }
    }

    /** Opens a finished file in the app that handles its type. False when no app can. */
    fun open(ctx: Context, d: Download): Boolean {
        val u = d.uri ?: return false
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(u, d.mime.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(i) }.isSuccess
    }
}
