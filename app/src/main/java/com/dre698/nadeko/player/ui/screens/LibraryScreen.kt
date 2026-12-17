@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.dre698.nadeko.player.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val libraryTabs = listOf("Songs", "Albums", "Artists", "Playlists")

/**
 * Everything stored on the device: a title with the settings button, a chip per list and a rounded panel that
 * swipes between them. [pages] follow the order of [libraryTabs].
 */
@Composable
fun LibraryScreen(
    initialTab: Int,
    onTabChange: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    pages: List<@Composable () -> Unit>,
) {
    val pager = rememberPagerState(initialPage = initialTab.coerceIn(0, pages.lastIndex)) { pages.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { onTabChange(it) } }
    // Only the open page is built while the screen slides in, so the first frames stay light. The other pages
    // follow one at a time afterwards and then stay composed to keep their scroll positions.
    var keepAlive by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(600)
        for (n in 1..pages.lastIndex) {
            keepAlive = n
            delay(150)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(tr("Library"), Modifier.weight(1f))
            FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Settings, tr("Settings"))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            libraryTabs.forEachIndexed { index, name ->
                FilterChip(
                    selected = pager.currentPage == index,
                    onClick = { scope.launch { pager.animateScrollToPage(index) } },
                    label = { Text(tr(name).uppercase(), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) },
                    shape = RoundedCornerShape(50),
                )
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = keepAlive) { page ->
                pages[page]()
            }
        }
    }
}
