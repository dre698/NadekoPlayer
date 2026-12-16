package com.dre698.nadeko.player.yt

import com.dre698.nadeko.player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class YtPlaylist(val id: String, val title: String, val subtitle: String, val thumb: String?)

/**
 * Minimal YouTube Music "InnerTube" client. Library pages need the account cookie plus a
 * SAPISIDHASH header. Responses are walked generically (find every renderer of a kind) because the
 * page layout changes often, which is also why client version and API key are read from the site.
 */
class YtTracks(val songs: List<Song>, val unavailable: Int, val duplicate: Int)

class YtClient(private val auth: YtAuth) {

    private val origin = "https://music.youtube.com"
    private val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    @Volatile private var clientVersion = "1.20251201.01.00"
    @Volatile private var apiKey = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"
    @Volatile private var visitorData: String? = null
    @Volatile private var bootstrapped = false

    // ---- public API ---------------------------------------------------------------------

    suspend fun libraryPlaylists(): List<YtPlaylist> = withContext(Dispatchers.IO) {
        val out = ArrayList<YtPlaylist>()
        out += YtPlaylist("LM", "Liked music", "Songs you liked", null)
        var root = browse(JSONObject().put("browseId", "FEmusic_liked_playlists"))
        repeat(MAX_PAGES) {
            for (r in root.findAll("musicTwoRowItemRenderer")) {
                val id = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                if (!id.startsWith("VL")) continue
                val pid = id.removePrefix("VL")
                if (out.any { it.id == pid }) continue
                out += YtPlaylist(
                    pid,
                    r.runsText("title"),
                    r.runsText("subtitle"),
                    r.thumbnails().lastOrNull(),
                )
            }
            val token = root.continuation() ?: return@withContext out
            root = browse(JSONObject().put("continuation", token))
        }
        out
    }

    suspend fun playlistSongs(playlistId: String): YtTracks = withContext(Dispatchers.IO) {
        val out = ArrayList<Song>()
        val skipped = Skipped()
        var root = browse(JSONObject().put("browseId", "VL$playlistId"))
        val seen = HashSet<String>()
        repeat(MAX_PAGES) {
            parsePlaylistPage(root, out, skipped)
            val token = root.continuation()?.takeIf { seen.add(it) } ?: return@withContext YtTracks(out, skipped.unavailable, skipped.duplicate)
            root = browse(JSONObject().put("continuation", token))
        }
        YtTracks(out, skipped.unavailable, skipped.duplicate)
    }

