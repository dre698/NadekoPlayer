@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.ui.components.ArtistAvatar
import com.dre698.nadeko.player.ui.components.FastScrollLazyColumn

/** The songs of one artist that share an album, like a section of PixelPlayer's artist page. */
private class AlbumSection(val key: String, val title: String, val year: Int, val songs: List<Song>)

/** Groups [songs] by album: newest year first, albums without a year after them, tracks in disc order. */
private fun albumSections(songs: List<Song>): List<AlbumSection> {
    val sections = songs
        .groupBy { it.albumId to it.album }
        .map { (id, list) ->
            AlbumSection(
                key = "${id.first}_${id.second}",
                title = id.second.ifBlank { "Unknown album" },
                year = list.maxOf { it.year },
                songs = list.sortedWith(compareBy<Song> { if (it.trackNo > 0) 0 else 1 }.thenBy { it.trackNo }.thenBy { it.title.lowercase() }),
            )
        }
    val (dated, undated) = sections.partition { it.year > 0 }
    return dated.sortedWith(compareByDescending<AlbumSection> { it.year }.thenBy { it.title.lowercase() }) +
        undated.sortedBy { it.title.lowercase() }
}

@Composable
fun ArtistDetailScreen(
    name: String,
    songs: List<Song>,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val sections = remember(songs) { albumSections(songs) }
    // Every song in the order the sections show them, so Play and Shuffle match what is on screen.
    val ordered = remember(sections) { sections.flatMap { it.songs } }
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
            ArtistAvatar(name, 72.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${songs.size} ${tr("songs")}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(shapes = ButtonDefaults.shapes(), onClick = { actions.onPlay(ordered, 0) }, enabled = ordered.isNotEmpty()) {
                Icon(Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text(tr("Play"))
            }
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { actions.onShuffle(ordered) }, enabled = ordered.isNotEmpty()) {
                Icon(Icons.Rounded.Shuffle, null)
                Spacer(Modifier.width(6.dp))
                Text(tr("Shuffle"))
            }
        }
        Spacer(Modifier.height(8.dp))
        FastScrollLazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            bottomInset = bottomPadding,
        ) {
            sections.forEachIndexed { sectionIndex, section ->
                val expanded = collapsed[section.key] != true
                item(key = "h_${section.key}", contentType = "album_header") {
                    AlbumHeader(
                        section = section,
                        expanded = expanded,
                        onToggle = { collapsed[section.key] = expanded },
                        onPlay = { actions.onPlay(section.songs, 0) },
                        modifier = Modifier.padding(top = if (sectionIndex == 0) 0.dp else 14.dp),
                    )
                }
                if (expanded) {
                    itemsIndexed(section.songs, key = { i, s -> "s_${section.key}_${s.id}_$i" }, contentType = { _, _ -> "album_song" }) { i, song ->
                        // The first row joins the header above it, the last one closes the group.
                        val last = i == section.songs.lastIndex
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentId,
                            isPlaying = isPlaying,
                            actions = actions,
                            onClick = { actions.onPlay(section.songs, i) },
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = if (last) 24.dp else 6.dp, bottomEnd = if (last) 24.dp else 6.dp),
                            showArt = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumHeader(
    section: AlbumSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(260), label = "album expand")
    val count = section.songs.size
    val subtitle = buildString {
        if (section.year > 0) append("${section.year} • ")
        append("$count ${tr(if (count == 1) "song" else "songs")}")
    }
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = if (expanded) 6.dp else 24.dp, bottomEnd = if (expanded) 6.dp else 24.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onToggle)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongArt(section.songs.firstOrNull(), Modifier.size(52.dp), RoundedCornerShape(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tr(section.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FilledTonalIconButton(
            shapes = IconButtonDefaults.shapes(),
            onClick = onPlay,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
        ) { Icon(Icons.Rounded.PlayArrow, "${tr("Play")} ${section.title}") }
        Icon(
            Icons.Rounded.ExpandMore,
            tr(if (expanded) "Collapse" else "Expand"),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}
