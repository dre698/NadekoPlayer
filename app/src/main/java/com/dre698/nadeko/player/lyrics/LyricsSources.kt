package com.dre698.nadeko.player.lyrics

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

internal data class Query(val artist: String, val title: String, val album: String, val durationSec: Int)

/** A lyric hit. [raw]/[ext] are what gets cached on disk (null for results that are not cached). */
internal class Found(val lyrics: Lyrics, val ext: String?, val raw: String?)

internal class Source(val name: String, val core: Boolean, val run: (Query) -> Found?)

internal object Http {
    const val USER_AGENT = "NadekoPlayer/1.0 (personal use)"
    const val BROWSER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

    class Status(val code: Int, url: String) : IOException("http $code $url")

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    /** Returns the body, or null on 404. Throws on any other failure. */
    fun get(
        url: String,
        accept: String = "application/json",
        agent: String = USER_AGENT,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = 2 * 1024 * 1024,
    ): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 12000
            c.setRequestProperty("User-Agent", agent)
            c.setRequestProperty("Accept", accept)
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            if (code == 404) return null
            if (code !in 200..299) throw Status(code, url)
            c.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) throw IOException("response too large: $url")
                }
                return out.toString("UTF-8")
            }
        } finally {
            c.disconnect()
        }
    }
}

/**
 * Online lyric sources, modelled on exteraless: Better Lyrics, Apple Music (through Paxsenix),
 * Binimum and LyricsPlus give word-level timing; LRCLIB is mostly line-level, with word timing on the
 * tracks that carry a `lyricsfile`. They run in
 * parallel; which result is kept is decided by the user's lyrics-source priority order in
 * Settings (see [LyricsSourceCatalog] and [LyricsRepository]), not by picking the best one.
 */
internal class LyricsSources(context: Context) {

    private val tokenFile = File(context.cacheDir, "lyrics_apple_token")
    @Volatile private var appleToken: String? = null

    /** Set from the "Avoid censored lyrics" setting before each lookup. */
    @Volatile var avoidCensored: Boolean = false
    private val tokenLock = Any()

    /** All online sources, keyed by their [LyricsSourceCatalog] id so [LyricsRepository] can order them. */
    fun byId(): Map<String, Source> = mapOf(
        LyricsSourceCatalog.APPLE to Source("Apple Music", false, this@LyricsSources::paxsenix),
        LyricsSourceCatalog.BETTER_LYRICS to Source("Better Lyrics", false, this@LyricsSources::betterLyrics),
        LyricsSourceCatalog.BINIMUM to Source("Binimum", false, this@LyricsSources::binimum),
        LyricsSourceCatalog.LYRICS_PLUS to Source("LyricsPlus", false, this@LyricsSources::lyricsPlus),
        LyricsSourceCatalog.LRCMUX to Source("LRCMUX", true, this@LyricsSources::lrcmux),
        LyricsSourceCatalog.LRCLIB to Source("LRCLIB", true, this@LyricsSources::lrclib),
    )

    // ---- Better Lyrics ----------------------------------------------------------------

    private fun betterLyrics(q: Query): Found? {
        if (q.artist.isEmpty()) return null
        val url = StringBuilder("https://lyrics-api.boidu.dev/getLyrics?s=${Http.enc(q.title)}&a=${Http.enc(q.artist)}")
        if (q.durationSec > 0) url.append("&d=${q.durationSec}")
        if (q.album.isNotEmpty()) url.append("&al=${Http.enc(q.album)}")
        val body = Http.get(url.toString()) ?: return null
        val ttml = JSONObject(body).optStringOrNull("ttml") ?: return null
        return ttmlFound(ttml, "TTML · Better Lyrics")
    }

    // ---- Apple Music via Paxsenix -----------------------------------------------------

