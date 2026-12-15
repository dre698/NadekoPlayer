package com.dre698.nadeko.player.lyrics

import android.icu.text.Transliterator

/**
 * Best-effort romanization through the platform ICU transliterator. Lines that already carry a
 * romanization (from the lyrics file) are left alone. Japanese lines containing kanji are skipped:
 * their readings need a dictionary, and ICU would produce Chinese pinyin instead.
 */
object Romanizer {
    private val ascii: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
    }
    private val withTones: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Any-Latin") }.getOrNull()
    }

    fun apply(lines: List<LyricLine>): List<LyricLine> {
        val japaneseSong = lines.any { scan(it.text).kana }
        return lines.map { line ->
            if (line.text.isBlank() || !line.romanization.isNullOrBlank()) {
                line
            } else {
                romanize(line.text, japaneseSong)?.let { line.copy(romanization = it) } ?: line
            }
        }
    }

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
        return out.replaceFirstChar { it.uppercase() }
    }
}
