package com.dre698.nadeko.player

import android.app.Application
import android.content.Context
import com.dre698.nadeko.player.data.AppSettings
import com.dre698.nadeko.player.data.MediaRepository
import com.dre698.nadeko.player.data.PlaylistStore
import com.dre698.nadeko.player.lyrics.LyricsHolder
import com.dre698.nadeko.player.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NadekoApp : Application() {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settings: AppSettings
        private set
    lateinit var repo: MediaRepository
        private set
    lateinit var controller: PlayerController
        private set
    lateinit var playlists: PlaylistStore
        private set
    lateinit var lyrics: LyricsHolder
        private set

    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        repo = MediaRepository(this)
        controller = PlayerController(this, scope)
        playlists = PlaylistStore(this)
        lyrics = LyricsHolder(this, scope, settings)
    }

    suspend fun reloadLibrary() {
        val songs = repo.refresh()
        controller.setLibrary(songs)
    }
}

val Context.nadeko: NadekoApp get() = applicationContext as NadekoApp
