package com.dre698.nadeko.player.lyrics

/** Writes lines back out as minimal TTML so word timing from non-TTML sources can be cached. */
object TtmlWriter {

    fun write(lines: List<LyricLine>): String {
        val sb = StringBuilder("""<tt xmlns="http://www.w3.org/ns/ttml"><body><div>""")
        for (l in lines) {
            if (l.text.isEmpty()) continue
            val end = if (l.end > 0) l.end else l.time + 4000L
            sb.append("<p begin=\"").append(time(l.time)).append("\" end=\"").append(time(end)).append("\">")
            val words = l.words
            if (words.isNullOrEmpty()) {
                sb.append(esc(l.text))
            } else {
                var prevTo = 0
                for ((i, w) in words.withIndex()) {
                    if (i > 0 && w.from > prevTo) sb.append(' ')
                    sb.append("<span begin=\"").append(time(w.start)).append("\" end=\"").append(time(w.end)).append("\">")
                        .append(esc(l.text.substring(w.from.coerceAtMost(l.text.length), w.to.coerceAtMost(l.text.length))))
                        .append("</span>")
                    prevTo = w.to
                }
            }
            sb.append("</p>")
        }
        return sb.append("</div></body></tt>").toString()
    }

    private fun time(ms: Long) = "%d.%03ds".format(java.util.Locale.ROOT, ms / 1000, ms % 1000)

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
