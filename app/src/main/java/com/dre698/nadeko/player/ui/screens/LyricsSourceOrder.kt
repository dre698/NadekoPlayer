@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LowPriority
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.lyrics.LyricsSourceCatalog
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.ui.components.CollapsingPage

/**
 * Lets the user pick which lyrics source is tried first: the local sidecar file and every online
 * provider the app ships with (see [LyricsSourceCatalog]), reordered with the up/down buttons.
 * Resolution stops at the first source in this order that actually has lyrics for the song.
 */
@Composable
fun LyricsSourceOrderScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val app = LocalContext.current.nadeko
    val saved by app.settings.lyricsSourceOrder.flow.collectAsStateWithLifecycle()
    val order = remember(saved) { LyricsSourceCatalog.normalize(saved) }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in order.indices) return
        val next = order.toMutableList()
        next[index] = order[target]
        next[target] = order[index]
        app.settings.lyricsSourceOrder.set(next)
    }

    CollapsingPage(tr("Lyrics source priority"), onBack) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LowPriority, null, Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(tr("Try in this order"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            tr("The first source with lyrics for a song is the one that's used"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        itemsIndexed(order, key = { _, id -> id }) { i, id ->
            val entry = LyricsSourceCatalog.entry(id) ?: return@itemsIndexed
            val top = if (i == 0) 24.dp else 6.dp
            val bottom = if (i == order.lastIndex) 24.dp else 6.dp
            val scheme = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                color = scheme.surfaceContainer,
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(32.dp).background(scheme.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${i + 1}",
                            color = scheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(tr(entry.label), fontWeight = FontWeight.SemiBold)
                        Text(tr(entry.subtitle), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    FilledTonalIconButton(onClick = { move(i, -1) }, enabled = i > 0, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.KeyboardArrowUp, tr("Move up"))
                    }
                    Spacer(Modifier.width(6.dp))
                    FilledTonalIconButton(onClick = { move(i, 1) }, enabled = i < order.lastIndex, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.KeyboardArrowDown, tr("Move down"))
                    }
                }
            }
        }
    }
    }
}
