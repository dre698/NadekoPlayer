package com.dre698.yuki.player.data

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Reads and writes the tags inside the audio file itself, then tells the media library about it. */
class TagEditor(private val context: Context) {

    data class Tags(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val albumArtist: String = "",
        val genre: String = "",
        val year: String = "",
        val track: String = "",
        val disc: String = "",
    )

    sealed interface CoverChange {
        data object Keep : CoverChange
        data object Remove : CoverChange
        class Set(val bytes: ByteArray, val mime: String) : CoverChange
    }

    sealed interface SaveResult {
        data object Done : SaveResult
        /** The system has to ask the person first; launch [sender] and call [write] again when they agree. */
        class NeedsPermission(val sender: IntentSender) : SaveResult
        class Failed(val message: String) : SaveResult
    }

    /** The tags as they are in the file now, or null when the file can't be read. */
    suspend fun read(song: Song): Tags? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(song.uri, "r")?.use { fd ->
                val map = TagLib.getMetadata(fd.dup().detachFd(), readPictures = false)?.propertyMap ?: return@use null
                fun first(key: String) = map[key]?.firstOrNull().orEmpty()
                Tags(
                    title = first("TITLE"),
                    artist = first("ARTIST"),
                    album = first("ALBUM"),
                    albumArtist = first("ALBUMARTIST"),
                    genre = first("GENRE"),
                    year = first("DATE"),
                    track = first("TRACKNUMBER"),
                    disc = first("DISCNUMBER"),
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun write(song: Song, tags: Tags, cover: CoverChange): SaveResult = withContext(Dispatchers.IO) {
        if (tags.title.isBlank()) return@withContext SaveResult.Failed("The title can't be empty")
        val fd = try {
            context.contentResolver.openFileDescriptor(song.uri, "rw")
        } catch (e: SecurityException) {
            return@withContext permissionRequest(song.uri, e)
        } catch (e: Exception) {
            return@withContext SaveResult.Failed(e.message ?: "Couldn't open the file")
        } ?: return@withContext SaveResult.Failed("Couldn't open the file")

        try {
            fd.use {
                val existing = TagLib.getMetadata(it.dup().detachFd(), readPictures = false)
                val map = HashMap<String, Array<String>>(existing?.propertyMap ?: emptyMap())
                fun put(key: String, value: String) {
                    val v = value.trim()
                    if (v.isEmpty()) map.remove(key) else map[key] = arrayOf(v)
                }
                put("TITLE", tags.title)
                put("ARTIST", tags.artist)
                put("ALBUM", tags.album)
                put("ALBUMARTIST", tags.albumArtist)
                put("GENRE", tags.genre)
                put("DATE", tags.year)
                put("TRACKNUMBER", tags.track)
                put("DISCNUMBER", tags.disc)
                if (!TagLib.savePropertyMap(it.dup().detachFd(), map)) {
                    return@withContext SaveResult.Failed("This file's format can't be edited")
                }
                when (cover) {
                    CoverChange.Keep -> Unit
                    CoverChange.Remove -> TagLib.savePictures(it.dup().detachFd(), emptyArray())
                    is CoverChange.Set -> TagLib.savePictures(
                        it.dup().detachFd(),
                        arrayOf(Picture(data = cover.bytes, description = "Front Cover", pictureType = "Front Cover", mimeType = cover.mime)),
                    )
                }
            }
        } catch (e: SecurityException) {
            return@withContext permissionRequest(song.uri, e)
        } catch (e: Exception) {
            return@withContext SaveResult.Failed(e.message ?: "Couldn't write the tags")
        }

        // Show the new values right away, then let the scanner re-read the file.
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TITLE, tags.title.trim())
                if (tags.artist.isNotBlank()) put(MediaStore.Audio.Media.ARTIST, tags.artist.trim())
                if (tags.album.isNotBlank()) put(MediaStore.Audio.Media.ALBUM, tags.album.trim())
            }
            context.contentResolver.update(song.uri, values, null, null)
        }
        rescan(song.path)
        if (cover != CoverChange.Keep) ArtCache.invalidate(context, song)
        SaveResult.Done
    }

    private fun permissionRequest(uri: Uri, e: SecurityException): SaveResult = when {
        Build.VERSION.SDK_INT >= 30 ->
            SaveResult.NeedsPermission(MediaStore.createWriteRequest(context.contentResolver, listOf(uri)).intentSender)
        Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException ->
            SaveResult.NeedsPermission(e.userAction.actionIntent.intentSender)
        else -> SaveResult.Failed("Allow storage access to edit tags")
    }

    private suspend fun rescan(path: String?) {
        if (path == null) return
        withTimeoutOrNull(5000) {
            suspendCancellableCoroutine { cont ->
                MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, _ -> if (cont.isActive) cont.resume(Unit) }
            }
        }
    }
}
