package com.dre698.nadeko.player.lyrics

import org.json.JSONTokener

/**
 * Reads the `lyricsfile` YAML that LRCLIB serves next to its LRC text: lines with a start and end and,
 * for word-synced tracks, the start of every word (the last word ends with its line). Only the shape LRCLIB
 * writes is understood; anything else gives null so the caller falls back to the plain LRC.
 */
internal object LyricsFileParser {
    private val ENTRY = Regex("^( *)(- )?([A-Za-z_]+):(?: (.*))?$")

    fun parse(yaml: String?): List<LyricLine>? {
        if (yaml.isNullOrBlank()) return null
        return try {
            read(yaml)
        } catch (e: Exception) {
            null
        }
    }

    private class Reader {
        val lines = ArrayList<LyricLine>()
        var builder = LineBuilder()
        var lineText: String? = null
        var lineStart = -1L
        var lineEnd = -1L
        var wordText: String? = null
        var wordStart = -1L
        var wordEnd = -1L

        fun finishWord() {
            val text = wordText
            if (text != null && wordStart >= 0) builder.add(text, wordStart, wordEnd)
            wordText = null
            wordStart = -1L
            wordEnd = -1L
        }

        fun finishLine() {
            if (wordEnd < 0) wordEnd = lineEnd // only the last word of the line has no next word to end at
            finishWord()
            val text = lineText?.trim()
            if (text != null && lineStart >= 0) {
                val withWords = if (builder.hasWords()) builder.build(lineStart) else null
                val line = if (withWords != null && withWords.text == text) withWords else LyricLine(lineStart, text)
                lines += line.copy(lineEnd = lineEnd)
            }
            builder = LineBuilder()
            lineText = null
            lineStart = -1L
            lineEnd = -1L
        }
    }

    private fun read(yaml: String): List<LyricLine>? {
        val r = Reader()
        var inLines = false
        var inWord = false
        var lineIndent = -1
        for (row in yaml.replace("\r\n", "\n").split('\n')) {
            if (row.isBlank()) continue
            val m = ENTRY.matchEntire(row)
            if (!inLines) {
                inLines = m != null && m.groupValues[1].isEmpty() && m.groupValues[2].isEmpty() && m.groupValues[3] == "lines"
                continue
            }
            if (m != null && m.groupValues[1].isEmpty() && m.groupValues[2].isEmpty()) break // next top-level key
            if (m == null) return null
            val indent = m.groupValues[1].length
            val item = m.groupValues[2].isNotEmpty()
            val key = m.groupValues[3]
            val value = m.groups[4]?.value
            if (item) {
                if (key != "text") return null
                if (lineIndent < 0 || indent <= lineIndent) {
                    r.finishLine()
                    lineIndent = indent
                    r.lineText = scalar(value)
                    inWord = false
                } else {
                    r.finishWord()
                    r.wordText = scalar(value)
                    inWord = true
                }
            } else if (key == "start_ms") {
                val ms = value?.trim()?.toLong() ?: return null
                if (inWord) r.wordStart = ms else r.lineStart = ms
            } else if (key == "end_ms") {
                val ms = value?.trim()?.toLong() ?: return null
                if (inWord) r.wordEnd = ms else r.lineEnd = ms
            }
        }
        r.finishLine()
        return r.lines.ifEmpty { null }
    }

    /** Plain, 'single' and "double" quoted scalars; block scalars are not used for these fields. */
    private fun scalar(raw: String?): String {
        if (raw == null) return ""
        val v = raw.trim()
        if (v.startsWith("|") || v.startsWith(">")) throw IllegalArgumentException("block scalar")
        if (v.length >= 2 && v.startsWith("'") && v.endsWith("'")) return v.substring(1, v.length - 1).replace("''", "'")
        if (v.length >= 2 && v.startsWith("\"") && v.endsWith("\"")) return JSONTokener(v).nextValue().toString()
        return v
    }
}
