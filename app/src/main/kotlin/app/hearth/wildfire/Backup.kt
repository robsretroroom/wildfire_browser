package app.hearth.wildfire

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Wildfire's backup: one JSON file with the bookmarks, their folders and the settings, in its own folder inside Hearth's
 * (Documents/Hearth/Wildfire). Open tabs, history, downloads and saved passwords are left out: passwords stay encrypted on this
 * device only.
 */
object Backup {
    const val FOLDER = "Documents/Hearth/Wildfire"

    /** Settings that belong to this install, not to a backup. */
    internal val skip = setOf(
        "openTabs", "currentTab", "downloads", "downloadsOnCard", "hearthLook", "hearthConfirm", "hearthLetter", "hearthVolume", "addonChecked", "updateChecked", "updateFound", "updateTold", "setupStep", "askedFor", "backupAt", "bookmarks", "emptyFolders",
    )

    fun json(ctx: Context, prefs: Prefs): String {
        val o = JSONObject()
        o.put("app", "Wildfire").put("format", 1).put("version", BuildConfig.VERSION_NAME)
        o.put("bookmarks", JSONArray().apply {
            prefs.bookmarks.forEach { put(JSONObject().put("title", it.title).put("url", it.url).put("folder", it.folder)) }
        })
        o.put("emptyFolders", JSONArray(prefs.emptyFolders.lines().filter { it.isNotBlank() }))
        val settings = JSONObject()
        ctx.getSharedPreferences("wildfire", Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (k in skip) return@forEach
            when (v) {
                is Boolean -> settings.put(k, JSONObject().put("b", v))
                is Int -> settings.put(k, JSONObject().put("i", v))
                is String -> settings.put(k, JSONObject().put("s", v))
            }
        }
        o.put("settings", settings)
        return o.toString(2)
    }

    /** A backup in the folder, one that this Wildfire wrote. */
    class Saved(val name: String, val uri: Uri)

    /** The folder with the backups: Android's in the app, a list in the tests. */
    interface Shelf {
        /** Only this Wildfire's own backups. Any other file there is not in it, so nothing else can ever be deleted. */
        fun all(): List<Saved>
        /** Writes a whole file or none. */
        fun write(name: String, bytes: ByteArray): Saved
        fun read(it: Saved): String?
        fun delete(it: Saved)
    }

    /** One thread for the backups Wildfire makes by itself. */
    val io: java.util.concurrent.Executor = java.util.concurrent.Executors.newSingleThreadExecutor()

    internal var shelf: (Context) -> Shelf = { AndroidShelf(it) }

    private const val PREFIX = "wildfire-backup-"
    const val KEEP = 10
    private const val WEEK = 7 * 24 * 3600_000L

    internal fun isBackup(name: String) = name.startsWith(PREFIX) && name.endsWith(".json")

    private fun newestFirst(s: Shelf) = s.all().filter { isBackup(it.name) }.sortedByDescending { it.name }

