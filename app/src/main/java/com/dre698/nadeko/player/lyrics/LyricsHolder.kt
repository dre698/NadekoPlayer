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
class LyricsHolder(context: Context, private val scope: CoroutineScope, settings: AppSettings) {

    private val repo = LyricsRepository(context, settings)
    private val _state = MutableStateFlow<LyricsUi>(LyricsUi.Idle)
    val state: StateFlow<LyricsUi> = _state

    private var songId = -1L
    private var job: Job? = null

    fun ensure(song: Song) {
        if (song.id == songId) return
        start(song, force = false)
    }

    fun refetch(song: Song) = start(song, force = true)

    fun clearAllCache(onDone: () -> Unit = {}) {
        scope.launch {
            repo.clearCache()
            onDone()
        }
    }

    fun clear(song: Song) {
        job?.cancel()
        songId = song.id
        job = scope.launch {
            repo.clear(song)
            _state.value = LyricsUi.NotFound
        }
    }

    fun import(song: Song, uri: Uri) {
        job?.cancel()
        songId = song.id
        _state.value = LyricsUi.Loading
        job = scope.launch {
            val lyrics = repo.importFrom(song, uri)
            _state.value = if (lyrics != null) LyricsUi.Ready(lyrics) else LyricsUi.Error
        }
    }

    private fun start(song: Song, force: Boolean) {
        songId = song.id
        job?.cancel()
        _state.value = LyricsUi.Loading
        job = scope.launch { _state.value = repo.load(song, force) }
    }
}
