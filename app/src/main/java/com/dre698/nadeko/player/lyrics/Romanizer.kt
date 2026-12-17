package com.dre698.nadeko.player.lyrics

import android.icu.text.Transliterator

/**
 * Romanization in two tiers. Offline, through the platform ICU transliterator: kana-only Japanese,
 * Hangul, Cyrillic, Greek, Thai, Devanagari and Chinese (pinyin). Lines of a Japanese song that
 * contain kanji cannot be done offline (ICU would read them as Chinese), so they are returned by
 * [onlineCandidates] for the online step in [LyricsRepository.romanizeOnline]. Readings supplied
 * by the lyrics source are never replaced.
 */
object Romanizer {
    private val ascii: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
    }
    private val withTones: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Any-Latin") }.getOrNull()
    }

    fun apply(lines: List<LyricLine>): List<LyricLine> {
        val japaneseSong = isJapanese(lines)
        return lines.map { raw ->
            val line = repair(raw, japaneseSong)
            if (line.text.isBlank() || !line.romanization.isNullOrBlank()) {
                line
            } else {
                romanize(line.text, japaneseSong)?.let { line.copy(romanization = it, romanizationGenerated = true) } ?: line
            }
        }
    }

    private val trailingAdLib = Regex("""^(.*?)\s*\(([^()]*)\)\s*$""")

    private fun isLatin(text: String): Boolean = scan(text).let { !it.kana && !it.han && !it.hangul }

    /**
     * A source's reading of a line with an ad-lib is sometimes only half converted, like
     * "shitta kanjou wa (shit た 感情 は)". The part before the parentheses is kept; the ad-lib is read again
     * (reusing the main reading when it just repeats the line), or dropped when it cannot be read offline.
     * A reading that is unusable as a whole is cleared so it gets generated like any missing one.
     */
    private fun repair(line: LyricLine, japaneseSong: Boolean): LyricLine {
        val roman = line.romanization
        if (roman.isNullOrBlank() || line.romanizationGenerated || isLatin(roman)) return line
        val m = trailingAdLib.find(roman)
        val main = m?.groupValues?.get(1)?.trim().orEmpty()
        if (m == null || main.isEmpty() || !isLatin(main)) return line.copy(romanization = null)
        val adLib = line.background?.text?.trim('(', ')', ' ').orEmpty()
        val reading = when {
            adLib.isEmpty() -> null
            adLib.filter { it.isLetterOrDigit() } == line.text.filter { it.isLetterOrDigit() } -> main
            else -> romanize(adLib, japaneseSong)
        }?.replaceFirstChar { it.lowercase() }
        return line.copy(romanization = if (reading == null) main else "$main ($reading)")
    }

    fun isJapanese(lines: List<LyricLine>): Boolean = lines.any { scan(it.text).kana }

    /** Indexes of lines in a Japanese song whose reading should come from the online service. */
    fun onlineCandidates(lines: List<LyricLine>): List<Int> {
        if (!isJapanese(lines)) return emptyList()
        return lines.indices.filter { i ->
            val l = lines[i]
            if (l.text.isBlank()) return@filter false
            val s = scan(l.text)
            (s.kana || s.han) && !s.hangul && (l.romanization.isNullOrBlank() || l.romanizationGenerated)
        }
    }

    fun capitalize(s: String): String = s.replaceFirstChar { it.uppercase() }

    private class Scripts(var kana: Boolean = false, var han: Boolean = false, var hangul: Boolean = false, var other: Boolean = false)

    private fun scan(text: String): Scripts {
        val r = Scripts()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            when (Character.UnicodeScript.of(cp)) {
                Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA -> r.kana = true
                Character.UnicodeScript.HAN -> r.han = true
                Character.UnicodeScript.HANGUL -> r.hangul = true
                Character.UnicodeScript.CYRILLIC,
                Character.UnicodeScript.GREEK,
                Character.UnicodeScript.DEVANAGARI,
                Character.UnicodeScript.GURMUKHI,
                Character.UnicodeScript.THAI -> r.other = true
                else -> {}
            }
            i += Character.charCount(cp)
        }
        return r
    }

    private fun romanize(text: String, japaneseSong: Boolean): String? {
        val s = scan(text)
        val transliterator = when {
            s.kana && s.han -> return null
            s.han && !s.kana && !s.hangul && !s.other -> if (japaneseSong) return null else withTones
            s.kana || s.hangul || s.other -> ascii
            else -> return null
        } ?: return null
        val out = synchronized(this) { runCatching { transliterator.transliterate(text) }.getOrNull() }
            ?.replace(Regex("\\s+"), " ")?.trim()
        if (out.isNullOrEmpty() || out.equals(text, ignoreCase = true)) return null
        return capitalize(out)
    }
}
