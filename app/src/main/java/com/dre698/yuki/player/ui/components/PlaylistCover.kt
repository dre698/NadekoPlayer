package com.dre698.yuki.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.ui.screens.SongArt
import kotlin.math.floor
import kotlin.math.sqrt

@Composable
private fun CoverDot(song: Song, modifier: Modifier = Modifier) = SongArt(song, modifier, CircleShape, px = 128)

/**
 * The cover of a playlist, after PixelPlayer's: the covers of its first songs as circles (one, two stacked, three in a
 * triangle, four in a square). The favorites list and an empty playlist keep an icon tile.
 */
@Composable
fun PlaylistCover(songs: List<Song>, favorite: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shown = songs.take(4)
    if (favorite || shown.isEmpty()) {
        Box(
            modifier.clip(RoundedCornerShape(16.dp)).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.MusicNote, null, tint = scheme.onPrimaryContainer)
        }
        return
    }
    Box(modifier.aspectRatio(1f)) {
        when (shown.size) {
            1 -> CoverDot(shown[0], Modifier.fillMaxSize())
            2 -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                shown.forEach { CoverDot(it, Modifier.weight(1f).aspectRatio(1f)) }
            }
            3 -> Layout(
                content = { shown.forEach { CoverDot(it) } },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val separation = 2.dp.toPx()
                val itemSize = floor(constraints.maxWidth * 2f / (2f + sqrt(3f)) - separation).toInt()
                val placeables = measurables.map {
                    it.measure(constraints.copy(minWidth = itemSize, maxWidth = itemSize, minHeight = itemSize, maxHeight = itemSize))
                }
                // The centres form a triangle: one on top, two below.
                val side = itemSize + separation
                val height = side * sqrt(3f) / 2f
                val width = side + itemSize
                val offsetX = ((constraints.maxWidth - width) / 2f).toInt()
                val offsetY = ((constraints.maxHeight - (height + itemSize)) / 2f).toInt()
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeables[0].placeRelative((offsetX + (width - itemSize) / 2f).toInt(), offsetY)
                    placeables[1].placeRelative(offsetX, (offsetY + height).toInt())
                    placeables[2].placeRelative((offsetX + side).toInt(), (offsetY + height).toInt())
                }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shown.chunked(2).forEach { pair ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        pair.forEach { CoverDot(it, Modifier.weight(1f).aspectRatio(1f)) }
                    }
                }
            }
        }
    }
}
