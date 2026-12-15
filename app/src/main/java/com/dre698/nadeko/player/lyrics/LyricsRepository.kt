package com.dre698.nadeko.player.lyrics

import android.content.Context
import android.net.Uri
import com.dre698.nadeko.player.data.AppSettings
import com.dre698.nadeko.player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

sealed interface LyricsUi {
    data object Idle : LyricsUi
    data object Loading : LyricsUi
    data class Ready(val lyrics: Lyrics) : LyricsUi
    data object NotFound : LyricsUi
    data object Error : LyricsUi
}

private data class Query(val artist: String, val title: String, val album: String, val durationSec: Int)

private data class LrcHit(val synced: String?, val plain: String?, val instrumental: Boolean)

/**
 * Resolution order: manually chosen file -> sidecar file next to the song -> local cache ->
 * online (TTML first for word-level timing, then LRCLIB). Everything found online is cached.
 */
class LyricsRepository(private val context: Context, private val settings: AppSettings) {

    private val root = File(context.filesDir, "lyrics")
    private val manualDir = File(root, "manual")
    private val cacheDir = File(root, "cache")

    init {
        manualDir.mkdirs()
        cacheDir.mkdirs()
    }

    suspend fun load(song: Song, force: Boolean): LyricsUi = withContext(Dispatchers.IO) {
        if (!force) {
            readStored(manualDir, song, "Chosen file")?.let { return@withContext LyricsUi.Ready(it) }
            readSidecar(song)?.let { return@withContext LyricsUi.Ready(it) }
            readStored(cacheDir, song, null)?.let { return@withContext LyricsUi.Ready(it) }
            if (negativeFresh(song)) return@withContext LyricsUi.NotFound
            if (!settings.fetchOnline.flow.value) return@withContext LyricsUi.NotFound
        }
        fetchOnline(song)
    }

