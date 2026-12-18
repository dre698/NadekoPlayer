package com.dre698.nadeko.player.playback

import android.content.Intent
import android.net.Uri
import com.dre698.nadeko.player.NadekoApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Timeline
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.dre698.nadeko.player.stream.QualityResolver
import com.dre698.nadeko.player.yt.StreamResolver
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.dre698.nadeko.player.playback.eq.EqualizerProcessor
import com.dre698.nadeko.player.playback.eq.EqStore
import com.dre698.nadeko.player.playback.eq.manualCurve
import kotlinx.coroutines.flow.combine
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val equalizer = EqualizerProcessor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val dataSource = ResolvingDataSource.Factory(
            DefaultDataSource.Factory(
                this,
                DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
            )
        ) { spec ->
            if (spec.uri.scheme == "ytm") {
                val id = spec.uri.lastPathSegment ?: throw java.io.IOException("bad ytm uri")
                val r = QualityResolver.resolve(application as NadekoApp, id)
                spec.buildUpon()
                    .setUri(Uri.parse(r.url))
                    .setHttpRequestHeaders(spec.httpRequestHeaders + ("User-Agent" to r.userAgent))
                    .build()
            } else spec
        }
        // The equalizer sits first in the sink's processor chain, ahead of the silence skipper.
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioProcessorChain(DefaultAudioSink.DefaultAudioProcessorChain(equalizer))
                    .build()
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        // A stream that cannot be resolved or played should not stall the queue.
        player.addListener(object : Player.Listener {
            private var retriedId: String? = null

            /** Resolves the stream URLs of the current and next songs ahead of time, so skipping is instant. */
            private fun prefetchAhead() {
                val timeline = player.currentTimeline
                if (timeline.isEmpty) return
                var i = player.currentMediaItemIndex
                repeat(3) {
                    val uri = player.getMediaItemAt(i).localConfiguration?.uri
                    if (uri?.scheme == "ytm") uri.lastPathSegment?.let { QualityResolver.prefetch(application as NadekoApp, it) }
                    i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
                    if (i == C.INDEX_UNSET) return
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = prefetchAhead()

            override fun onTimelineChanged(timeline: Timeline, reason: Int) = prefetchAhead()

            override fun onPlayerError(error: PlaybackException) {
                val id = player.currentMediaItem?.mediaId
                val http = error.cause
                // A cached stream URL can go stale (403): resolve it again once before giving up on the song.
                if (id != null && id != retriedId && http is HttpDataSource.InvalidResponseCodeException) {
                    retriedId = id
                    StreamResolver.clearCache()
                    QualityResolver.clearCache()
                    player.prepare()
                    player.play()
                    return
                }
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })
        val settings = (application as NadekoApp).settings
        scope.launch { settings.pauseOnUnplug.flow.collect { player.setHandleAudioBecomingNoisy(it) } }
        scope.launch { settings.skipSilence.flow.collect { player.setSkipSilenceEnabled(it) } }
        scope.launch {
            combine(settings.eqEnabled.flow, settings.eqBands.flow) { on, bands -> on to bands }
                .collect { (on, bands) -> equalizer.setTuning(on, manualCurve(EqStore.parseBands(bands))) }
        }
        session = MediaSession.Builder(this, WrappingNextPlayer(player)).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

/**
 * ExoPlayer disables "next" on the last song of the (shuffled) order when repeat is off, so the button, the
 * notification and headset keys silently do nothing even though the queue list still shows songs below the
 * current one. This keeps "next" always available: at the end it reshuffles (or restarts the queue) and plays on.
 */
private class WrappingNextPlayer(private val exo: ExoPlayer) : ForwardingPlayer(exo) {

    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .build()

    override fun isCommandAvailable(command: Int): Boolean =
        command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
            command == Player.COMMAND_SEEK_TO_NEXT ||
            super.isCommandAvailable(command)

    override fun seekToNextMediaItem() {
        if (!wrapToStart()) super.seekToNextMediaItem()
    }

    override fun seekToNext() {
        if (!wrapToStart()) super.seekToNext()
    }

    /** Returns true when there was no next song and it jumped to a new start instead. */
    private fun wrapToStart(): Boolean {
        val count = exo.mediaItemCount
        if (count == 0 || exo.hasNextMediaItem()) return false
        val shuffle = exo.shuffleModeEnabled
        if (shuffle && count > 1) exo.setShuffleOrder(DefaultShuffleOrder(count))
        val timeline = exo.currentTimeline
        var target = timeline.getFirstWindowIndex(shuffle)
        if (target == C.INDEX_UNSET) target = 0
        // A fresh shuffle can put the current song first; skip it so next never replays the same song.
        if (target == exo.currentMediaItemIndex && count > 1) {
            val after = timeline.getNextWindowIndex(target, Player.REPEAT_MODE_OFF, shuffle)
            if (after != C.INDEX_UNSET) target = after
        }
        exo.seekToDefaultPosition(target)
        exo.play()
        return true
    }
}
