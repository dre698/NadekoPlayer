package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import com.dre698.nadeko.player.data.folderOf
import com.dre698.nadeko.player.data.isInside
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko

/** Every folder that holds audio, with a switch to hide it (and its subfolders) from the library. */
@Composable
fun ExcludedFoldersScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val app = LocalContext.current.nadeko
    val songs by app.repo.scanned.collectAsStateWithLifecycle()
    val excluded by app.settings.excludedFolders.flow.collectAsStateWithLifecycle()
    // Excluded folders stay listed even when they no longer hold songs, so they can be turned back on.
    val folders = remember(songs, excluded) {
        val counts = songs.mapNotNull { folderOf(it.path) }.groupingBy { it }.eachCount()
        (counts.keys + excluded).sortedBy { it.lowercase() }.map { it to (counts[it] ?: 0) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPadding)) {
        item {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
                Text(tr("Excluded folders"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                tr("Songs in a switched-on folder and its subfolders are hidden"),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(folders, key = { it.first }) { (path, count) ->
            val own = path in excluded
            val byParent = excluded.any { it != path && isInside(path, it) }
            fun toggle() = app.settings.excludedFolders.set(if (own) excluded - path else excluded + path)
            Row(
                Modifier.fillMaxWidth().clickable(enabled = !byParent) { toggle() }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(path.substringAfterLast('/'), fontWeight = FontWeight.SemiBold)
                    Text(
                        "${path.removePrefix("/storage/emulated/0/")} · $count ${tr("songs")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = own || byParent, enabled = !byParent, onCheckedChange = { toggle() })
            }
        }
    }
}