    suspend fun search(query: String): List<Song> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("query", query).put("params", SONGS_FILTER)
        val out = ArrayList<Song>()
        parseSongs(post("search", body), out)
        out
    }

    // ---- parsing ------------------------------------------------------------------------

    private class Skipped(var unavailable: Int = 0, var duplicate: Int = 0)

    private fun parseSongs(root: JSONObject, out: MutableList<Song>, skipped: Skipped? = null) {
        for (r in root.findAll("musicResponsiveListItemRenderer")) {
            val videoId = r.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotEmpty() }
                ?: r.findAll("watchEndpoint").firstOrNull()?.optString("videoId")?.takeIf { it.isNotEmpty() }
                
            if (videoId == null) {
                skipped?.let { it.unavailable++ }
                continue
            }
            if (out.any { it.videoId == videoId }) {
                skipped?.let { it.duplicate++ }
                continue
            }
            val cols = r.optJSONArray("flexColumns")
            val title = cols.columnRuns(0).firstOrNull()?.optString("text").orEmpty()
            if (title.isEmpty()) {
                skipped?.let { it.unavailable++ }
                continue
            }
            val subRuns = cols.columnRuns(1)
            val artists = subRuns.filter { it.browseId().startsWith("UC") }.map { it.optString("text") }
                .ifEmpty { subRuns.firstOrNull()?.optString("text")?.takeIf { it.isNotBlank() && it != "Song" }?.let { listOf(it) } ?: emptyList() }
            val album = subRuns.firstOrNull { it.browseId().startsWith("MPRE") }?.optString("text").orEmpty()
            val fixedText = r.optJSONArray("fixedColumns")?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.optJSONObject("text")
            // Playlist rows carry the length as simpleText, older layouts as runs.
            var duration = (fixedText?.optString("simpleText")?.takeIf { it.isNotEmpty() }
                ?: fixedText?.optJSONArray("runs")?.optJSONObject(0)?.optString("text"))
                ?.let(::parseDuration) ?: 0L
            // Search rows put it last in the subtitle ("Song • Artist • Album • 3:45").
            if (duration == 0L) {
                duration = subRuns.asReversed().map { it.optString("text").trim() }
                    .firstOrNull { DURATION.matches(it) }?.let(::parseDuration) ?: 0L
            }
            // Last resort for layouts that move the length elsewhere in the row.
            if (duration == 0L) duration = findDuration(r)
            val thumb = r.thumbnails().lastOrNull()?.let(::upscale)
            out += remoteSong(videoId, title, artists.ifEmpty { listOf("Unknown artist") }, album.ifEmpty { "YouTube Music" }, duration, thumb)
        }
    }

    private fun JSONArray?.columnRuns(i: Int, fixed: Boolean = false): List<JSONObject> {
        val col = this?.optJSONObject(i)?.optJSONObject(
            if (fixed) "musicResponsiveListItemFixedColumnRenderer" else "musicResponsiveListItemFlexColumnRenderer"
        ) ?: return emptyList()
        val runs = col.optJSONObject("text")?.optJSONArray("runs") ?: return emptyList()
        return List(runs.length()) { runs.getJSONObject(it) }
    }

    private fun JSONObject.browseId() =
        optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()

    private fun JSONObject.runsText(key: String): String {
        val runs = optJSONObject(key)?.optJSONArray("runs") ?: return ""
        return (0 until runs.length()).joinToString("") { runs.getJSONObject(it).optString("text") }
    }

    private fun JSONObject.thumbnails(): List<String> {
        val urls = ArrayList<String>()
        val arr = findArrays("thumbnails").firstOrNull() ?: return urls
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("url")?.takeIf { it.isNotEmpty() }?.let { urls += it }
        return urls
    }

    private fun upscale(url: String) = url.replace(Regex("=w\\d+-h\\d+"), "=w544-h544")

    private fun parseDuration(s: String): Long {
        if (!DURATION.matches(s.trim())) return 0L
        var sec = 0L
        for (p in s.trim().split(':')) sec = sec * 60 + (p.toLongOrNull() ?: return 0L)
        return sec * 1000
    }

    /** First "m:ss" text anywhere in the row, skipping the title column (a song can be named like a time). */
    private fun findDuration(row: JSONObject): Long {
        fun walk(v: Any?, key: String): Long {
            when (v) {
                is String -> if (key == "text" || key == "simpleText") return parseDuration(v)
                is JSONObject -> for (k in v.keys()) walk(v.opt(k), k).let { if (it > 0) return it }
                is JSONArray -> for (i in (if (key == "flexColumns") 1 else 0) until v.length()) {
                    walk(v.opt(i), key).let { if (it > 0) return it }
                }
            }
            return 0L
        }
        return walk(row, "")
    }

    private fun JSONObject.tokenIn(): String? =
        findAll("nextContinuationData").firstOrNull()?.optString("continuation")?.takeIf { it.isNotEmpty() }
            ?: findAll("continuationCommand").firstOrNull()?.optString("token")?.takeIf { it.isNotEmpty() }

    /** Page scopes that hold the actual track list; suggestion/related shelves on the same page are ignored. */
    private fun JSONObject.songScopes(): List<JSONObject> =
        findAll("musicPlaylistShelfRenderer") + findAll("musicPlaylistShelfContinuation") + findAll("appendContinuationItemsAction")

    private fun JSONObject.continuation(): String? {
        for (scope in songScopes()) scope.tokenIn()?.let { return it }
        return tokenIn()
    }

    private fun parsePlaylistPage(root: JSONObject, out: MutableList<Song>, skipped: Skipped) {
        val scopes = root.songScopes()
        if (scopes.isEmpty()) parseSongs(root, out, skipped) else scopes.forEach { parseSongs(it, out, skipped) }
    }

    private fun JSONObject.findAll(key: String): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    val keys = v.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val child = v.opt(k)
                        if (k == key && child is JSONObject) out += child
                        walk(child)
                    }
                }
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
            }
        }
        walk(this)
        return out
    }

    private fun JSONObject.findArrays(key: String): List<JSONArray> {
        val out = ArrayList<JSONArray>()
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    val keys = v.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val child = v.opt(k)
                        if (k == key && child is JSONArray) out += child
                        walk(child)
                    }
                }
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i))
            }
        }
        walk(this)
        return out
    }

    // ---- transport ----------------------------------------------------------------------

    private fun browse(body: JSONObject): JSONObject = post("browse", body)

    private fun bootstrap() {
        if (bootstrapped) return
        runCatching {
            val c = URL("$origin/").openConnection() as HttpURLConnection
            try {
                c.setRequestProperty("User-Agent", ua)
                if (auth.cookie.isNotEmpty()) c.setRequestProperty("Cookie", auth.cookie)
                c.connectTimeout = 10_000
                c.readTimeout = 15_000
                val html = c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
                Regex("\"INNERTUBE_CLIENT_VERSION\":\"([^\"]+)\"").find(html)?.let { clientVersion = it.groupValues[1] }
                Regex("\"INNERTUBE_API_KEY\":\"([^\"]+)\"").find(html)?.let { apiKey = it.groupValues[1] }
                Regex("\"VISITOR_DATA\":\"([^\"]+)\"").find(html)?.let { visitorData = it.groupValues[1] }
            } finally {
                c.disconnect()
            }
        }
        bootstrapped = true
    }

    private fun post(endpoint: String, extra: JSONObject): JSONObject {
        bootstrap()
        val client = JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", clientVersion)
            .put("hl", "en")
            .put("gl", "US")
        visitorData?.let { client.put("visitorData", it) }
        val body = JSONObject(extra.toString()).put("context", JSONObject().put("client", client))
        val c = URL("$origin/youtubei/v1/$endpoint?prettyPrint=false&key=$apiKey").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("User-Agent", ua)
            c.setRequestProperty("Origin", origin)
            c.setRequestProperty("Referer", "$origin/")
            c.setRequestProperty("X-Origin", origin)
            c.setRequestProperty("X-Goog-AuthUser", "0")
            visitorData?.let { c.setRequestProperty("X-Goog-Visitor-Id", it) }
            if (auth.cookie.isNotEmpty()) {
                c.setRequestProperty("Cookie", auth.cookie)
                auth.authorization(origin)?.let { c.setRequestProperty("Authorization", it) }
            }
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            if (code == 401 || code == 403) throw IllegalStateException("Not signed in or session expired ($code)")
            if (code !in 200..299) throw java.io.IOException("YouTube Music http $code")
            return JSONObject(c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8))
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val MAX_PAGES = 15
        private val DURATION = Regex("""\d{1,2}(:\d{2}){1,2}""")
        private const val SONGS_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
    }
}