    /** Imports a user-chosen .ttml/.lrc/.txt file and makes it the lyrics for [song]. */
    suspend fun importFrom(song: Song, uri: Uri): Lyrics? = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return@withContext null
        val isTtml = text.trimStart().startsWith("<") && text.contains("<tt", ignoreCase = true)
        val lyrics = if (isTtml) TtmlParser.parse(text, "Chosen file") else LrcParser.parse(text, "Chosen file")
        if (lyrics == null) return@withContext null
        deleteStored(manualDir, song)
        File(manualDir, "${song.id}.${if (isTtml) "ttml" else "lrc"}").writeText(text)
        lyrics
    }

    /** Deletes every cached (fetched) lyric; files the user chose manually are kept. */
    suspend fun clearCache() = withContext(Dispatchers.IO) {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    /** Removes the chosen file and cached lyrics for [song]. */
    suspend fun clear(song: Song) = withContext(Dispatchers.IO) {
        deleteStored(manualDir, song)
        deleteStored(cacheDir, song)
        File(cacheDir, "${song.id}.none").delete()
    }

    // ---- local sources -----------------------------------------------------------------

    private fun readStored(dir: File, song: Song, provider: String?): Lyrics? {
        for (ext in listOf("ttml", "lrc", "txt")) {
            val f = File(dir, "${song.id}.$ext")
            if (!f.isFile) continue
            val text = runCatching { f.readText() }.getOrNull() ?: continue
            val label = provider ?: when (ext) {
                "ttml" -> "TTML · cached"
                "lrc" -> "LRC · cached"
                else -> "Plain · cached"
            }
            val parsed = when (ext) {
                "ttml" -> TtmlParser.parse(text, label)
                "lrc" -> LrcParser.parse(text, label)
                else -> Lyrics.plain(text, label)
            }
            if (parsed != null) return parsed
        }
        return null
    }

    /** Best effort: scoped storage often hides non-media files, so a chosen file is the reliable path. */
    private fun readSidecar(song: Song): Lyrics? {
        val path = song.path ?: return null
        val base = path.substringBeforeLast('.', path)
        for (ext in listOf("ttml", "lrc")) {
            val f = File("$base.$ext")
            val text = runCatching { if (f.isFile) f.readText() else null }.getOrNull() ?: continue
            val parsed = if (ext == "ttml") TtmlParser.parse(text, "Local file") else LrcParser.parse(text, "Local file")
            if (parsed != null) return parsed
        }
        return null
    }

    private fun deleteStored(dir: File, song: Song) {
        for (ext in listOf("ttml", "lrc", "txt")) File(dir, "${song.id}.$ext").delete()
    }

    private fun negativeFresh(song: Song): Boolean {
        val f = File(cacheDir, "${song.id}.none")
        return f.isFile && System.currentTimeMillis() - f.lastModified() < NEGATIVE_TTL_MS
    }

    private fun store(song: Song, ext: String, text: String) {
        deleteStored(cacheDir, song)
        File(cacheDir, "${song.id}.none").delete()
        runCatching { File(cacheDir, "${song.id}.$ext").writeText(text) }
    }

    // ---- online ------------------------------------------------------------------------

    private fun fetchOnline(song: Song): LyricsUi {
        val q = queryFor(song)
        if (q.title.isEmpty()) return LyricsUi.NotFound
        var failed = false

        // 1) TTML (word-level timing)
        for (provider in if (settings.preferTtml.flow.value) TTML_PROVIDERS else emptyList()) {
            try {
                val ttml = provider.fetch(q.artist, q.title, q.album, q.durationSec)
                val lyrics = TtmlParser.parse(ttml, provider.label)
                if (ttml != null && lyrics != null && fits(q, lyrics)) {
                    store(song, "ttml", ttml)
                    return LyricsUi.Ready(lyrics)
                }
            } catch (e: Exception) {
                failed = true
            }
        }

        // 2) LRC fallback
        try {
            val hit = fetchLrclib(q)
            if (hit != null) {
                if (hit.instrumental) return LyricsUi.Ready(Lyrics.instrumental(LRCLIB_LABEL))
                val synced = LrcParser.parse(hit.synced, LRCLIB_LABEL)
                if (synced != null && synced.synced && fits(q, synced)) {
                    store(song, "lrc", hit.synced!!)
                    return LyricsUi.Ready(synced)
                }
                val plain = Lyrics.plain(hit.plain, LRCLIB_LABEL)
                if (plain != null) {
                    store(song, "txt", hit.plain!!)
                    return LyricsUi.Ready(plain)
                }
            }
        } catch (e: Exception) {
            failed = true
        }

        if (failed) return LyricsUi.Error
        runCatching { File(cacheDir, "${song.id}.none").writeText("") }
        return LyricsUi.NotFound
    }

    private fun fits(q: Query, lyrics: Lyrics): Boolean {
        if (q.durationSec <= 0 || !lyrics.synced || lyrics.lines.isEmpty()) return true
        return lyrics.lines.last().time / 1000 <= q.durationSec + LATE_LYRICS_SECONDS
    }

    private fun fetchLrclib(q: Query): LrcHit? {
        if (q.artist.isNotEmpty()) {
            val url = StringBuilder("$LRCLIB/get?artist_name=${enc(q.artist)}&track_name=${enc(q.title)}")
            if (q.album.isNotEmpty()) url.append("&album_name=${enc(q.album)}")
            if (q.durationSec > 0) url.append("&duration=${q.durationSec}")
            httpGet(url.toString())?.let { body -> toHit(JSONObject(body))?.let { return it } }
        }
        val search = StringBuilder("$LRCLIB/search?track_name=${enc(q.title)}")
        if (q.artist.isNotEmpty()) search.append("&artist_name=${enc(q.artist)}")
        val body = httpGet(search.toString()) ?: return null
        val arr = JSONArray(body)
        var best: LrcHit? = null
        var bestScore = Int.MIN_VALUE
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val hit = toHit(o) ?: continue
            var score = if (!hit.synced.isNullOrBlank()) 40 else 0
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
        return if (synced == null && plain == null && !instrumental) null else LrcHit(synced, plain, instrumental)
    }

    private fun queryFor(song: Song): Query {
        var artist = song.artist.takeUnless { it == "Unknown artist" }.orEmpty().trim()
        var title = song.title.replace(AUDIO_EXT, "").replace('_', ' ').trim()
        if (artist.isEmpty()) {
            val dash = title.indexOf(" - ")
            if (dash > 0) {
                artist = title.substring(0, dash).trim()
                title = title.substring(dash + 3).trim()
            }
        }
        title = title.replace(DECORATION, "").trim()
        val album = song.album.takeUnless { it == "Unknown album" }.orEmpty()
        return Query(artist, title, album, (song.durationMs / 1000).toInt())
    }

    companion object {
        private const val LRCLIB = "https://lrclib.net/api"
        private const val LRCLIB_LABEL = "LRCLIB"
        private const val LATE_LYRICS_SECONDS = 20
        private const val NEGATIVE_TTL_MS = 7L * 24 * 3600 * 1000
        private const val USER_AGENT = "NadekoPlayer/0.1 (personal use)"

        private val AUDIO_EXT = Regex("""\.(mp3|m4a|flac|ogg|oga|opus|wav|aac|alac|wma)$""", RegexOption.IGNORE_CASE)
        private val DECORATION = Regex(
            """\s*[(\[][^)\]]*(official|lyric|video|audio|visualizer|remaster|hq|hd)[^)\]]*[)\]]""",
            RegexOption.IGNORE_CASE,
        )

        /** TTML sources, tried in order. Third-party endpoints can break; swap them here. */
        private val TTML_PROVIDERS: List<TtmlProvider> = listOf(
            TtmlProvider("TTML · Better Lyrics") { artist, title, album, duration ->
                if (artist.isEmpty()) return@TtmlProvider null
                val url = StringBuilder("https://lyrics-api.boidu.dev/getLyrics?s=${enc(title)}&a=${enc(artist)}")
                if (duration > 0) url.append("&d=$duration")
                if (album.isNotEmpty()) url.append("&al=${enc(album)}")
                httpGet(url.toString())?.let { JSONObject(it).optStringOrNull("ttml") }
            },
        )

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        private fun JSONObject.optStringOrNull(name: String): String? =
            if (isNull(name)) null else optString(name, "").takeIf { it.isNotBlank() }

        /** Returns the body, or null on 404. Throws on network/server errors. */
        private fun httpGet(url: String): String? {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 8000
                c.readTimeout = 12000
                c.setRequestProperty("User-Agent", USER_AGENT)
                c.setRequestProperty("Accept", "application/json")
                val code = c.responseCode
                if (code == 404) return null
                if (code !in 200..299) throw IOException("http $code")
                val bytes = c.inputStream.use { it.readBytes() }
                return bytes.toString(Charsets.UTF_8)
            } finally {
                c.disconnect()
            }
        }
    }
}

private class TtmlProvider(
    val label: String,
    val fetch: (artist: String, title: String, album: String, durationSec: Int) -> String?,
)
