@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.yuki.player.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.i18n.tr

/** The songs picked in a list, in the order they were picked. */
@Stable
class SongSelection {
    private val order = mutableStateListOf<Long>()

    val count: Int get() = order.size
    val active: Boolean get() = order.isNotEmpty()

    fun isSelected(id: Long): Boolean = id in order

    /** 1-based place in the order the songs were picked, or 0 when the song is not picked. */
    fun position(id: Long): Int = order.indexOf(id) + 1

    fun toggle(id: Long) {
        if (!order.remove(id)) order.add(id)
    }

    fun selectAll(songs: List<Song>) {
        songs.forEach { if (it.id !in order) order.add(it.id) }
    }

    fun clear() = order.clear()

    /** The picked songs found in [all], in the order they were picked. */
    fun songs(all: List<Song>): List<Song> {
        val byId = all.associateBy { it.id }
        return order.mapNotNull { byId[it] }
    }
}

@Composable
fun rememberSongSelection(): SongSelection = remember { SongSelection() }

/** Replaces the header of a list while songs are picked: the count, select all, and what to do with them. */
@Composable
fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onEnqueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val playSource = remember { MutableInteractionSource() }
    val nextSource = remember { MutableInteractionSource() }
    val queueSource = remember { MutableInteractionSource() }
    val playlistSource = remember { MutableInteractionSource() }
    val play = rememberPress(playSource)
    val next = rememberPress(nextSource)
    val queue = rememberPress(queueSource)
    val playlist = rememberPress(playlistSource)
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onClose) { Icon(Icons.Rounded.Close, tr("Close")) }
            Text(
                "$count ${tr("selected")}",
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = onSelectAll) {
                Icon(Icons.Rounded.SelectAll, tr("Select all"))
            }
        }
        Spacer(Modifier.height(8.dp))
        // The same pills as the song sheet: the one under the finger grows and its neighbour gives way.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                Modifier.weight((0.5f + 0.08f * play - 0.08f * next).coerceAtLeast(0.1f)),
                scheme.primary, scheme.onPrimary,
                Icons.Rounded.PlayArrow, tr("Play"), playSource, onPlay,
            )
            PillButton(
                Modifier.weight((0.5f + 0.08f * next - 0.08f * play).coerceAtLeast(0.1f)),
                scheme.tertiary, scheme.onTertiary,
                Icons.Rounded.SkipNext, tr("Next"), nextSource, onPlayNext,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                Modifier.weight((0.5f + 0.08f * queue - 0.08f * playlist).coerceAtLeast(0.1f)),
                scheme.tertiaryContainer, scheme.onTertiaryContainer,
                Icons.AutoMirrored.Rounded.QueueMusic, tr("Queue"), queueSource, onEnqueue,
            )
            PillButton(
                Modifier.weight((0.5f + 0.08f * playlist - 0.08f * queue).coerceAtLeast(0.1f)),
                scheme.secondaryContainer, scheme.onSecondaryContainer,
                Icons.AutoMirrored.Rounded.PlaylistAdd, tr("Playlist"), playlistSource, onAddToPlaylist,
            )
        }
    }
}
