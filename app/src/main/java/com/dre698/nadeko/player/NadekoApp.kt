package com.dre698.nadeko.player

import android.app.Application
import android.content.Context
import android.os.SystemClock
import com.dre698.nadeko.player.data.AppSettings
import com.dre698.nadeko.player.data.DownloadStore
import com.dre698.nadeko.player.download.Downloads
import com.dre698.nadeko.player.data.ArtCache
import com.dre698.nadeko.player.data.MediaRepository
import com.dre698.nadeko.player.data.PlayHistory
import com.dre698.nadeko.player.i18n.I18n
import com.dre698.nadeko.player.data.PlaylistStore
import com.dre698.nadeko.player.lyrics.LyricsHolder
import com.dre698.nadeko.player.playback.PlayerController
import com.dre698.nadeko.player.yt.YtRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class NadekoApp : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settings: AppSettings
        private set
    lateinit var addons: com.dre698.nadeko.player.stream.AddonStore
        private set
    lateinit var repo: MediaRepository
        private set
    lateinit var controller: PlayerController
        private set
    lateinit var playlists: PlaylistStore
        private set
    lateinit var lyrics: LyricsHolder
        private set
    lateinit var yt: YtRepo
        private set
    lateinit var history: PlayHistory
        private set
    lateinit var downloads: Downloads
        private set
    lateinit var updater: com.dre698.nadeko.player.update.Updater
        private set

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        addons = com.dre698.nadeko.player.stream.AddonStore(this)
        updater = com.dre698.nadeko.player.update.Updater(this)
        val downloadStore = DownloadStore(this)
        repo = MediaRepository(this, settings, downloadStore)
        downloads = Downloads(this, downloadStore) { scope.launch { reloadLibrary() } }
        controller = PlayerController(this, scope)
        playlists = PlaylistStore(this)
        lyrics = LyricsHolder(this, scope, settings)
        yt = YtRepo(this, controller)
        controller.addToLibrary(yt.remote.all())
        history = PlayHistory(this)
        scope.launch {
            combine(controller.currentSong, controller.isPlaying) { song, playing -> if (playing) song?.id else null }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { history.record(it) }
        }
        // Time listened: counted every couple of seconds while playing, and saved when playback pauses.
        scope.launch {
            controller.isPlaying.collectLatest { playing ->
                if (!playing) return@collectLatest
                var last = SystemClock.elapsedRealtime()
                try {
                    while (true) {
                        delay(2_000)
                        val now = SystemClock.elapsedRealtime()
                        controller.currentSong.value?.let { history.addListened(it.id, now - last) }
                        last = now
                    }
                } finally {
                    controller.currentSong.value?.let { history.addListened(it.id, SystemClock.elapsedRealtime() - last) }
                    history.flush()
                }
            }
        }

        I18n.lang = settings.language.flow.value
        scope.launch { settings.language.flow.collect { I18n.lang = it } }

        scope.launch {
            settings.excludedFolders.flow.drop(1).collect {
                val visible = repo.refilter()
                val shown = visible.mapTo(HashSet()) { it.id }
                controller.removeSongs(repo.scanned.value.map { it.id }.filterNot { it in shown }.toSet())
                controller.setLibrary(visible + yt.remote.all())
            }
        }

        // Changing the artist separators re-splits the library that is already loaded.
        scope.launch {
            combine(
                settings.artistDelimiters.flow,
                settings.artistWordDelimiters.flow,
                settings.artistFromTitle.flow,
            ) { a, b, c -> Triple(a, b, c) }
                .drop(1)
                .debounce(300)
                .collect { controller.setLibrary(repo.resplit() + yt.remote.all()) }
        }
    }

    suspend fun reloadLibrary() {
        val songs = repo.refresh()
        controller.setLibrary(songs + yt.remote.all())
        scope.launch(Dispatchers.IO) { ArtCache.prefetch(this@NadekoApp, songs) }
    }
}

val Context.nadeko: NadekoApp get() = applicationContext as NadekoApp
