package com.dre698.nadeko.player.lyrics

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.StringReader

/** Parses Apple-Music-style TTML with per-word `<span begin end>` timing. */
object TtmlParser {

    fun parse(xml: String?, provider: String): Lyrics? {
        if (xml.isNullOrBlank()) return null
        return try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(StringReader(xml))
            val lines = ArrayList<LyricLine>()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "p") {
                    readParagraph(parser)?.let { lines += it }
                }
                event = parser.next()
            }
            if (lines.isEmpty()) null else Lyrics.fromTimed(lines, provider)
        } catch (e: Exception) {
            null
        }
    }

    private fun isSkippedRole(role: String?) = role == "x-bg" || role == "x-translation" || role == "x-roman"

    private fun nextEvent(p: XmlPullParser): Int {
        val e = p.next()
        if (e == XmlPullParser.END_DOCUMENT) throw XmlPullParserException("unexpected end of ttml")
        return e
    }

    private fun skipElement(p: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (nextEvent(p)) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
            }
        }
    }

    private fun readElementText(p: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (nextEvent(p)) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT -> sb.append(p.text)
            }
        }
        return sb.toString()
    }

    private fun readParagraph(p: XmlPullParser): LyricLine? {
        if (isSkippedRole(p.getAttributeValue(null, "role"))) {
            skipElement(p)
            return null
        }
        val paragraphBegin = p.getAttributeValue(null, "begin")
        val builder = LineBuilder()
        var depth = 1
        while (depth > 0) {
            when (nextEvent(p)) {
                XmlPullParser.START_TAG -> {
                    val span = p.name == "span"
                    if (span && isSkippedRole(p.getAttributeValue(null, "role"))) {
                        skipElement(p)
                        continue
                    }
                    val begin = if (span) p.getAttributeValue(null, "begin") else null
                    val end = if (span) p.getAttributeValue(null, "end") else null
                    if (begin != null && end != null) {
                        builder.add(readElementText(p), parseTime(begin), parseTime(end))
                    } else {
                        depth++
                    }
                }
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT -> {
                    val t = p.text
                    if (t.isBlank()) {
                        if (t.isNotEmpty()) builder.space()
                    } else {
                        builder.appendText(t)
                    }
                }
            }
        }
        val time = if (paragraphBegin != null) parseTime(paragraphBegin) else builder.firstStart()
        if (time < 0) return null
        val line = builder.build(time)
        return if (line.text.isEmpty()) null else line
    }

    /** Supports clock-time (`1:02.5`, `00:01:02.500`) and offset-time (`12.5s`, `1500ms`, `2m`). */
    private fun parseTime(value: String): Long {
        val t = value.trim()
        if (t.contains(':')) {
            var seconds = 0.0
            for (part in t.split(':')) seconds = seconds * 60 + part.toDouble()
            return Math.round(seconds * 1000)
        }
        if (t.endsWith("ms")) return Math.round(t.dropLast(2).toDouble())
        var multiplier = 1000.0
        var body = t
        when {
            t.endsWith("h") -> { multiplier = 3_600_000.0; body = t.dropLast(1) }
            t.endsWith("m") -> { multiplier = 60_000.0; body = t.dropLast(1) }
            t.endsWith("s") -> body = t.dropLast(1)
        }
        return Math.round(body.toDouble() * multiplier)
    }
}
