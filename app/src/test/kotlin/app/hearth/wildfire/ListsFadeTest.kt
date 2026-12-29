package app.hearth.wildfire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every list that scrolls has the soft fade: looked up in the source, so a new one can't be forgotten. */
class ListsFadeTest {
    /** Lists without a fade, each with its reason: the file, a part of its line, and why. */
    private val exceptions = emptyList<Triple<String, String, String>>()

    @Test fun everyListFades() {
        val scrolls = Regex("\\b(verticalScroll|horizontalScroll|LazyColumn|LazyRow|LazyVerticalGrid|LazyHorizontalGrid)\\(")
        val fades = Regex("\\b(fireListFade|fireEdgeFade|fireSideFade)\\(")
        val without = ArrayList<String>()
        var found = 0
        val files = File("src/main/kotlin").walk().filter { it.extension == "kt" }.toList()
        assertTrue("the source is not here", files.size > 10)
        for (f in files) {
            // without comments, line by line
            val lines = f.readLines().map { it.substringBefore("//").let { l -> if (l.trimStart().startsWith("*") || l.trimStart().startsWith("/*")) "" else l } }
            lines.forEachIndexed { i, line ->
                if (!scrolls.containsMatchIn(line)) return@forEachIndexed
                found++
                // the modifiers of a list stand within a few lines
                val near = lines.subList((i - 3).coerceAtLeast(0), (i + 4).coerceAtMost(lines.size)).joinToString("\n")
                if (!fades.containsMatchIn(near) && exceptions.none { it.first == f.name && it.second in line }) without += "${f.name}:${i + 1}: ${line.trim()}"
            }
        }
        assertTrue("only $found lists found", found >= 9)
        assertEquals("without a fade", emptyList<String>(), without)
    }
}
