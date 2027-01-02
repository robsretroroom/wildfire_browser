package app.hearth.wildfire

import android.net.Uri
import android.text.Html

/** Puts [b] into a folder: the folders, a new one, or none. */
fun moveBookmark(a: MainActivity, b: Bookmark) {
    val folders = a.prefs.folders
    val options = listOf("No folder") + folders + "New folder…"
    val current = if (b.folder.isEmpty()) 0 else folders.indexOf(b.folder) + 1
    a.dialog = Dlg.Pick("Move ${b.title}", options, current, glass = false) { i ->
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

fun renameFolder(a: MainActivity, old: String) {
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
