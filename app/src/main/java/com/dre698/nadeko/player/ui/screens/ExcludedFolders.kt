package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Surface
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

    val hidden = folders.filter { (path, _) -> excluded.any { isInside(path, it) } }
    val hiddenSongs = hidden.sumOf { it.second }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
                Spacer(Modifier.width(12.dp))
                Text(tr("Excluded folders"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FolderOff, null, Modifier.size(32.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            if (hidden.isEmpty()) tr("All folders are shown") else "${hidden.size} ${tr("folders hidden")}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (hidden.isEmpty()) tr("Tap a folder to hide it from the library") else "$hiddenSongs ${tr("songs hidden")}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        if (folders.isEmpty()) {
            item {
                Text(
                    tr("No folders with songs"),
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(folders, key = { _, it -> it.first }) { i, (path, count) ->
            val own = path in excluded
            val byParent = excluded.any { it != path && isInside(path, it) }
            val off = own || byParent
            fun toggle() = app.settings.excludedFolders.set(if (own) excluded - path else excluded + path)
            val top = if (i == 0) 24.dp else 6.dp
            val bottom = if (i == folders.lastIndex) 24.dp else 6.dp
            val scheme = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                color = scheme.surfaceContainer,
            ) {
                Row(
                    Modifier.clickable(enabled = !byParent) { toggle() }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).background(if (off) scheme.surfaceContainerHighest else scheme.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (off) Icons.Rounded.FolderOff else Icons.Rounded.Folder,
                            null,
                            tint = if (off) scheme.onSurfaceVariant else scheme.onSecondaryContainer,
                        )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp).alpha(if (off) 0.55f else 1f)) {
                        Text(path.substringAfterLast('/'), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            path.removePrefix("/storage/emulated/0/"),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                        Text(
                            if (byParent) tr("Hidden with parent folder") else "$count ${tr("songs")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary,
                        )
                    }
                    FilledTonalIconToggleButton(checked = off, onCheckedChange = { toggle() }, enabled = !byParent) {
                        Icon(
                            if (off) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            tr(if (off) "Show folder" else "Hide folder"),
                        )
                    }
                }
            }
        }
    }
}
