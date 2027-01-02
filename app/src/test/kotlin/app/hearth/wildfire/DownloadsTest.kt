package app.hearth.wildfire

import android.content.Context
import android.net.Uri
import android.os.Looper
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.Collections
import kotlin.concurrent.thread

/** Downloads that stop and go on, with a small real server and real files. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DownloadsTest {
    @get:org.junit.Rule(order = -1)
    val quick = QuickClock()

    @get:org.junit.Rule(order = -1)
    val frames = FreshFrames()

    /** Gives [file] over HTTP, the way the switches say, and remembers what it was asked. */
    private class Server(var file: ByteArray) {
        /** It gives parts, and says so. */
        var parts = true
        var mark = "\"one\""
        /** After so many bytes the connection breaks, once; or it only stays quiet until [quiet] is off. */
        @Volatile var cutAfter = -1
        @Volatile var quietAfter = -1
        /** It names a length that is this much more than what it sends, and ends as if that was all. */
        var missing = 0
        var type = "application/zip"
        val asked: MutableList<Map<String, String>> = Collections.synchronizedList(ArrayList())
        private val socket = ServerSocket(0, 50, java.net.InetAddress.getLoopbackAddress())
        private val open: MutableList<Socket> = Collections.synchronizedList(ArrayList())
        val url = "http://127.0.0.1:${socket.localPort}/file.zip"

        init { thread(isDaemon = true) { while (true) { val s = runCatching { socket.accept() }.getOrNull() ?: break; open += s; thread(isDaemon = true) { runCatching { answer(s) }; runCatching { s.close() } } } } }

        private fun answer(s: Socket) {
            val r = s.getInputStream().bufferedReader()
            r.readLine() ?: return
            val h = HashMap<String, String>()
            while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break; h[l.substringBefore(':').lowercase()] = l.substringAfter(':').trim() }
            asked += h
            val from = h["range"]?.removePrefix("bytes=")?.substringBefore('-')?.toIntOrNull()
            val part = parts && from != null && h["if-range"] == mark
            val body = if (part) file.copyOfRange(from!!, file.size) else file
            val out = s.getOutputStream()
            out.write(buildString {
                append(if (part) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                append("Content-Type: $type\r\nContent-Length: ${body.size + missing}\r\nConnection: close\r\n")
                if (parts) append("Accept-Ranges: bytes\r\nETag: $mark\r\n")
                if (part) append("Content-Range: bytes $from-${file.size - 1}/${file.size}\r\n")
                append("\r\n")
            }.toByteArray())
            val cut = cutAfter
            val quiet = quietAfter
            when {
                cut >= 0 -> { cutAfter = -1; out.write(body, 0, cut); out.flush() }
                quiet >= 0 -> { out.write(body, 0, quiet); out.flush(); while (quietAfter >= 0 && !s.isClosed) Thread.sleep(10) }
                else -> { out.write(body); out.flush() }
            }
        }

        fun end() { quietAfter = -1; socket.close(); open.toList().forEach { runCatching { it.close() } } }
    }

    /** A folder in place of Android's: what is finished gets its own list. */
    private class Folder(private val dir: File) : DownloadStore {
        val finished: MutableList<String> = Collections.synchronizedList(ArrayList())
        private var n = 0
        fun file(uri: Uri) = File(uri.path!!)
        override fun create(ctx: Context, name: String, mime: String, card: String?): Uri? = Uri.fromFile(File(dir, "${n++}_$name").apply { createNewFile() })
        override fun open(ctx: Context, uri: Uri, at: Long): OutputStream {
            val f = RandomAccessFile(file(uri), "rw").apply { setLength(at); seek(at) }
            return object : OutputStream() {
                override fun write(b: Int) = f.write(b)
                override fun write(b: ByteArray, off: Int, len: Int) = f.write(b, off, len)
                override fun close() = f.close()
            }
        }
        override fun size(ctx: Context, uri: Uri): Long? = file(uri).takeIf { it.exists() }?.length()
        override fun finish(ctx: Context, uri: Uri) { finished += uri.toString() }
        override fun delete(ctx: Context, uri: Uri) { file(uri).delete() }
    }

    private val app = RuntimeEnvironment.getApplication()
    private val prefs = Prefs(app)
    private val main = shadowOf(Looper.getMainLooper())
    private val bytes = ByteArray(300_000) { (it * 31 + it / 251).toByte() }
    private lateinit var server: Server
    private lateinit var folder: Folder
    private var ended = 0
    private var failures = 0
    private val before = listOf(Downloads.store, Downloads.ask, Downloads.online, Downloads.pauses, Downloads.sdCard, Downloads.onDone, Downloads.onFailed)

    @Before fun set() {
        server = Server(bytes)
        folder = Folder(File(app.cacheDir, "downloads-${System.nanoTime()}").apply { mkdirs() })
        prefs.downloads = ""
        Downloads.forget()
        Downloads.store = folder
        Downloads.ask = ::ask
        Downloads.online = { true }
        Downloads.pauses = listOf(1L, 1L, 1L)
        Downloads.onDone = { ended++ }
        Downloads.onFailed = { failures++ }
    }

    @Suppress("UNCHECKED_CAST")
    @After fun back() {
        Downloads.items.toList().forEach { Downloads.pause(prefs, it) }
        server.end()
        Downloads.forget()
        Downloads.store = before[0] as DownloadStore
        Downloads.ask = before[1] as (Download, Map<String, String>, (Reply?) -> Unit) -> Unit
        Downloads.online = before[2] as (Context) -> Boolean
        Downloads.pauses = before[3] as List<Long>
        Downloads.sdCard = before[4] as (Context) -> String?
        Downloads.onDone = before[5] as (() -> Unit)?
        Downloads.onFailed = before[6] as (() -> Unit)?
    }

    /** Asks as Firefox's engine does: on another thread, with the answer on the main one. */
    private fun ask(d: Download, headers: Map<String, String>, done: (Reply?) -> Unit) = askUrl(d.url, headers, done)

    private fun askUrl(url: String, headers: Map<String, String>, done: (Reply?) -> Unit) {
        val back = android.os.Handler(Looper.getMainLooper())
        thread(isDaemon = true) {
            val r = runCatching {
                val c = URL(url).openConnection() as HttpURLConnection
                headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
                val status = c.responseCode
                Reply(status, c.headerFields.filterKeys { it != null }.mapValues { it.value.joinToString(",") }, if (status < 400) c.inputStream else c.errorStream)
            }.getOrNull()
            back.post { done(r) }
        }
    }

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!ok()) { assertTrue("$what: ${Downloads.items.map { "${it.state} ${it.done} of ${it.total}" }}", System.currentTimeMillis() < end); main.idleFor(java.time.Duration.ofMillis(5)); Thread.sleep(5) }
    }

    /** As a page gives a file: the answer is there already. */
    private fun begin(private: Boolean = false, card: String? = null): Download {
        var d: Download? = null
        askUrl(server.url, emptyMap()) { r -> d = Downloads.start(app, prefs, r!!, "file.zip", "application/zip", card, server.url, "https://example.org/", private) }
        until("start") { d != null }
        return d!!
    }

    private fun whole(d: Download) {
        until("done") { d.state == DState.DONE }
        assertArrayEquals(bytes, folder.file(d.uri!!).readBytes())
        assertEquals(listOf(d.uri.toString()), folder.finished.toList())
        assertEquals(1, ended)
    }

    @Test fun loadsToTheEnd() {
        val d = begin()
        whole(d)
        assertNull(d.word)
        assertEquals(bytes.size.toLong(), d.total)
    }

    /** The percent in the bar is that of all files together: a finished one counts until the last is done, a paused one doesn't. */
    @Test fun percentOfAllTogether() {
        fun one(size: Long, have: Long, how: DState) = Download("a", "", size).apply { done = have; state = how; together = true; Downloads.items.add(this) }
        assertNull(Downloads.progress)
        val a = one(100, 50, DState.RUNNING)
        assertEquals(0.5f, Downloads.progress!!, 0.001f)
        val b = one(300, 0, DState.RUNNING)
        assertEquals(0.125f, Downloads.progress!!, 0.001f)
        a.done = 100; a.state = DState.DONE
        assertEquals(0.25f, Downloads.progress!!, 0.001f)
        val c = one(1000, 900, DState.PAUSED)
        assertEquals(0.25f, Downloads.progress!!, 0.001f)
        val u = one(-1, 10, DState.RUNNING)
        assertNull("a size is not known", Downloads.progress)
        u.state = DState.DONE
        assertEquals(110f / 410f, Downloads.progress!!, 0.001f)
        b.state = DState.DONE
        assertNull(Downloads.progress)
        assertNull("one is only paused", Downloads.ended)
        c.together = false
        assertEquals(true, Downloads.ended)
        b.state = DState.FAILED
        assertEquals(false, Downloads.ended)
    }

    /** What was done before doesn't count for the next one. */
    @Test fun percentBeginsAnew() {
        whole(begin())
        assertEquals(true, Downloads.ended)
        server.quietAfter = 150_000
        val d = begin()
        until("half of it") { d.done == 150_000L }
        assertEquals(0.5f, Downloads.progress!!, 0.001f)
        Downloads.press(app, prefs, d)
        assertNull(Downloads.progress)
        assertNull("paused: nothing to say", Downloads.ended)
    }

    /** Pause ends the transfer and keeps what is there; Continue asks for the rest only, and for the same file. */
    @Test fun pauseAndContinue() {
        server.quietAfter = 100_000
        val d = begin()
        until("some of it") { folder.size(app, d.uri ?: return@until false) == 100_000L }
        assertEquals("Pause", d.word)
        Downloads.press(app, prefs, d)
        assertEquals(DState.PAUSED, d.state)
        assertEquals("Continue", d.word)
        assertTrue(d.line, d.line.startsWith("Paused \u00B7 "))
        server.quietAfter = -1
        main.idleFor(java.time.Duration.ofSeconds(120))
        assertEquals("a paused one never goes on by itself", DState.PAUSED, d.state)
        assertEquals(1, server.asked.size)
        Downloads.connected(app, prefs)
        assertEquals("nor when the connection comes back", DState.PAUSED, d.state)
        Downloads.press(app, prefs, d)
        whole(d)
        assertEquals("bytes=100000-", server.asked[1]["range"])
        assertEquals("\"one\"", server.asked[1]["if-range"])
    }

    /** The connection breaks: it goes on by itself where it stopped. */
    @Test fun goesOnAfterALostConnection() {
        server.cutAfter = 70_000
        val d = begin()
        whole(d)
        assertEquals(2, server.asked.size)
        assertEquals("bytes=70000-", server.asked[1]["range"])
    }

    /** Without a connection it waits for one, however long, and goes on as soon as it is back. */
    @Test fun waitsForTheConnection() {
        Downloads.online = { false }
        server.cutAfter = 70_000
        val d = begin()
        until("waiting") { d.state == DState.WAITING }
        main.idleFor(java.time.Duration.ofHours(2))
        assertEquals(DState.WAITING, d.state)
        assertEquals(1, server.asked.size)
        assertTrue(Downloads.busy)
        Downloads.online = { true }
        Downloads.connected(app, prefs)
        whole(d)
    }

    /** A server that is gone: after some tries it stands still, and nothing is lost. */
    @Test fun givesUpAfterAWhile() {
        server.cutAfter = 70_000
        Downloads.ask = { _, _, done -> done(null) }
        val d = begin()
        until("failed") { d.state == DState.FAILED }
        assertEquals("told once", 1, failures)
        assertEquals("Continue", d.word)
        assertEquals(70_000L, folder.size(app, d.uri!!))
        Downloads.ask = ::ask
        Downloads.press(app, prefs, d)
        whole(d)
    }

    /** The server gives no parts: the button says so, and it starts from the beginning only when it is pressed. */
    @Test fun startsAgainWithoutParts() {
        server.parts = false
        server.cutAfter = 70_000
        val d = begin()
        until("failed") { d.state == DState.FAILED }
        assertEquals("Start again", d.word)
        main.idleFor(java.time.Duration.ofSeconds(120))
        assertEquals(1, server.asked.size)
        Downloads.press(app, prefs, d)
        whole(d)
        assertNull(server.asked[1]["range"])
    }

    /** Another file stands at the address now: nothing of it is put behind the old part. */
    @Test fun neverMixesTwoFiles() {
        server.cutAfter = 70_000
        Downloads.online = { false }
        val d = begin()
        until("waiting") { d.state == DState.WAITING }
        server.mark = "\"two\""
        Downloads.press(app, prefs, d)
        until("failed") { d.state == DState.FAILED }
        assertEquals("Start again", d.word)
        assertEquals("the old part stays until it is started again", 70_000L, folder.size(app, d.uri!!))
        Downloads.press(app, prefs, d)
        whole(d)
    }

    /** A sign-in page in place of the file is not saved as the file. */
    @Test fun aPageIsNotTheFile() {
        server.parts = false
        server.cutAfter = 70_000
        val d = begin()
        until("failed") { d.state == DState.FAILED }
        server.type = "text/html; charset=utf-8"
        Downloads.press(app, prefs, d)
        until("asked") { server.asked.size == 2 }
        until("failed again") { d.state == DState.FAILED }
        assertEquals(70_000L, folder.size(app, d.uri!!))
    }

    /** One that ends too early, as if it was complete, never counts as done. */
    @Test fun onlyTheRightSizeIsDone() {
        server.parts = false
        server.missing = 5
        // read as Firefox's engine may give it: the end comes without an error
        val r = Reply(200, mapOf("Content-Length" to "${bytes.size + 5}"), bytes.inputStream())
        val d = Downloads.start(app, prefs, r, "file.zip", "application/zip", null, server.url)
        until("ended") { d.state != DState.RUNNING }
        assertEquals(DState.FAILED, d.state)
        assertEquals(0, ended)
        assertTrue(folder.finished.isEmpty())
        // more than it said: not the file either
        val e = Downloads.start(app, prefs, Reply(200, mapOf("Content-Length" to "10"), bytes.inputStream()), "file.zip", "application/zip", null, server.url)
        until("ended") { e.state != DState.RUNNING }
        assertEquals(DState.FAILED, e.state)
        // packed for the way: the length is the packed one and says nothing about the file
        val p = Downloads.start(app, prefs, Reply(200, mapOf("content-length" to "10", "content-encoding" to "gzip"), bytes.inputStream()), "file.txt", "text/plain", null, server.url)
        until("ended") { p.state != DState.RUNNING }
        assertEquals(DState.DONE, p.state)
        assertEquals(bytes.size.toLong(), p.total)
    }

    /** X deletes the unfinished part, also while it loads; of a finished one the file stays. "Clear finished" leaves what is not complete. */
    @Test fun removeDeletesOnlyThePart() {
        val done = begin()
        whole(done)
        server.quietAfter = 50_000
        val d = begin()
        until("some of it") { folder.size(app, d.uri ?: return@until false) == 50_000L }
        val part = folder.file(d.uri!!)
        Downloads.clear(prefs)
        assertEquals(listOf(d), Downloads.items.toList())
        assertTrue(folder.file(done.uri!!).exists())
        Downloads.remove(app, prefs, d)
        assertTrue(Downloads.items.isEmpty())
        until("deleted") { !part.exists() }
        assertTrue("a finished file is never deleted", folder.file(done.uri!!).exists())
        assertFalse(Downloads.busy)
    }

    /** After a restart the list is still there: what was paused waits for a press, what loaded goes on by itself. */
    @Test fun survivesARestart() {
        server.quietAfter = 50_000
        val paused = begin()
        until("some of it") { folder.size(app, paused.uri ?: return@until false) == 50_000L }
        Downloads.pause(prefs, paused)
        val running = begin()
        until("some of it") { folder.size(app, running.uri ?: return@until false) == 50_000L }
        val hidden = begin(private = true)
        until("some of it") { folder.size(app, hidden.uri ?: return@until false) == 50_000L }
        val saved = prefs.downloads
        assertEquals("nothing of a private tab is kept but the file's name", 2, Regex("http:").findAll(saved).count())
        // Wildfire is ended by Android: nothing more is saved
        Downloads.items.toList().forEach { Downloads.pause(prefs, it) }
        server.quietAfter = -1
        prefs.downloads = saved
        Downloads.forget()
        ended = 0
        Downloads.load(app, prefs)
        assertEquals(3, Downloads.items.size)
        val (h, r, p) = Downloads.items.toList()
        until("goes on") { r.state == DState.DONE }
        assertArrayEquals(bytes, folder.file(r.uri!!).readBytes())
        assertEquals("bytes=50000-", server.asked.last()["range"])
        assertEquals(DState.PAUSED, p.state)
        assertEquals("Continue", p.word)
        assertEquals(DState.FAILED, h.state)
        assertNull("its address is not known any more", h.word)
        Downloads.press(app, prefs, p)
        until("done") { p.state == DState.DONE }
        assertArrayEquals(bytes, folder.file(p.uri!!).readBytes())
        // the screen made anew: the list is not read again
        Downloads.load(app, prefs)
        assertTrue(r in Downloads.items && p in Downloads.items)
    }

    /** The list of 0.3.0-rc7 and older is taken over. */
    @Test fun readsTheOldList() {
        prefs.downloads = "manual.pdf\tcontent://media/external/downloads/7\tapplication/pdf\nmap.png\tcontent://media/external/downloads/8\timage/png"
        Downloads.load(app, prefs)
        assertEquals(listOf("manual.pdf", "map.png"), Downloads.items.map { it.name })
        assertTrue(Downloads.items.all { it.complete })
        assertEquals("content://media/external/downloads/8", Downloads.items[1].uri.toString())
    }

    /** The SD card is out: nothing changes and nothing is deleted; with the card back it goes on. */
    @Test fun waitsForItsCard() {
        Downloads.sdCard = { "1234-5678" }
        server.quietAfter = 50_000
        val d = begin(card = "1234-5678")
        until("some of it") { folder.size(app, d.uri ?: return@until false) == 50_000L }
        Downloads.pause(prefs, d)
        server.quietAfter = -1
        Downloads.sdCard = { null }
        assertFalse(Downloads.press(app, prefs, d))
        assertEquals(DState.PAUSED, d.state)
        assertEquals(50_000L, folder.size(app, d.uri!!))
        Downloads.sdCard = { "1234-5678" }
        assertTrue(Downloads.press(app, prefs, d))
        whole(d)
    }

    /** While something loads, a service with a notification keeps Wildfire going; it ends when nothing loads. */
    @Test fun goesOnInTheBackground() {
        server.quietAfter = 150_000
        val d = begin()
        val asked = shadowOf(app).nextStartedService
        assertEquals(DownloadService::class.java.name, asked.component?.className)
        until("half of it") { d.done == 150_000L }
        val c = org.robolectric.Robolectric.buildService(DownloadService::class.java, asked).create().startCommand(0, 1)
        val s = shadowOf(c.get())
        val n = s.lastForegroundNotification
        assertNotNull(n)
        assertEquals("file.zip", n.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertEquals(50, n.extras.getInt(android.app.Notification.EXTRA_PROGRESS))
        assertFalse(s.isStoppedBySelf)
        server.quietAfter = -1
        // the quiet server ends the connection there; it goes on by itself
        whole(d)
        main.idleFor(java.time.Duration.ofSeconds(2))
        assertTrue(s.isStoppedBySelf)
        c.destroy()
    }

    /** Android ends the service after six hours: what loads is paused, and what is there stays. */
    @Test fun pausesWhenAndroidEndsIt() {
        server.quietAfter = 50_000
        val d = begin()
        until("some of it") { folder.size(app, d.uri ?: return@until false) == 50_000L }
        val c = org.robolectric.Robolectric.buildService(DownloadService::class.java).create().startCommand(0, 1)
        c.get().onTimeout(1, 1)
        assertEquals(DState.PAUSED, d.state)
        assertTrue(shadowOf(c.get()).isStoppedBySelf)
        assertEquals(50_000L, folder.size(app, d.uri!!))
        c.destroy()
    }
}
