package com.dre698.nadeko.player.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context, private val settings: AppSettings) {

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    private fun artistsOf(artist: String, title: String): List<String> = ArtistSplit.collect(
        rawArtist = artist,
        title = title,
        delimiters = settings.artistDelimiters.flow.value,
        words = settings.artistWordDelimiters.flow.value,
        extractFromTitle = settings.artistFromTitle.flow.value,
    )

    /** Re-applies the artist separators to the songs already loaded. */
    suspend fun resplit(): List<Song> = withContext(Dispatchers.Default) {
        val out = _songs.value.map { it.copy(artists = artistsOf(it.artist, it.title)) }
        _songs.value = out
        out
    }

    suspend fun refresh(): List<Song> = withContext(Dispatchers.IO) {
        val out = ArrayList<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
        context.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDuration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val title = c.getString(iTitle).orUnknown("Unknown title")
                val artist = c.getString(iArtist).orUnknown("Unknown artist")
                out += Song(
                    id = id,
                    title = title,
                    artist = artist,
                    album = c.getString(iAlbum).orUnknown("Unknown album"),
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDuration),
                    uri = ContentUris.withAppendedId(collection, id),
                    path = c.getString(iData),
                    trackNo = c.getInt(iTrack) % 1000,
                    artists = artistsOf(artist, title),
                    addedAt = c.getLong(iAdded),
                )
            }
        }
        out.sortBy { it.title.lowercase() }
        _songs.value = out
        _loaded.value = true
        out
    }

    private fun String?.orUnknown(fallback: String): String =
        if (this.isNullOrBlank() || this == "<unknown>") fallback else this
}
