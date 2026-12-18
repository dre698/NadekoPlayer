@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.yt.YtAllResults
import com.dre698.nadeko.player.yt.YtEntity
import com.dre698.nadeko.player.yt.YtFilter
import com.dre698.nadeko.player.yt.YtKind
import com.dre698.nadeko.player.yt.YtRef
import com.dre698.nadeko.player.yt.YtResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Filtered tabs keep loading pages as the list is scrolled, up to this many (about 20 rows each). */
private const val MAX_PAGES = 10

/** What the search box offers before a search: recent searches while it is empty, suggestions while typing. */
@Composable
internal fun YtSuggestions(
    query: String,
    onSearch: (String) -> Unit,
    onFill: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val yt = LocalContext.current.nadeko.yt
    val history by yt.history.items.collectAsStateWithLifecycle()
    val typed = query.trim()
    // Keeps the last list on screen while the next one loads, so it doesn't flicker on every key.
    val suggestions by produceState(emptyList<String>(), typed) {
        if (typed.isEmpty()) {
            value = emptyList()
        } else {
            delay(250)
            value = runCatching { yt.suggestions(typed) }.getOrDefault(emptyList())
        }
    }
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        if (typed.isEmpty()) {
            if (history.isNotEmpty()) {
                item(key = "h-title") { SectionHeader(tr("Recent searches"), tr("Clear")) { yt.history.clear() } }
                items(history, key = { "h-$it" }) { q ->
                    QueryRow(Icons.Rounded.History, q, onClick = { onSearch(q) }) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { yt.history.remove(q) }) {
                            Icon(Icons.Rounded.Close, tr("Remove"))
                        }
                    }
                }
            }
        } else {
            items(suggestions, key = { "s-$it" }) { q ->
                QueryRow(Icons.Rounded.Search, q, onClick = { onSearch(q) }) {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onFill(q) }) {
                        Icon(Icons.Rounded.NorthWest, tr("Use this search"))
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryRow(icon: ImageVector, text: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

/** The result page of one search: a chip per kind, then the All overview or that kind's endless list. */
@Composable
internal fun YtSearchResults(
    query: String,
    filter: YtFilter,
    onFilter: (YtFilter) -> Unit,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    bottomPadding: Dp,
    onPlaySong: (Song) -> Unit,
    onOpen: (YtRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(YtFilter.values().toList()) { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilter(f) },
                    label = { Text(tr(f.label)) },
                    shape = RoundedCornerShape(50),
                )
            }
        }
        if (filter == YtFilter.ALL) {
            AllResults(query, onFilter, currentId, isPlaying, actions, bottomPadding, onPlaySong, onOpen)
        } else {
            PagedResults(query, filter, currentId, isPlaying, actions, bottomPadding, onPlaySong, onOpen)
        }
    }
}

