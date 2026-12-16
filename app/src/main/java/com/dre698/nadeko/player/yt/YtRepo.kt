package com.dre698.nadeko.player.yt

import android.content.Context
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.playback.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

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

    /** Feeds by chip params ("" = unfiltered), so switching tabs doesn't reload them. */
    private val feeds = HashMap<String, HomeFeed>()

    fun cachedHome(params: String?): HomeFeed? = feeds[params.orEmpty()]

    fun clearHome() = feeds.clear()

    suspend fun home(params: String?): HomeFeed = client.home(params).also { keep(params, it) }

    suspend fun homeMore(params: String?, feed: HomeFeed): HomeFeed {
        val more = client.homeMore(feed.continuation!!)
        return HomeFeed(feed.chips, feed.sections + more.sections, more.continuation).also { keep(params, it) }
    }

    private fun keep(params: String?, feed: HomeFeed) {
        register(feed.sections.flatMap { s -> s.items.filterIsInstance<HomeItem.Track>().map { it.song } })
        feeds[params.orEmpty()] = feed
    }

    suspend fun radio(videoId: String): List<Song> = register(client.radio(videoId))

    suspend fun playlists(): List<YtPlaylist> = client.libraryPlaylists()
    suspend fun songs(playlistId: String): YtTracks = client.playlistSongs(playlistId).also { register(it.songs) }
    suspend fun search(query: String): List<Song> = register(client.search(query))

    private val _liked = MutableStateFlow<Set<String>>(emptySet())

    /** Video ids liked on the signed-in account; filled by [ensureLiked] and kept current by [setLiked]. */
    val liked: StateFlow<Set<String>> = _liked
    private var likedFor: String? = null

    /** Loads the account's liked songs once per signed-in session. */
    suspend fun ensureLiked() {
        val cookie = auth.cookie
        if (cookie.isEmpty() || likedFor == cookie) return
        _liked.value = client.playlistSongs("LM").songs.mapNotNull { it.videoId }.toSet()
        likedFor = cookie
    }

    suspend fun setLiked(videoId: String, liked: Boolean) {
        check(auth.loggedIn.value) { "Not signed in" }
        client.setLiked(videoId, liked)
        _liked.value = if (liked) _liked.value + videoId else _liked.value - videoId
    }

    suspend fun addToPlaylist(playlistId: String, videoId: String) {
        check(auth.loggedIn.value) { "Not signed in" }
        client.addToPlaylist(playlistId, videoId)
    }
}
