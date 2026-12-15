package com.dre698.nadeko.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.dre698.nadeko.player.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerController(private val context: Context, scope: CoroutineScope) {

    private var controller: MediaController? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var library: Map<String, Song> = emptyMap()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle

    private val _repeat = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeat: StateFlow<Int> = _repeat

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue

    private val _queueIndex = MutableStateFlow(-1)
    val queueIndex: StateFlow<Int> = _queueIndex

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)
    }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                c.addListener(listener)
                refresh(c)
                pending.forEach { it(c) }
                pending.clear()
            }
        }, ContextCompat.getMainExecutor(context))

        scope.launch {
            _isPlaying.collectLatest { playing ->
                while (playing && isActive) {
                    controller?.let { _positionMs.value = it.currentPosition }
                    delay(200)
                }
            }
        }
    }

    fun setLibrary(songs: List<Song>) {
        library = songs.associateBy { it.id.toString() }
        controller?.let { refresh(it) }
    }

    /** Smooth, locally-extrapolated position for per-frame consumers like lyrics. */
    fun livePosition(): Long = controller?.currentPosition ?: _positionMs.value

    private fun refresh(p: Player) {
        _isPlaying.value = p.isPlaying
        _shuffle.value = p.shuffleModeEnabled
        _repeat.value = p.repeatMode
        _positionMs.value = p.currentPosition
        val items = List(p.mediaItemCount) { p.getMediaItemAt(it) }
        _queue.value = items.mapNotNull { library[it.mediaId] }
        val idx = p.currentMediaItemIndex
        _queueIndex.value = if (idx in items.indices) idx else -1
        val song = p.currentMediaItem?.let { library[it.mediaId] }
        _currentSong.value = song
        val d = p.duration
        _durationMs.value = if (d == C.TIME_UNSET || d <= 0) song?.durationMs ?: 0L else d
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else pending += block
    }

    fun play(songs: List<Song>, index: Int) = withController { c ->
        c.setMediaItems(songs.map { it.toMediaItem() }, index.coerceIn(0, (songs.size - 1).coerceAtLeast(0)), 0L)
        c.prepare()
        c.play()
    }

    fun playShuffled(songs: List<Song>) {
        if (songs.isEmpty()) return
        withController { it.shuffleModeEnabled = true }
        play(songs, songs.indices.random())
    }

    fun togglePlay() = withController { c -> if (c.isPlaying) c.pause() else c.play() }

    fun next() = withController { it.seekToNextMediaItem() }

    fun previous() = withController { c ->
        if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
    }

    fun seekTo(ms: Long) = withController {
        it.seekTo(ms)
        _positionMs.value = ms
    }

    fun skipTo(index: Int) = withController {
        it.seekToDefaultPosition(index)
        it.play()
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playNext(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) {
            c.setMediaItem(song.toMediaItem()); c.prepare(); c.play()
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
        }
    }

    fun enqueue(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) {
            c.setMediaItem(song.toMediaItem()); c.prepare(); c.play()
        } else {
            c.addMediaItem(song.toMediaItem())
        }
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(Uri.parse("content://media/external/audio/albumart/$albumId"))
                .build()
        )
        .build()
}
