package app.hearth.wildfire

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
    private val skip = setOf(
        "openTabs", "currentTab", "downloads", "hearthLook", "hearthConfirm", "addonChecked", "setupStep", "bookmarks", "emptyFolders",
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

    /** Writes a new backup and returns its file name. On Android 8 and 9 the storage permission must be granted first. */
    fun write(ctx: Context, prefs: Prefs): String {
        val name = "wildfire-backup-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.ROOT).format(Date()) + ".json"
        val bytes = json(ctx, prefs).toByteArray()
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$FOLDER/")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: error("Android did not make the file")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("The file could not be written")
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStorageDirectory(), FOLDER).apply { mkdirs() }
            File(dir, name).writeBytes(bytes)
        }
        return name
    }

    /** Where the file picker opens, so the backups are the first thing shown. */
    fun folderUri(): Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$FOLDER")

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
