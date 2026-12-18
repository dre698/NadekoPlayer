@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.yt.HomeItem
import com.dre698.nadeko.player.yt.YtEntity
import com.dre698.nadeko.player.yt.YtKind
import com.dre698.nadeko.player.yt.YtRef

/** The pieces of the YouTube pages (search, artist, album) that more than one of them draws. */

/** Round photo with the name under it, for artists in a row of cards. */
@Composable
internal fun ArtistCard(name: String, subtitle: String, thumb: String?, onClick: () -> Unit) {
    Column(
        Modifier.width(120.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UrlArt(thumb, name, Modifier.size(104.dp), CircleShape)
        Text(
            name,
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A card for an album, artist or playlist hit. */
@Composable
internal fun EntityCard(item: YtEntity, onOpen: (YtRef) -> Unit) {
    val ref = YtRef(item.kind, item.id, item.title)
    if (item.kind == YtKind.ARTIST) ArtistCard(item.title, item.subtitle, item.thumb) { onOpen(ref) }
    else MediaCard(item.title, item.subtitle, { UrlArt(item.thumb, item.title, it) }) { onOpen(ref) }
}

/** A card of a home or artist-page shelf: a track plays, anything else opens its page. */
@Composable
internal fun HomeItemCard(entry: HomeItem, onPlay: (Song) -> Unit, onOpen: (YtRef) -> Unit) {
    when (entry) {
        is HomeItem.Track -> {
            val song = entry.song
            MediaCard(song.title, song.artist, { UrlArt(song.artUrl, song.title, it) }) { onPlay(song) }
        }
        is HomeItem.Collection -> EntityCard(YtEntity(entry.kind, entry.id, entry.title, entry.subtitle, entry.thumb), onOpen)
    }
}

/** Row for an album, artist or playlist in a list: cover (round for artists), title and the line under it. */
@Composable
internal fun EntityRow(item: YtEntity, shape: Shape, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(shape)
            .background(scheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UrlArt(
            item.thumb, item.title, Modifier.size(52.dp),
            if (item.kind == YtKind.ARTIST) CircleShape else RoundedCornerShape(16.dp), px = 192,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
    }
}

/** Section title with an optional button on the right, like "See all". */
@Composable
internal fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (action != null) TextButton(shapes = ButtonDefaults.shapes(), onClick = onAction) { Text(action) }
    }
}
