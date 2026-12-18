package com.dre698.nadeko.player.yt

import com.dre698.nadeko.player.data.Song

/** One card of the YouTube Music home feed: a single track, or an album, artist, playlist or mix that opens its own page. */
sealed interface HomeItem {
    data class Track(val song: Song) : HomeItem
    data class Collection(
        val id: String,
        val title: String,
        val subtitle: String,
        val thumb: String?,
        val kind: YtKind = YtKind.PLAYLIST,
    ) : HomeItem
}

data class HomeSection(val title: String, val items: List<HomeItem>)

/** A mood filter such as "Relax" or "Workout"; [params] goes back to the home request. */
data class HomeChip(val title: String, val params: String)

data class HomeFeed(val chips: List<HomeChip>, val sections: List<HomeSection>, val continuation: String?)