    private fun paxsenix(q: Query): Found? {
        if (q.artist.isEmpty()) return null
        var best: Found? = null
        var tried = 0
        val seen = HashSet<String>()
        // Titles and artists are often written in another script than the catalog's (e.g. a Japanese tag vs
        // "SCRAP ART"), so look in the US and JP catalogs and also by album and by artist alone.
        val plainTitle = q.title.replace(PARENTHESES, "")
        val terms = buildList {
            add("$plainTitle ${q.artist}")
            if (q.album.isNotEmpty()) add("${q.album} ${q.artist}")
            add(q.artist)
        }
        outer@ for (store in listOf("us", "jp")) {
            for (term in terms) {
                val songs = searchApple(term, store) ?: continue
                // Explicit releases first: the clean edit of a track carries censored lyrics.
                val order = (0 until songs.length()).sortedBy {
                    val explicit = songs.optJSONObject(it)?.optJSONObject("attributes")?.optString("contentRating") == "explicit"
                    if (avoidCensored && explicit) 0 else 1
                }
                for (i in order) {
                    if (tried >= 2) break@outer
                    val song = songs.optJSONObject(i) ?: continue
                    val a = song.optJSONObject("attributes") ?: continue
                    val id = song.optString("id")
                    if (id.isEmpty() || id in seen) continue
                    if (!sameTrack(q, a.optString("name"), a.optString("artistName"), (a.optLong("durationInMillis") / 1000).toInt(), loose = true)) continue
                    seen += id
                    tried++
                    val body = Http.get("https://lyrics.paxsenix.org/apple-music/lyrics?id=${Http.enc(id)}") ?: continue
                    val found = fromPaxsenix(JSONObject(body))
                    if (found != null && (best == null || LyricsSources.score(found.lyrics, avoidCensored) > LyricsSources.score(best.lyrics, avoidCensored))) best = found
                    if (best?.lyrics?.let { it.wordSynced && !(avoidCensored && censored(it)) } == true) break@outer
                }
                if (best != null) break@outer
            }
        }
        return best
    }

    private fun fromPaxsenix(o: JSONObject): Found? {
        val label = "TTML · Apple Music"
        // Line-only TTML must not hide word timing that the same response carries in another field.
        val ttml = ttmlFound(o.optStringOrNull("ttmlContent"), label)
        if (ttml?.lyrics?.wordSynced == true) return ttml
        var lineOnly = ttml
        o.optStringOrNull("elrc")?.let { elrc ->
            LrcParser.parse(elrc, "LRC · Apple Music")?.takeIf { it.synced }?.let {
                val found = Found(it, "lrc", elrc)
                if (it.wordSynced) return found
                if (lineOnly == null) lineOnly = found
            }
        }
        val content = o.optJSONArray("content")
        if (o.optString("type").equals("Syllable", true) && content != null) {
            val lines = ArrayList<LyricLine>()
            for (i in 0 until content.length()) {
                val line = content.optJSONObject(i) ?: continue
                val parts = line.optJSONArray("text") ?: continue
                if (line.optBoolean("background", false)) continue
                val b = LineBuilder()
                for (j in 0 until parts.length()) {
                    val p = parts.optJSONObject(j) ?: continue
                    b.add(p.optString("text"), p.optLong("timestamp"), p.optLong("endtime"))
                    if (!p.optBoolean("part", false)) b.space()
                }
                if (b.hasWords()) lines += b.build(line.optLong("timestamp"))
            }
            if (lines.isNotEmpty()) {
                Lyrics.fromTimed(lines, label)?.let { return Found(it, "ttml", TtmlWriter.write(lines)) }
            }
        }
        return lineOnly
    }

    private fun searchApple(term: String, store: String): JSONArray? {
        val lang = if (store == "jp") "ja" else "en-US"
        val url = "https://amp-api.music.apple.com/v1/catalog/$store/search?term=${Http.enc(term)}&types=songs&limit=10&l=$lang&platform=web"
        fun call(token: String) = Http.get(
            url,
            agent = Http.BROWSER_AGENT,
            headers = mapOf(
                "Authorization" to "Bearer $token",
                "Origin" to "https://music.apple.com",
                "Referer" to "https://music.apple.com/",
            ),
        )
        val body = try {
            call(appleToken(false))
        } catch (e: Http.Status) {
            if (e.code != 401) throw e
            call(appleToken(true))
        } ?: return null
        return JSONObject(body).optJSONObject("results")?.optJSONObject("songs")?.optJSONArray("data")
    }