@Composable
private fun AllResults(
    query: String,
    onFilter: (YtFilter) -> Unit,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    bottomPadding: Dp,
    onPlaySong: (Song) -> Unit,
    onOpen: (YtRef) -> Unit,
) {
    val yt = LocalContext.current.nadeko.yt
    var reload by remember { mutableIntStateOf(0) }
    val result by produceState<Result<YtAllResults>?>(null, query, reload) {
        val cached = yt.cachedAll(query)
        if (cached != null) {
            value = Result.success(cached)
            return@produceState
        }
        value = null
        value = runCatching { yt.searchAll(query) }
    }
    val r = result
    when {
        r == null -> Centered { LoadingIndicator() }
        r.isFailure -> RetryMessage(tr("Search failed. Check your connection.")) { reload++ }
        else -> {
            val all = r.getOrThrow()
            if (all.isEmpty) {
                Centered { Text(tr("No results.")) }
                return
            }
            val songs = all.songs.take(6)
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = bottomPadding)) {
                all.top?.let { top -> item(key = "top") { TopResult(top, onPlaySong, onOpen) } }
                if (songs.isNotEmpty()) {
                    item(key = "h-songs") { SectionHeader(tr("Songs"), tr("See all")) { onFilter(YtFilter.SONGS) } }
                    itemsIndexed(songs, key = { _, s -> "song-${s.id}" }) { i, s ->
                        SongRow(s, s.id == currentId, isPlaying, actions, onClick = { onPlaySong(s) }, shape = groupShape(i, songs.size))
                    }
                }
                entityShelf("artists", tr("Artists"), all.artists, YtFilter.ARTISTS, onFilter, onOpen)
                entityShelf("albums", tr("Albums"), all.albums, YtFilter.ALBUMS, onFilter, onOpen)
                entityShelf("playlists", tr("Playlists"), all.playlists, YtFilter.PLAYLISTS, onFilter, onOpen)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.entityShelf(
    key: String,
    title: String,
    list: List<YtEntity>,
    target: YtFilter,
    onFilter: (YtFilter) -> Unit,
    onOpen: (YtRef) -> Unit,
) {
    if (list.isEmpty()) return
    item(key = "h-$key") { SectionHeader(title, tr("See all")) { onFilter(target) } }
    item(key = key) {
        Spacer(Modifier.size(8.dp))
        CardRow(list.take(12), rows = 1) { EntityCard(it, onOpen) }
    }
}

/** The promoted result: one big card for whatever YouTube Music thinks was meant. */
@Composable
private fun TopResult(top: YtResult, onPlaySong: (Song) -> Unit, onOpen: (YtRef) -> Unit) {
    val title = when (top) {
        is YtResult.Track -> top.song.title
        is YtResult.Entity -> top.item.title
    }
    val subtitle = when (top) {
        is YtResult.Track -> top.song.artists.joinToString(", ")
        is YtResult.Entity -> top.item.subtitle
    }
    val thumb = when (top) {
        is YtResult.Track -> top.song.artUrl
        is YtResult.Entity -> top.item.thumb
    }
    val round = top is YtResult.Entity && top.item.kind == YtKind.ARTIST
    Surface(
        onClick = {
            when (top) {
                is YtResult.Track -> onPlaySong(top.song)
                is YtResult.Entity -> onOpen(YtRef(top.item.kind, top.item.id, top.item.title))
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            UrlArt(thumb, title, Modifier.size(96.dp), if (round) CircleShape else RoundedCornerShape(24.dp), px = 384)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Top result"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (top is YtResult.Track) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.PlayArrow, tr("Play"), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** One kind of result as a single list that keeps loading pages while it is scrolled. */
@Composable
private fun PagedResults(
    query: String,
    filter: YtFilter,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    bottomPadding: Dp,
    onPlaySong: (Song) -> Unit,
    onOpen: (YtRef) -> Unit,
) {
    val yt = LocalContext.current.nadeko.yt
    var reload by remember { mutableIntStateOf(0) }
    var rows by remember(query, filter, reload) { mutableStateOf<List<YtResult>?>(null) }
    var token by remember(query, filter, reload) { mutableStateOf<String?>(null) }
    var pages by remember(query, filter, reload) { mutableIntStateOf(1) }
    var failed by remember(query, filter, reload) { mutableStateOf(false) }

    LaunchedEffect(query, filter, reload) {
        val page = yt.cachedPage(query, filter) ?: try {
            yt.search(query, filter)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
            return@LaunchedEffect
        }
        rows = page.rows
        token = page.continuation
    }

    val list = rows
    when {
        failed -> RetryMessage(tr("Search failed. Check your connection.")) { reload++ }
        list == null -> Centered { LoadingIndicator() }
        list.isEmpty() -> Centered { Text(tr("No results.")) }
        else -> LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)) {
            itemsIndexed(list, key = { _, r -> r.key }) { i, r ->
                val shape = groupShape(i, list.size)
                when (r) {
                    is YtResult.Track -> {
                        val s = r.song
                        SongRow(s, s.id == currentId, isPlaying, actions, onClick = { onPlaySong(s) }, shape = shape)
                    }
                    is YtResult.Entity -> EntityRow(r.item, shape) { onOpen(YtRef(r.item.kind, r.item.id, r.item.title)) }
                }
            }
            val next = token
            if (next != null && pages < MAX_PAGES) {
                item(key = "more") {
                    LaunchedEffect(next) {
                        try {
                            val more = yt.searchMore(next)
                            val known = list.map { it.key }.toHashSet()
                            val fresh = more.rows.filter { it.key !in known }
                            rows = list + fresh
                            pages++
                            // A page that adds nothing, or hands back the same token, ends the list.
                            token = if (fresh.isEmpty() || more.continuation == next) null else more.continuation
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            token = null
                        }
                    }
                    Centered { LoadingIndicator() }
                }
            }
        }
    }
}

@Composable
internal fun RetryMessage(text: String, onRetry: () -> Unit) {
    Centered {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text)
            Spacer(Modifier.size(12.dp))
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onRetry) { Text(tr("Retry")) }
        }
    }
}
