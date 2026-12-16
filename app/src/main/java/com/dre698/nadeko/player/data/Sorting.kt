package com.dre698.nadeko.player.data

/** One way to order a list; [label] is the English text passed through tr(). */
data class SortOption(val key: String, val label: String, val defaultAscending: Boolean = true)

/** A chosen [key] plus direction, stored as "key:asc" or "key:desc". */
data class SortSpec(val key: String, val ascending: Boolean) {
    fun encode() = "$key:${if (ascending) "asc" else "desc"}"

    companion object {
        fun parse(raw: String, options: List<SortOption>): SortSpec {
            val key = raw.substringBefore(':')
            val option = options.firstOrNull { it.key == key } ?: return SortSpec(options.first().key, options.first().defaultAscending)
            return SortSpec(option.key, raw.substringAfter(':', "asc") != "desc")
        }
    }
}

object Sorts {
    val songs = listOf(
        SortOption("title", "Title"),
        SortOption("artist", "Artist"),
        SortOption("album", "Album"),
        SortOption("duration", "Duration"),
        SortOption("added", "Date added", defaultAscending = false),
    )
    val albums = listOf(
        SortOption("name", "Name"),
        SortOption("artist", "Artist"),
        SortOption("songs", "Number of songs", defaultAscending = false),
    )
    val artists = listOf(
        SortOption("name", "Name"),
        SortOption("songs", "Number of songs", defaultAscending = false),
    )
    val playlists = listOf(
        SortOption("created", "Created"),
        SortOption("name", "Name"),
        SortOption("songs", "Number of songs", defaultAscending = false),
    )

    private fun <T> Comparator<T>.dir(spec: SortSpec): Comparator<T> = if (spec.ascending) this else reversed()

    fun sortSongs(list: List<Song>, spec: SortSpec): List<Song> {
        val by: Comparator<Song> = when (spec.key) {
            "artist" -> compareBy<Song>({ it.artist.lowercase() }, { it.title.lowercase() })
            "album" -> compareBy<Song>({ it.album.lowercase() }, { it.trackNo }, { it.title.lowercase() })
            "duration" -> compareBy<Song>({ it.durationMs }, { it.title.lowercase() })
            "added" -> compareBy<Song>({ it.addedAt }, { it.title.lowercase() })
            else -> compareBy<Song> { it.title.lowercase() }
        }
        return list.sortedWith(by.dir(spec))
    }

    fun sortAlbums(list: List<Album>, spec: SortSpec): List<Album> {
        val by: Comparator<Album> = when (spec.key) {
            "artist" -> compareBy<Album>({ it.artist.lowercase() }, { it.name.lowercase() })
            "songs" -> compareBy<Album>({ it.songs.size }, { it.name.lowercase() })
            else -> compareBy<Album> { it.name.lowercase() }
        }
        return list.sortedWith(by.dir(spec))
    }

    fun sortArtists(list: List<Artist>, spec: SortSpec): List<Artist> {
        val by: Comparator<Artist> = when (spec.key) {
            "songs" -> compareBy<Artist>({ it.songs.size }, { it.name.lowercase() })
            else -> compareBy<Artist> { it.name.lowercase() }
        }
        return list.sortedWith(by.dir(spec))
    }

    fun sortPlaylists(list: List<Playlist>, spec: SortSpec): List<Playlist> {
        val by: Comparator<Playlist>? = when (spec.key) {
            "name" -> compareBy<Playlist> { it.name.lowercase() }
            "songs" -> compareBy<Playlist>({ it.songIds.size }, { it.name.lowercase() })
            else -> null // creation order is the stored order
        }
        return if (by == null) (if (spec.ascending) list else list.reversed()) else list.sortedWith(by.dir(spec))
    }

    /** First letter for the fast scroller bubble, or "#" for digits and symbols. */
    fun letterOf(text: String): String {
        val c = text.trim().firstOrNull() ?: return "#"
        return if (c.isLetter()) c.uppercaseChar().toString() else "#"
    }

    /** Bubble text for a song list sorted by [key]; null where a letter means nothing (duration, date). */
    fun songLabeler(key: String): ((Song) -> String?)? = when (key) {
        "title" -> labeler { it.title }
        "artist" -> labeler { it.artist }
        "album" -> labeler { it.album }
        else -> null
    }

    private fun labeler(text: (Song) -> String): (Song) -> String? = { s -> letterOf(text(s)) }
}