    private fun appleToken(refresh: Boolean): String {
        if (!refresh) appleToken?.let { return it }
        return synchronized(tokenLock) {
            val cached = if (refresh) null else appleToken
                ?: runCatching { tokenFile.takeIf { it.isFile }?.readText()?.trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
            if (cached != null) {
                appleToken = cached
                return@synchronized cached
            }
            val page = Http.get("https://beta.music.apple.com", "text/html", Http.BROWSER_AGENT) ?: throw IOException("apple page")
            val script = APPLE_SCRIPT.find(page)?.value ?: throw IOException("apple script not found")
            val code = Http.get("https://beta.music.apple.com$script", "*/*", Http.BROWSER_AGENT, maxBytes = 8 * 1024 * 1024)
                ?: throw IOException("apple script")
            val token = JWT.find(code)?.value ?: throw IOException("apple token not found")
            appleToken = token
            runCatching { tokenFile.writeText(token) }
            token
        }
    }

    // ---- Binimum ----------------------------------------------------------------------

    private fun binimum(q: Query): Found? {
        if (q.artist.isEmpty()) return null
        val url = StringBuilder("https://lyrics-api.binimum.org/?track=${Http.enc(q.title)}&artist=${Http.enc(q.artist)}")
        if (q.album.isNotEmpty()) url.append("&album=${Http.enc(q.album)}")
        if (q.durationSec > 0) url.append("&duration=${q.durationSec}")
        val results = JSONObject(Http.get(url.toString()) ?: return null).optJSONArray("results") ?: return null
        var word: String? = null
        var line: String? = null
        for (i in 0 until results.length()) {
            val r = results.optJSONObject(i) ?: continue
            val link = r.optStringOrNull("lyricsUrl") ?: continue
            if (!link.startsWith("https://")) continue
            if (!sameTrack(q, r.optString("track_name"), r.optString("artist_name"), r.optInt("duration"))) continue
            val timing = r.optString("timing_type")
            if (word == null && timing.equals("word", true)) word = link
            else if (line == null && timing.equals("line", true)) line = link
        }
        val link = word ?: line ?: return null
        return ttmlFound(Http.get(link, "application/ttml+xml"), "TTML · Binimum")
    }

    // ---- LyricsPlus -------------------------------------------------------------------

    private fun lyricsPlus(q: Query): Found? {
        if (q.artist.isEmpty()) return null
        val url = StringBuilder("https://lyricsplus.binimum.org/v2/lyrics/get?title=${Http.enc(q.title)}&artist=${Http.enc(q.artist)}")
        if (q.durationSec > 0) url.append("&duration=${q.durationSec}")
        if (q.album.isNotEmpty()) url.append("&album=${Http.enc(q.album)}")
        val o = JSONObject(Http.get(url.toString()) ?: return null)
        val rows = o.optJSONArray("lyrics") ?: return null
        val type = o.optString("type")
        val words = type.equals("Word", true)
        if (!words && !type.equals("Line", true)) return null
        val lines = ArrayList<LyricLine>()
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val time = row.optLong("time")
            val syl = if (words) row.optJSONArray("syllabus") else null
            val b = LineBuilder()
            if (syl != null) {
                for (j in 0 until syl.length()) {
                    val s = syl.optJSONObject(j) ?: continue
                    if (s.optBoolean("isBackground", false)) continue
                    val start = s.optLong("time")
                    b.add(s.optString("text"), start, start + s.optLong("duration"))
                }
            }
            if (b.hasWords()) lines += b.build(time)
            else if (!words) lines += LyricLine(time, row.optString("text").trim())
        }
        if (lines.isEmpty()) return null
        val lyrics = Lyrics.fromTimed(lines, "TTML · LyricsPlus") ?: return null
        return Found(lyrics, "ttml", TtmlWriter.write(lines))
    }

    // ---- LRCLIB -----------------------------------------------------------------------

    private class LrcHit(val synced: String?, val plain: String?, val instrumental: Boolean, val words: Found? = null)

    private fun lrclib(q: Query): Found? {
        val hit = lrclibHit(q) ?: return null
        if (hit.instrumental) return Found(Lyrics.instrumental("LRCLIB"), null, null)
        hit.words?.let { return it }
        LrcParser.parse(hit.synced, "LRCLIB")?.takeIf { it.synced }?.let { return Found(it, "lrc", hit.synced) }
        val plain = Lyrics.plain(hit.plain, "LRCLIB") ?: return null
        return Found(plain, "txt", hit.plain)
    }

