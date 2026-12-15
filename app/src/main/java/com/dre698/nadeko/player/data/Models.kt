package com.dre698.nadeko.player.data

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: Uri,
    val path: String?,
    val trackNo: Int,
)

data class Album(val id: Long, val name: String, val artist: String, val songs: List<Song>)

data class Artist(val name: String, val songs: List<Song>)

data class Playlist(val id: String, val name: String, val songIds: List<Long>)

fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000).toInt()
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
