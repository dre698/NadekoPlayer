package com.dre698.nadeko.player.yt

import android.content.Context
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.playback.PlayerController

/** Ties the client to the remote store and the player's song registry. */
class YtRepo(context: Context, private val controller: PlayerController) {
    val auth = YtAuth(context)
    val remote = RemoteStore(context)
    private val client = YtClient(auth)

    init {
        StreamResolver.auth = auth
    }

    private fun register(list: List<Song>): List<Song> {
        remote.add(list)
        controller.addToLibrary(list)
        return list
    }

    suspend fun playlists(): List<YtPlaylist> = client.libraryPlaylists()
    suspend fun songs(playlistId: String): YtTracks = client.playlistSongs(playlistId).also { register(it.songs) }
    suspend fun search(query: String): List<Song> = register(client.search(query))
}