    private fun lrclibHit(q: Query): LrcHit? {
        val base = "https://lrclib.net/api"
        if (q.artist.isNotEmpty()) {
            val url = StringBuilder("$base/get?artist_name=${Http.enc(q.artist)}&track_name=${Http.enc(q.title)}")
            if (q.album.isNotEmpty()) url.append("&album_name=${Http.enc(q.album)}")
            if (q.durationSec > 0) url.append("&duration=${q.durationSec}")
            Http.get(url.toString())?.let { body -> toHit(JSONObject(body))?.let { return it } }
        }
        val search = StringBuilder("$base/search?track_name=${Http.enc(q.title)}")
        if (q.artist.isNotEmpty()) search.append("&artist_name=${Http.enc(q.artist)}")
        val arr = JSONArray(Http.get(search.toString()) ?: return null)
        var best: LrcHit? = null
        var bestScore = Int.MIN_VALUE
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val hit = toHit(o) ?: continue
            var score = if (hit.words != null) 50 else if (!hit.synced.isNullOrBlank()) 40 else 0
            if (q.durationSec > 0 && o.has("duration")) {
                val diff = abs(Math.round(o.optDouble("duration", 0.0)).toInt() - q.durationSec)
                score -= if (diff <= 5) diff else 20 + minOf(diff, 60)
            }
            if (score > bestScore) {
                bestScore = score
                best = hit
            }
        }
        return best
    }

    private fun toHit(o: JSONObject): LrcHit? {
        val synced = o.optStringOrNull("syncedLyrics")
        val plain = o.optStringOrNull("plainLyrics")
        val instrumental = o.optBoolean("instrumental", false)
        // `lyricsfile` is YAML with per-word timing; trust it only when LRCLIB does not say it has none.
        val words = if (o.optBoolean("hasWordSync", true)) {
            LyricsFileParser.parse(o.optStringOrNull("lyricsfile"))?.let { lines ->
                Lyrics.fromTimed(lines, "LRCLIB")?.takeIf { it.wordSynced }?.let { Found(it, "ttml", TtmlWriter.write(lines)) }
            }
        } else {
            null
        }
        return if (synced == null && plain == null && !instrumental && words == null) null else LrcHit(synced, plain, instrumental, words)
    }

    // ---- LRCMUX -----------------------------------------------------------------------

    private fun lrcmux(q: Query): Found? {
        val url = StringBuilder("https://api.lrcmux.dev/get?title=${Http.enc(q.title)}&level=word&format=json")
        if (q.artist.isNotEmpty()) url.append("&artist=${Http.enc(q.artist)}")
        if (q.album.isNotEmpty()) url.append("&album=${Http.enc(q.album)}")
        if (q.durationSec > 0) url.append("&duration=${q.durationSec}")
        val o = JSONObject(Http.get(url.toString()) ?: return null)
        val meta = o.optJSONObject("meta")
        val seconds = o.optJSONObject("track")?.optInt("duration", 0) ?: 0
        if (q.durationSec > 0 && seconds > 0 && abs(seconds - q.durationSec) > 5) return null
        val sourceName = meta?.optJSONObject("source")?.optStringOrNull("name")
        val provider = if (sourceName != null) "lrcmux · $sourceName" else "lrcmux"
        if (meta?.optBoolean("instrumental", false) == true) return Found(Lyrics.instrumental(provider), null, null)
        val rows = o.optJSONArray("lines")?.takeIf { it.length() > 0 } ?: return null
        if (meta == null || meta.optString("level") == "none") {
            val text = (0 until rows.length()).joinToString("\n") { rows.optJSONObject(it)?.optString("text", "").orEmpty() }
            val plain = Lyrics.plain(text, provider) ?: return null
            return Found(plain, "txt", text)
        }
        val timed = ArrayList<LyricLine>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val start = maxOf(0L, row.optLong("start", 0))
            val words = row.optJSONArray("words")
            if (words == null || words.length() == 0) {
                timed += LyricLine(start, row.optString("text", "").trim())
                continue
            }
            val b = LineBuilder()
            for (j in 0 until words.length()) {
                val w = words.optJSONObject(j) ?: continue
                b.add(w.optString("text", ""), w.optLong("start", 0), w.optLong("end", 0))
            }
            timed += b.build(start)
        }
        if (timed.any { it.words != null }) {
            val lyrics = Lyrics.fromTimed(timed, provider) ?: return null
            return Found(lyrics, "ttml", TtmlWriter.write(timed))
        }
        // Line timing only: LRCMUX drops punctuation, so borrow it from LRCLIB's text when that matches.
        val punctuated = lrclibHit(q)?.plain?.let { punctuate(timed, it) }
        val lines = punctuated ?: timed
        val lyrics = Lyrics.fromTimed(lines, if (punctuated != null) "$provider + LRCLIB" else provider) ?: return null
        return Found(lyrics, "lrc", lrcText(lines))
    }

    private fun lrcText(lines: List<LyricLine>): String = lines.joinToString("\n") {
        String.format(Locale.ROOT, "[%02d:%02d.%02d]%s", it.time / 60000, it.time / 1000 % 60, it.time % 1000 / 10, it.text)
    }

    /** Puts [plain]'s punctuation and capitalisation on [timed]; null unless nearly every word lines up. */
    private fun punctuate(timed: List<LyricLine>, plain: String): List<LyricLine>? {
        val tokens = ArrayList<String>()
        val keys = ArrayList<String>()
        for (row in plain.lines()) {
            for (word in row.trim().split(WHITESPACE)) {
                val key = wordKey(word)
                if (key.isNotEmpty()) {
                    tokens += word
                    keys += key
                }
            }
        }
        if (keys.isEmpty()) return null
        var pos = 0
        var total = 0
        var matched = 0
        val out = timed.map { line ->
            val sb = StringBuilder()
            fun append(word: String) {
                if (word.isEmpty()) return
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(word)
            }
            for (word in line.text.split(WHITESPACE)) {
                val key = wordKey(word)
                if (key.isEmpty()) {
                    append(word)
                    continue
                }
                total++
                var hit = -1
                for (j in pos until minOf(pos + ALIGN_WINDOW, keys.size)) {
                    if (keys[j] == key) {
                        hit = j
                        break
                    }
                }
                if (hit < 0) {
                    append(word)
                    continue
                }
                matched++
                append(withCase(tokens[hit], word))
                pos = hit + 1
            }
            LyricLine(line.time, sb.toString())
        }
        return if (total == 0 || matched < total * MIN_ALIGNED) null else out
    }

    private fun withCase(token: String, original: String): String {
        val t = token.indexOfFirst { it.isLetter() }
        val o = original.indexOfFirst { it.isLetter() }
        if (t < 0 || o < 0) return token
        val upper = original[o].isUpperCase()
        val c = token[t]
        if (c.isUpperCase() == upper) return token
        return token.substring(0, t) + (if (upper) c.uppercaseChar() else c.lowercaseChar()) + token.substring(t + 1)
    }

    // ---- shared -----------------------------------------------------------------------

    private fun ttmlFound(ttml: String?, label: String): Found? {
        if (ttml.isNullOrBlank()) return null
        val lyrics = TtmlParser.parse(ttml, label) ?: return null
        return Found(lyrics, "ttml", ttml)
    }

    /**
     * [loose] also accepts a title or artist written in another script when the length matches within 2 s
     * and the other half still agrees, so a tag in Japanese finds the same song listed in Latin letters.
     */
    private fun sameTrack(q: Query, title: String?, artist: String?, seconds: Int, loose: Boolean = false): Boolean {
        if (title.isNullOrEmpty() || artist.isNullOrEmpty() || q.artist.isEmpty()) return false
        if (q.durationSec > 0 && seconds > 0 && abs(q.durationSec - seconds) > 5) return false
        val wanted = wordKey(q.title.replace(PARENTHESES, ""))
        val actual = wordKey(title.replace(PARENTHESES, ""))
        val titleOk = wanted.isNotEmpty() && actual.isNotEmpty() && (wanted.contains(actual) || actual.contains(wanted))
        val wa = wordKey(q.artist)
        val aa = wordKey(artist)
        val artistOk = wa.isNotEmpty() && aa.isNotEmpty() && (wa.contains(aa) || aa.contains(wa))
        if (titleOk && artistOk) return true
        if (!loose || q.durationSec <= 0 || seconds <= 0 || abs(q.durationSec - seconds) > 2) return false
        return titleOk || artistOk
    }

    private fun wordKey(s: String) = NOT_WORD.replace(s.lowercase(), "")

    companion object {
        private val APPLE_SCRIPT = Regex("""/assets/index~[^/"']+\.js""")
        private val JWT = Regex("""eyJ[A-Za-z0-9_=-]+\.[A-Za-z0-9_=-]+\.[A-Za-z0-9_=-]+""")
        private val PARENTHESES = Regex("""\s*[(\[][^)\]]*[)\]]""")
        private val NOT_WORD = Regex("""[^\p{L}\p{N}]+""")
        private val WHITESPACE = Regex("""\s+""")
        private const val ALIGN_WINDOW = 4
        private const val MIN_ALIGNED = 0.9f

        private val CENSOR = Regex("""\*{2,}|\p{L}\*""")

        /** True when the source masked words, e.g. "f***" or "****". */
        fun censored(l: Lyrics): Boolean = l.lines.any { CENSOR.containsMatchIn(it.text) }

        /** Uncensored lyrics beat censored ones; within each group the timing quality decides. */
        fun score(l: Lyrics, avoidCensored: Boolean): Int = rank(l) + if (avoidCensored && censored(l)) 0 else 10

        fun rank(l: Lyrics): Int = when {
            l.wordSynced -> 3
            l.synced || l.instrumental -> 2
            else -> 1
        }

        private fun JSONObject.optStringOrNull(name: String): String? =
            if (isNull(name)) null else optString(name, "").takeIf { it.isNotBlank() }
    }
}