    /**
     * Writes a new backup and returns its file name. Needs no permission (Android 12 and newer). Of all that Wildfire wrote the newest ten
     * stay. The one just written is always one of them, also when a wrong clock gave the others later dates.
     */
    @Synchronized
    fun write(ctx: Context, prefs: Prefs, now: Long = System.currentTimeMillis()): String {
        val s = shelf(ctx)
        val new = s.write(PREFIX + SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ROOT).format(Date(now)) + ".json", json(ctx, prefs).toByteArray())
        prefs.backupAt = now.toString()
        // the backup is there: an old one that can't be deleted does not make it a failed one
        runCatching { newestFirst(s).filter { it.uri != new.uri }.drop(KEEP - 1).forEach { old -> runCatching { s.delete(old) } } }
        return new.name
    }

    /** Whether anything is different from the newest backup. What belongs to this device and Wildfire's version don't count. */
    internal fun changed(ctx: Context, prefs: Prefs): Boolean {
        val s = shelf(ctx)
        return runCatching {
            val newest = newestFirst(s).firstOrNull()?.let { s.read(it) } ?: return true
            plain(JSONObject(newest)) != plain(JSONObject(json(ctx, prefs)))
        }.getOrDefault(true)
    }

    private fun plain(o: JSONObject): String {
        o.remove("version")
        o.optJSONObject("settings")?.let { s -> skip.forEach { s.remove(it) } }
        return sorted(o)
    }

    /** The same text for the same content, whatever order the keys came in. */
    private fun sorted(v: Any?): String = when (v) {
        is JSONObject -> v.keys().asSequence().sorted().joinToString(",", "{", "}") { JSONObject.quote(it) + ":" + sorted(v.get(it)) }
        is JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { sorted(v.get(it)) }
        is String -> JSONObject.quote(v)
        else -> v.toString()
    }

    /** Whether a week has gone by since the last one. A last backup in the future (the clock was wrong) counts as due. */
    internal fun due(last: Long, now: Long): Boolean = now - last !in 0 until WEEK

    /**
     * The weekly backup: null when it is off, not due, nothing changed since the newest one, or it failed. When nothing changed the date of
     * the last one stays, so the next change is saved the next time. Reads and writes files, so not on the main thread.
     */
    @Synchronized
    fun weekly(ctx: Context, prefs: Prefs, now: Long = System.currentTimeMillis()): String? {
        if (!prefs.weeklyBackup || !prefs.setupDone || !due(prefs.backupAt.toLongOrNull() ?: 0L, now)) return null
        return runCatching { if (changed(ctx, prefs)) write(ctx, prefs, now) else null }.getOrNull()
    }

    /** The backup before an update: only when something changed since the newest one. False: it is needed and could not be saved. */
    @Synchronized
    fun beforeUpdate(ctx: Context, prefs: Prefs): Boolean = runCatching { if (changed(ctx, prefs)) write(ctx, prefs) }.isSuccess

    /** Android's own list of files. Without any permission for files Wildfire sees and deletes only what it wrote itself. */
    private class AndroidShelf(ctx: Context) : Shelf {
        private val files = ctx.contentResolver
        private val own = ctx.packageName
        private val place = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        override fun all(): List<Saved> {
            val list = mutableListOf<Saved>()
            files.query(
                place, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?", arrayOf("$FOLDER/", own), null,
            )?.use { c -> while (c.moveToNext()) list += Saved(c.getString(1) ?: continue, ContentUris.withAppendedId(place, c.getLong(0))) }
            return list
        }

        override fun write(name: String, bytes: ByteArray): Saved {
            // "pending" until all of it is there: half a file is never taken for a backup
            val uri = files.insert(place, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$FOLDER/")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }) ?: error("Android did not make the file")
            try {
                files.openOutputStream(uri)?.use { it.write(bytes) } ?: error("The file could not be written")
                check(files.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) > 0) { "The file could not be finished" }
            } catch (e: Exception) {
                runCatching { files.delete(uri, null, null) }
                throw e
            }
            return Saved(name, uri)
        }

        override fun read(it: Saved): String? = files.openInputStream(it.uri)?.use { s -> s.readBytes().toString(Charsets.UTF_8) }

        override fun delete(it: Saved) { files.delete(it.uri, null, null) }
    }

    /** Where the file picker opens, so the backups are the first thing shown. */
    fun folderUri(): Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$FOLDER")

    /** Whether [text] is a backup Wildfire wrote. */
    fun isOurs(text: String): Boolean = runCatching { JSONObject(text).optString("app") == "Wildfire" }.getOrDefault(false)

    /** Puts a backup back: the bookmarks are added to the ones here, the settings replace these. Returns how many bookmarks came. */
    fun restore(ctx: Context, prefs: Prefs, text: String): Int {
        val o = JSONObject(text)
        require(o.optString("app") == "Wildfire") { "This is not a Wildfire backup" }
        val settings = o.optJSONObject("settings")
        if (settings != null) {
            val e = ctx.getSharedPreferences("wildfire", Context.MODE_PRIVATE).edit()
            settings.keys().forEach { k ->
                if (k in skip) return@forEach
                val v = settings.getJSONObject(k)
                when {
                    v.has("b") -> e.putBoolean(k, v.getBoolean("b"))
                    v.has("i") -> e.putInt(k, v.getInt("i"))
                    v.has("s") -> e.putString(k, v.getString("s"))
                }
            }
            e.apply()
        }
        val have = prefs.bookmarks
        val marks = o.optJSONArray("bookmarks")
        val add = mutableListOf<Bookmark>()
        if (marks != null) for (i in 0 until marks.length()) {
            val b = marks.getJSONObject(i)
            val bm = Bookmark(b.optString("title"), b.optString("url"), b.optString("folder"))
            if (bm.url.isNotBlank() && have.none { it.url == bm.url && it.folder == bm.folder } && add.none { it.url == bm.url && it.folder == bm.folder }) add += bm
        }
        prefs.bookmarks = have + add
        val empty = o.optJSONArray("emptyFolders")
        if (empty != null) {
            val list = (0 until empty.length()).map { empty.getString(it) }
            prefs.emptyFolders = (prefs.emptyFolders.lines().filter { it.isNotBlank() } + list).distinct().joinToString("\n")
        }
        return add.size
    }
}
