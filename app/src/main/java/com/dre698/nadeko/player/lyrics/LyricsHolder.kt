package com.dre698.nadeko.player.lyrics

import android.content.Context
import android.net.Uri
import com.dre698.nadeko.player.data.AppSettings
import com.dre698.nadeko.player.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Holds the lyrics state for whichever song the lyrics view last asked for. */
class LyricsHolder(context: Context, private val scope: CoroutineScope, private val settings: AppSettings) {

    private val repo = LyricsRepository(context, settings)
    private val prefs = context.getSharedPreferences("nadeko_lyrics", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<LyricsUi>(LyricsUi.Idle)
    val state: StateFlow<LyricsUi> = _state

    /** Per-song timing offset in ms. Positive shows lines earlier, negative later. */
    private val _offsetMs = MutableStateFlow(0)
    val offsetMs: StateFlow<Int> = _offsetMs

    private var songId = -1L
    private var job: Job? = null
    private var romanJob: Job? = null

    fun ensure(song: Song) {
        if (song.id == songId) return
        start(song, force = false)
    }

    fun refetch(song: Song) = start(song, force = true)

    fun setOffset(song: Song, ms: Int) {
        val v = ms.coerceIn(-10_000, 10_000)
        _offsetMs.value = v
        prefs.edit().apply { if (v == 0) remove("offset_${song.id}") else putInt("offset_${song.id}", v) }.apply()
    }

    fun clearAllCache(onDone: () -> Unit = {}) {
        scope.launch {
            repo.clearCache()
            onDone()
        }
    }

    fun clear(song: Song) {
        job?.cancel()
        romanJob?.cancel()
        songId = song.id
        job = scope.launch {
            repo.clear(song)
            _state.value = LyricsUi.NotFound
        }
    }

    fun import(song: Song, uri: Uri) {
        job?.cancel()
        romanJob?.cancel()
        songId = song.id
        _state.value = LyricsUi.Loading
        job = scope.launch {
            val lyrics = repo.importFrom(song, uri)
            if (lyrics != null) setReady(song, lyrics) else _state.value = LyricsUi.Error
        }
    }

    /** Keeps the current lyrics permanently. */
    fun keep(song: Song, onDone: (Boolean) -> Unit) {
        scope.launch { onDone(repo.keep(song)) }
    }

    suspend fun rawExtension(song: Song): String? = repo.raw(song)?.first

    fun export(song: Song, uri: Uri, onDone: (Boolean) -> Unit) {
        scope.launch { onDone(repo.exportTo(song, uri)) }
    }

    private fun start(song: Song, force: Boolean) {
        songId = song.id
        _offsetMs.value = prefs.getInt("offset_${song.id}", 0)
        job?.cancel()
        romanJob?.cancel()
        _state.value = LyricsUi.Loading
        job = scope.launch {
            val result = repo.load(song, force)
            if (result is LyricsUi.Ready) setReady(song, result.lyrics) else _state.value = result
        }
    }

    private fun setReady(song: Song, lyrics: Lyrics) {
        _state.value = LyricsUi.Ready(lyrics)
        if (!settings.onlineRomanization.flow.value || !settings.fetchOnline.flow.value) return
        if (Romanizer.onlineCandidates(lyrics.lines).isEmpty()) return
        romanJob?.cancel()
        romanJob = scope.launch {
            val better = repo.romanizeOnline(song, lyrics) ?: return@launch
            if (songId == song.id) _state.value = LyricsUi.Ready(better)
        }
    }
}
