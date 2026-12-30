package app.hearth.wildfire

private val linkLine = Regex("""\s*([A-Z][A-Za-z ]*: )?<?https?://\S+""")
private val copyrightLine = Regex("""\bCopyright (\([cC]\)|\[)""")

/** A title is centred in the licence files with a deep indent. */
private fun isTitle(line: String) = line.length - line.trimStart().length >= 18

/** A line that is only drawn, with dashes or equals signs. */
internal fun isRule(line: String) = line.trim().let { t -> t.length >= 5 && t.all { it == '-' || it == '=' } }

private val capitals = Regex("""[A-Z][A-Z &]{4,28}""")

/** Lines that stay on their own, whatever is above or below them. */
private fun standsAlone(line: String) = line.isBlank() || isTitle(line) || linkLine.matches(line) || copyrightLine.containsMatchIn(line)

/**
 * Splits a licence or notices file into paragraphs and joins the fixed lines of each one, so the text fills any width.
 * Titles, list entries, links and copyright lines keep their line breaks. Only line breaks and the spaces around them change, never a word.
 */
internal fun licenceParagraphs(text: String): List<String> = text.trimEnd().split("\n\n").map { block ->
    val lines = block.split("\n")
    buildString {
        lines.forEachIndexed { i, line ->
            if (i == 0) append(line.trimEnd())
            // a heading in capitals right above its text
            else if (i == 1 && capitals.matches(lines[0].trimEnd())) append('\n').append(line.trim())
            else if (standsAlone(line) || standsAlone(lines[i - 1]) || line.trimStart().startsWith("- ")) append('\n').append(line.trimEnd())
            else append(' ').append(line.trim())
        }
    }
}
