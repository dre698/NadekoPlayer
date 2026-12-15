package com.dre698.nadeko.player.data

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

object ArtCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val misses: MutableSet<String> = Collections.synchronizedSet(HashSet())

    private fun key(song: Song, px: Int) = "${song.id}:$px"

    fun peek(song: Song, px: Int): Bitmap? = cache.get(key(song, px))

    suspend fun load(context: Context, song: Song, px: Int): Bitmap? = withContext(Dispatchers.IO) {
        val k = key(song, px)
        cache.get(k)?.let { return@withContext it }
        if (k in misses) return@withContext null
        try {
            val bmp = context.contentResolver.loadThumbnail(song.uri, Size(px, px), null)
            cache.put(k, bmp)
            bmp
        } catch (e: Exception) {
            misses.add(k)
            null
        }
    }
}

@Composable
fun rememberSongArt(song: Song?, px: Int): State<ImageBitmap?> {
    val context = LocalContext.current.applicationContext
    return produceState<ImageBitmap?>(
        initialValue = song?.let { ArtCache.peek(it, px) }?.asImageBitmap(),
        song?.id,
        px,
    ) {
        value = if (song == null) null else ArtCache.load(context, song, px)?.asImageBitmap()
    }
}
