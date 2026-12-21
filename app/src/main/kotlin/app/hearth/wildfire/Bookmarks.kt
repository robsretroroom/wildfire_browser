package app.hearth.wildfire

import android.net.Uri
import android.text.Html
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp

/** One entry of the bookmarks list: a folder, or a bookmark. */
private sealed class Entry {
    class Folder(val name: String, val count: Int) : Entry()
    class Mark(val b: Bookmark, val index: Int) : Entry()
}

/**
 * Bookmarks (Y): folders first, then the bookmarks outside any folder. A opens, holding A (or a long touch) moves a bookmark
 * to a folder, X removes. Inside a folder, the first row leads back.
 */
@Composable
fun BookmarksDialog(a: MainActivity) {
    @Suppress("UNUSED_VARIABLE") val version = a.settingsVersion
    val folder = a.bookmarkFolder
    val all = a.prefs.bookmarks
    val entries: List<Entry> = if (folder == null) {
        a.prefs.folders.map { f -> Entry.Folder(f, all.count { it.folder == f }) } +
            all.mapIndexedNotNull { i, b -> if (b.folder.isEmpty()) Entry.Mark(b, i) else null }
    } else all.mapIndexedNotNull { i, b -> if (b.folder == folder) Entry.Mark(b, i) else null }
    val first = remember(folder) { FocusRequester() }
    LaunchedEffect(folder) { first.tryFocus() }
    DialogBox(a, maxWidth = 560.dp) {
        Column {
            DTitle(folder ?: "Bookmarks")
            Row(Modifier.fillMaxWidth().edgeAir(horizontal = true).horizontalScroll(rememberScrollState()).edgeAirInside(horizontal = true).padding(top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (folder != null) {
                    HButton({ a.bookmarkFolder = null }, label = "All bookmarks", icon = Icons.back)
                    HButton({ renameFolder(a, folder) }, label = "Rename")
                    HButton({
                        a.dialog = Dlg.Confirm("Remove the folder $folder?", "Its bookmarks stay, outside any folder.", "Remove", danger = true, onNo = { a.dialog = Dlg.Bookmarks }) {
                            a.removeFolder(folder); a.dialog = Dlg.Bookmarks
                        }
                    }, label = "Remove folder")
                } else {
                    HButton({ newFolder(a, null) }, label = "New folder", icon = Icons.plus)
                    HButton({ a.importBookmarks() }, label = "Import")
                    HButton({ a.exportBookmarks() }, label = "Export", enabled = all.isNotEmpty())
                }
            }
            if (entries.isEmpty()) SubLabel(
                if (folder != null) "Nothing in this folder yet. Hold A on a bookmark, or touch and hold it, to move it here."
                else "No bookmarks yet. Save a page in the quick menu: Save to bookmarks.",
                size = 15,
            )
            LazyColumn(Modifier.heightIn(max = 380.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                itemsIndexed(entries) { i, e ->
                    val fr = if (i == 0) first else null
                    when (e) {
                        is Entry.Folder -> SettingRow(e.name, if (e.count == 1) "1 bookmark" else "${e.count} bookmarks", chevron = true, focusRequester = fr, onFocus = { MainActivity.removeFocused = null }) {
                            a.bookmarkFolder = e.name
                        }
                        is Entry.Mark -> MarkRow(a, e.b, e.index, fr)
                    }
                }
            }
            if (a.controller) SubLabel("Hold A on a bookmark to move it to a folder", Modifier.padding(top = 8.dp), 13)
        }
    }
}

@Composable
private fun MarkRow(a: MainActivity, b: Bookmark, index: Int, fr: FocusRequester?) {
    Box {
        RemovableRow(b.title, host(b.url), { a.openUrl(b.url) }, { a.removeBookmark(b) }, fr, onHold = { moveBookmark(a, b) }) {
            SiteIcon(host(b.url), b.title, 28.dp, tileColor(index))
        }
    }
}

/** Puts [b] into a folder: the folders, a new one, or none. */
fun moveBookmark(a: MainActivity, b: Bookmark) {
    val folders = a.prefs.folders
    val options = listOf("No folder") + folders + "New folder…"
    val current = if (b.folder.isEmpty()) 0 else folders.indexOf(b.folder) + 1
    a.dialog = Dlg.Pick("Move ${b.title}", options, current) { i ->
        when (i) {
            0 -> a.setFolder(b, "")
            options.lastIndex -> newFolder(a, b)
            else -> a.setFolder(b, folders[i - 1])
        }
        if (i != options.lastIndex) a.dialog = Dlg.Bookmarks
    }
}

/** Asks for a name, makes the folder and, with [move], puts that bookmark into it. */
fun newFolder(a: MainActivity, move: Bookmark?) {
    a.dialog = Dlg.TextEntry("New folder", "", "Create") { name ->
        val n = name.replace('\t', ' ').replace('\n', ' ').trim()
        if (move != null) a.setFolder(move, n) else a.prefs.emptyFolders = (a.prefs.emptyFolders.lines().filter { it.isNotBlank() } + n).distinct().joinToString("\n")
        a.settingsVersion++
        a.dialog = Dlg.Bookmarks
    }
}

private fun renameFolder(a: MainActivity, old: String) {
    a.dialog = Dlg.TextEntry("Rename $old", old, "Rename") { name ->
        val n = name.replace('\t', ' ').replace('\n', ' ').trim()
        a.prefs.bookmarks = a.prefs.bookmarks.map { if (it.folder == old) it.copy(folder = n) else it }
        a.prefs.emptyFolders = a.prefs.emptyFolders.lines().map { if (it == old) n else it }.joinToString("\n")
        a.bookmarkFolder = n
        a.settingsVersion++
        a.dialog = Dlg.Bookmarks
    }
}

// ---- the HTML format every browser imports and exports ----

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** Bookmarks in the "Netscape" HTML format, which Firefox, Chrome and the others read. Folders become folders. */
fun bookmarksHtml(list: List<Bookmark>): String {
    val sb = StringBuilder()
    sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
    sb.append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
    list.filter { it.folder.isEmpty() }.forEach { sb.append("    <DT><A HREF=\"${esc(it.url)}\">${esc(it.title)}</A>\n") }
    list.map { it.folder }.filter { it.isNotEmpty() }.distinct().forEach { f ->
        sb.append("    <DT><H3>${esc(f)}</H3>\n    <DL><p>\n")
        list.filter { it.folder == f }.forEach { sb.append("        <DT><A HREF=\"${esc(it.url)}\">${esc(it.title)}</A>\n") }
        sb.append("    </DL><p>\n")
    }
    sb.append("</DL><p>\n")
    return sb.toString()
}

/** Reads that format. Nested folders become one folder named "Outer / Inner"; only http and https links are kept. */
fun parseBookmarksHtml(html: String): List<Bookmark> {
    val out = mutableListOf<Bookmark>()
    // one entry per open list: the folder it belongs to, or null for the outer list
    val stack = ArrayDeque<String?>()
    var pendingFolder: String? = null
    val token = Regex("""<H3[^>]*>(.*?)</H3>|<DL[^>]*>|</DL>|<A\s[^>]*HREF="([^"]*)"[^>]*>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    fun text(s: String) = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().trim()
    for (m in token.findAll(html)) {
        val t = m.value
        when {
            t.startsWith("<H3", true) -> pendingFolder = text(m.groupValues[1])
            t.startsWith("</DL", true) -> if (stack.isNotEmpty()) stack.removeLast()
            t.startsWith("<DL", true) -> { stack.addLast(pendingFolder); pendingFolder = null }
            else -> {
                val url = text(m.groupValues[2])
                val scheme = Uri.parse(url).scheme?.lowercase()
                if (scheme == "http" || scheme == "https") out += Bookmark(text(m.groupValues[3]).ifEmpty { host(url) }, url, stack.filterNotNull().joinToString(" / "))
            }
        }
    }
    return out
}
