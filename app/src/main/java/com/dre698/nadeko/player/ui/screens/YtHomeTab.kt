@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import com.dre698.nadeko.player.ui.components.LocalBackBlocked
import com.dre698.nadeko.player.ui.components.predictiveShrink
import com.dre698.nadeko.player.ui.components.rememberBackProgress
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import com.dre698.nadeko.player.ui.components.ExpressiveMenuItem
import com.dre698.nadeko.player.ui.components.ExpressiveMenu
import android.webkit.CookieManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.data.rememberUrlImage
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.yt.HomeFeed
import com.dre698.nadeko.player.yt.HomeItem
import com.dre698.nadeko.player.yt.YtPlaylist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Calendar

private const val MAX_HOME_SECTIONS = 30

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YtTab(
    bottomPadding: Dp,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    onOpenPlaylist: (id: String, title: String) -> Unit,
) {
    val app = LocalContext.current.nadeko
    val yt = app.yt
    val loggedIn by yt.auth.loggedIn.collectAsStateWithLifecycle()
    val plays by app.history.plays.collectAsStateWithLifecycle()
    val streak by app.history.streak.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showLogin by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var chip by rememberSaveable { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    if (showLogin) {
        YtLoginScreen(onDone = { showLogin = false; yt.clearHome(); reload++ })
        return
    }

    var feed by remember { mutableStateOf<HomeFeed?>(null) }
    var feedError by remember { mutableStateOf<String?>(null) }
    var chips by remember { mutableStateOf(yt.cachedHome(null)?.chips.orEmpty()) }
    LaunchedEffect(chip, loggedIn, reload) {
        feedError = null
        feed = yt.cachedHome(chip)
        if (feed == null) {
            try {
                feed = yt.home(chip)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feedError = e.message.orEmpty()
            }
        }
        feed?.chips?.takeIf { it.isNotEmpty() }?.let { chips = it }
    }

    val playlists by produceState(emptyList<YtPlaylist>(), loggedIn, reload) {
        value = if (loggedIn) runCatching { yt.playlists() }.getOrDefault(emptyList()) else emptyList()
    }

    // History holds ids only. Look up YouTube songs alone so local files stay out of this tab.
    val byId = remember(plays) { yt.remote.all().associateBy { it.id } }
    val recent = remember(byId, plays) { plays.mapNotNull { byId[it.id] } }
    val goTos = remember(byId, plays) {
        plays.filter { it.count > 1 }.sortedByDescending { it.count }.mapNotNull { byId[it.id] }.take(9)
    }

    /** A YouTube song starts its radio; a local file plays within the list it was picked from. */
    fun play(song: Song, from: List<Song>) {
        val video = song.videoId
        if (video == null) {
            actions.onPlay(from, from.indexOf(song).coerceAtLeast(0))
            return
        }
        actions.onPlay(listOf(song), 0)
        // App scope: leaving the tab must not cancel the radio.
        app.scope.launch {
            runCatching { yt.radio(video) }.onSuccess { app.controller.appendRadio(song, it) }
        }
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) {
            results = null
            return
        }
        scope.launch {
            searching = true
            searchError = false
            runCatching { yt.search(q) }.onSuccess { results = it }.onFailure { searchError = true }
            searching = false
        }
    }

    fun closeSearch() {
        searchOpen = false
        query = ""
        results = null
        searchError = false
    }
    val searchBack = rememberBackProgress(searchOpen && !LocalBackBlocked.current) { closeSearch() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
            val greeting = when (hour) {
                in 4..10 -> "Good morning"
                in 11..17 -> "Good afternoon"
                else -> "Good evening"
            }
            ScreenTitle(tr(greeting), Modifier.weight(1f))
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { if (searchOpen) closeSearch() else searchOpen = true }) {
                Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, tr("Search"))
            }
            Box {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { menu = true }) { Icon(Icons.Rounded.AccountCircle, tr("Account")) }
                ExpressiveMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    ExpressiveMenuItem(
                        text = { Text(tr("Refresh")) },
                        onClick = { menu = false; yt.clearHome(); reload++ },
                    )
                    ExpressiveMenuItem(
                        text = { Text(tr(if (loggedIn) "Sign out" else "Sign in with Google")) },
                        onClick = {
                            menu = false
                            if (loggedIn) {
                                yt.clearHome()
                                chip = null
                                chips = emptyList()
                                yt.auth.clear()
                                CookieManager.getInstance().removeAllCookies(null)
                            } else {
                                showLogin = true
                            }
                        },
                    )
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; if (it.isEmpty()) results = null },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).predictiveShrink(searchBack),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text(tr("Search songs")) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
            )
        }

        val found = results
        when {
            searching -> Centered { LoadingIndicator() }
            searchError -> Centered { Text(tr("Search failed. Check your connection.")) }
            found != null -> {
                if (found.isEmpty()) Centered { Text(tr("No results.")) }
                else SongList(found, currentId, isPlaying, actions, bottomPadding, Modifier.weight(1f))
            }
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = bottomPadding)) {
                val current = feed
                val tracks = current?.sections?.firstNotNullOfOrNull { s ->
                    s.items.filterIsInstance<HomeItem.Track>().map { it.song }.takeIf { it.size >= 2 }
                }.orEmpty()
                // A mood chip shows only its own feed.
                if (chip == null) {
                    val quick = recent.ifEmpty { tracks }.take(6)
                    if (quick.isNotEmpty()) item(key = "quick") { QuickGrid(quick) { play(it, quick) } }
                    if (streak > 0) item(key = "streak") { StreakCard(streak) }
                }
                if (chips.isNotEmpty()) item(key = "chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(chips) { c ->
                            FilterChip(
                                selected = chip == c.params,
                                onClick = { chip = if (chip == c.params) null else c.params },
                                label = { Text(c.title) },
                                shape = RoundedCornerShape(50),
                            )
                        }
                    }
                }
                if (chip == null) {
                    val more = recent.drop(6).take(20)
                    if (more.isNotEmpty()) {
                        item(key = "keep-title") { SectionTitle(tr("Keep going")) }
                        item(key = "keep") {
                            CardRow(more, rows = 2) { song ->
                                MediaCard(song.title, song.artist, { SongArt(song, it, RoundedCornerShape(16.dp), 384) }) { play(song, more) }
                            }
                        }
                    }
                    if (goTos.size >= 3) {
                        item(key = "gotos-title") { SectionTitle(tr("Your go-tos")) }
                        item(key = "gotos") { GoToGrid(goTos) { play(it, goTos) } }
                    }
                    if (playlists.isNotEmpty()) {
                        item(key = "playlists-title") { SectionTitle(tr("Your playlists")) }
                        item(key = "playlists") {
                            CardRow(playlists, rows = 1) { p ->
                                MediaCard(p.title, p.subtitle, { UrlArt(p.thumb, p.title, it) }) { onOpenPlaylist(p.id, p.title) }
                            }
                        }
                    }
                }
                when {
                    feedError != null -> item(key = "error") {
                        Centered {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("Couldn't load recommendations.") + "\n$feedError")
                                Spacer(Modifier.size(12.dp))
                                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { reload++ }) { Text(tr("Retry")) }
                            }
                        }
                    }
                    current == null -> item(key = "loading") { Centered { LoadingIndicator() } }
                    else -> {
                        current.sections.forEachIndexed { i, section ->
                            item(key = "t$i") { SectionTitle(section.title) }
                            item(key = "s$i") {
                                val songs = section.items.filterIsInstance<HomeItem.Track>().map { it.song }
                                CardRow(section.items, rows = if (songs.size >= 8) 2 else 1) { entry ->
                                    when (entry) {
                                        is HomeItem.Track -> {
                                            val song = entry.song
                                            MediaCard(song.title, song.artist, { UrlArt(song.artUrl, song.title, it) }) { play(song, songs) }
                                        }
                                        is HomeItem.Collection ->
                                            MediaCard(entry.title, entry.subtitle, { UrlArt(entry.thumb, entry.title, it) }) {
                                                onOpenPlaylist(entry.id, entry.title)
                                            }
                                    }
                                }
                            }
                        }
                        // Reaching the end of the list asks for the next batch of sections.
                        if (current.continuation != null && current.sections.size < MAX_HOME_SECTIONS) {
                            item(key = "more") {
                                LaunchedEffect(current.continuation) {
                                    try {
                                        feed = yt.homeMore(chip, current)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        feed = HomeFeed(current.chips, current.sections, null)
                                    }
                                }
                                Centered { LoadingIndicator() }
                            }
                        }
                    }
                }
                if (!loggedIn) item(key = "signin") {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            tr("Sign in with your Google account to see your YouTube Music library and liked songs. The session stays on this device."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(8.dp))
                        Button(shapes = ButtonDefaults.shapes(), onClick = { showLogin = true }) { Text(tr("Sign in with Google")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
}

/** Recent songs as compact tiles, two per row. */
@Composable
private fun QuickGrid(songs: List<Song>, onClick: (Song) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        songs.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { song ->
                    Surface(
                        onClick = { onClick(song) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            SongArt(song, Modifier.size(56.dp))
                            Text(
                                song.title,
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StreakCard(days: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.width(16.dp))
            Text("$days", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text(tr("days in a row"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Horizontally scrolling cards, stacked [rows] high. */
@Composable
private fun <T> CardRow(list: List<T>, rows: Int, card: @Composable (T) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(list.chunked(rows)) { column ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { column.forEach { card(it) } }
        }
    }
}

@Composable
private fun MediaCard(title: String, subtitle: String, art: @Composable (Modifier) -> Unit, onClick: () -> Unit) {
    Column(Modifier.width(120.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        art(Modifier.size(120.dp))
        Text(
            title,
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            // Keeps the first letter clear of the card's rounded bottom corner.
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GoToGrid(songs: List<Song>, onClick: (Song) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        songs.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { song ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onClick(song) }) {
                        SongArt(song, Modifier.fillMaxWidth().aspectRatio(1f), px = 384)
                        Text(
                            song.title,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun UrlArt(url: String?, title: String, modifier: Modifier) {
    val img by rememberUrlImage(url, 384)
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = img
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(title.take(1).uppercase(), fontWeight = FontWeight.Bold)
    }
}
