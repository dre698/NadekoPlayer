package com.dre698.nadeko.player.lyrics

/** Parses LRC and enhanced LRC (`<mm:ss.xx>` per-word tags). Falls back to plain text. */
object LrcParser {
    private val TIME = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TIME = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
    private val OFFSET = Regex("""^\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val META = Regex("""^\[[a-zA-Z#]+:.*]$""")

    fun parse(text: String?, provider: String): Lyrics? {
        if (text.isNullOrBlank()) return null
        val rows = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var offset = 0L
        val timed = ArrayList<LyricLine>()
        for (row in rows) {
            val line = row.trim()
            OFFSET.find(line)?.let {
                offset = it.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val times = ArrayList<Long>()
            var pos = 0
            while (true) {
                val m = TIME.matchAt(line, pos) ?: break
                times += toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                pos = m.range.last + 1
            }
            if (times.isEmpty()) continue
            val rest = line.substring(pos)
            for (t in times) {
                timed += timedLine(maxOf(0L, t - offset), rest, offset, withWords = times.size == 1)
            }
        }
        if (timed.isNotEmpty()) return Lyrics.fromTimed(pairTranslations(timed), provider)
        val plain = rows.map { it.trim() }.filterNot { META.matches(it) }.joinToString("\n")
        return Lyrics.plain(plain, provider)
    }

    /** A second non-blank line sharing the first line's timestamp is its translation. */
    private fun pairTranslations(lines: List<LyricLine>): List<LyricLine> {
        val sorted = lines.sortedBy { it.time }
        val out = ArrayList<LyricLine>(sorted.size)
        var i = 0
        while (i < sorted.size) {
            val cur = sorted[i]
            val next = sorted.getOrNull(i + 1)
            if (next != null && next.time == cur.time && next.words == null &&
                cur.translation == null && cur.text.isNotEmpty() && next.text.isNotEmpty()
            ) {
                out += cur.copy(translation = next.text)
                i += 2
            } else {
                out += cur
                i++
            }
        }
        return out
    }

    private fun timedLine(time: Long, rest: String, offset: Long, withWords: Boolean): LyricLine {
        if (!withWords) return LyricLine(time, WORD_TIME.replace(rest, "").trim())
        val builder = LineBuilder()
        var cursor = 0
        var pending = -1L
        var tagged = false
        for (m in WORD_TIME.findAll(rest)) {
            tagged = true
            val tag = maxOf(0L, toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3]) - offset)
            addSegment(builder, rest.substring(cursor, m.range.first), pending, tag)
            pending = tag
            cursor = m.range.last + 1
        }
        if (!tagged) return LyricLine(time, rest.trim())
        addSegment(builder, rest.substring(cursor), pending, -1L)
        return builder.build(time)
    }

    private fun addSegment(b: LineBuilder, segment: String, start: Long, end: Long) {
        when {
            segment.isBlank() -> if (segment.isNotEmpty()) b.space()
            start < 0 -> b.appendText(segment)
            else -> b.add(segment, start, end)
        }
    }

    private fun toMillis(min: String, sec: String, frac: String): Long {
        var ms = min.toLong() * 60_000L + sec.toLong() * 1000L
        if (frac.isNotEmpty()) {
            val f = frac.toLong()
            ms += when (frac.length) {
                1 -> f * 100L
                2 -> f * 10L
                else -> f
            }
        }
        return ms
    }
}
