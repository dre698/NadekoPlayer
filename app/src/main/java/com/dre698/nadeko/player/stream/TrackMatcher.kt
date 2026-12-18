package com.dre698.nadeko.player.stream

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * Decides which rows of an addon's search are the song that is playing. Catalogues hold several
 * recordings under one title (live cuts, remixes, a 189 s edit next to a 163 s original), so a row has to
 * agree on the title, share an artist, carry the same kind of version and run the same length.
 */
object TrackMatcher {
    /** Versions of a song that are different recordings; a row must carry exactly the tags the song does. */
    private val VARIANTS = listOf(
        "live", "remix", "instrumental", "acoustic", "karaoke", "cover", "sped up", "slowed", "reverb",
        "nightcore", "8d", "demo", "acapella", "a cappella",
    ).map { it to Regex("\\b" + Regex.escape(it) + "\\b") }

    private val BRACKETS = Regex("""[(\[][^)\]]*[)\]]""")
    private val SUFFIX = Regex(
        """\s[-–—]\s.*(remaster|version|mix|edit|mono|stereo|deluxe|bonus|single|radio|explicit|clean).*$""",
        RegexOption.IGNORE_CASE,
    )
    private val MARKS = Regex("\\p{M}+")
    private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
    private val ARTIST_SPLIT = Regex("""\s*(,|&|;|/|\bfeat\.?\b|\bft\.?\b|\bx\b|\band\b)\s*""", RegexOption.IGNORE_CASE)

    /** Rows that are plausibly [title] by [artists], best first. Empty when none agrees. */
    fun rank(rows: List<AddonTrack>, title: String, artists: List<String>, durationSec: Int?): List<AddonTrack> {
        val wantTitle = base(title)
        if (wantTitle.isEmpty()) return emptyList()
        val wantArtists = artists.map(::base).filter { it.isNotEmpty() }
        val wantVariants = variants(title)
        return rows.mapNotNull { row ->
            if (row.isAtmos) return@mapNotNull null
            val rowTitle = base(row.title)
            if (rowTitle.isEmpty()) return@mapNotNull null
            val exact = rowTitle == wantTitle
            val close = !exact &&
                (rowTitle.contains(wantTitle) || wantTitle.contains(rowTitle)) &&
                minOf(rowTitle.length, wantTitle.length) * 100 / maxOf(rowTitle.length, wantTitle.length) >= 75
            if (!exact && !close) return@mapNotNull null
            if (variants(row.title) != wantVariants) return@mapNotNull null
            if (!artistMatches(wantArtists, row.artist)) return@mapNotNull null
            var score = if (exact) 20 else 10
            if (base(row.artist) == wantArtists.firstOrNull()) score += 5
            val rowDuration = row.durationSec
            if (durationSec != null && rowDuration != null) {
                val diff = abs(durationSec - rowDuration)
                if (diff > 5) return@mapNotNull null
                score -= diff
            } else {
                // Nothing to check the length against, so a row that can be checked is preferred.
                score -= 3
            }
            score += if (row.isHiRes) 4 else if (row.looksLossless) 3 else 0
            row to score
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun artistMatches(wanted: List<String>, rowArtist: String): Boolean {
        val full = base(rowArtist)
        if (full.isEmpty() || wanted.isEmpty()) return false
        val parts = rowArtist.split(ARTIST_SPLIT).map(::base).filter { it.isNotEmpty() }
        return wanted.any { w ->
            parts.contains(w) || (w.length >= 3 && full.contains(w)) || (full.length >= 3 && w.contains(full))
        }
    }

    private fun variants(title: String): Set<String> {
        val text = fold(title)
        return VARIANTS.filter { (_, re) -> re.containsMatchIn(text) }.mapTo(HashSet()) { it.first }
    }

    private fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFKD).replace(MARKS, "").lowercase(Locale.ROOT)

    /** Lowercase letters and digits only, without accents, bracketed asides or a "- 2011 Remaster" tail. */
    private fun base(s: String): String =
        fold(s.replace(BRACKETS, " ").replace(SUFFIX, "")).replace("&", " and ").replace(NOT_WORD, " ").trim()
}
