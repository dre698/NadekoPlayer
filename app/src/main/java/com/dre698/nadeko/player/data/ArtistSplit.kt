package com.dre698.nadeko.player.data

/**
 * Splits a multi-artist tag. Character delimiters match anywhere ("A;B"), word delimiters need
 * whitespace around them ("A feat. B"), both case-insensitive.
 */
object ArtistSplit {

    val DEFAULT_DELIMITERS = listOf(";")
    val DEFAULT_WORDS = listOf("featuring", "feat.", "feat", "ft.", "ft", "vs.", "vs", "versus", "with", "prod.", "prod")

    private val TITLE_FEATURE = Regex(
        """[(\[]\s*(?:featuring|feat\.|feat|ft\.|ft|with|prod\.|prod)\s+(.+?)\s*[)\]]""",
        RegexOption.IGNORE_CASE,
    )

    fun split(raw: String, delimiters: List<String>, words: List<String>): List<String> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        val parts = ArrayList<String>()
        for (d in words.sortedByDescending { it.length }.filter { it.isNotBlank() }) {
            val e = Regex.escape(d.trim())
            parts += if (d.trim().length == 1) """\s+$e\s+""" else """\s+$e\s+|\s+$e$|^$e\s+"""
        }
        for (d in delimiters.sortedByDescending { it.length }.filter { it.isNotEmpty() }) {
            parts += Regex.escape(d)
        }
        if (parts.isEmpty()) return listOf(text)
        val regex = Regex(parts.joinToString("|"), RegexOption.IGNORE_CASE)
        return text.split(regex).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
    }

    fun fromTitle(title: String, delimiters: List<String>, words: List<String>): List<String> =
        TITLE_FEATURE.findAll(title).flatMap { split(it.groupValues[1], delimiters, words) }.toList()

    fun collect(
        rawArtist: String,
        title: String,
        delimiters: List<String>,
        words: List<String>,
        extractFromTitle: Boolean,
    ): List<String> {
        val out = ArrayList(split(rawArtist, delimiters, words))
        if (extractFromTitle) {
            for (a in fromTitle(title, delimiters, words)) {
                if (out.none { it.equals(a, ignoreCase = true) }) out += a
            }
        }
        return out.ifEmpty { listOf(rawArtist) }
    }
}
