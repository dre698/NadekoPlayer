@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.ui.components.ArtistAvatar
import com.dre698.nadeko.player.ui.components.CollapsingPage
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private const val TOP_COUNT = 5

private class Ranked(val title: String, val subtitle: String?, val plays: Int, val songs: List<Song>)

/** Detailed play statistics. YouTube songs count like files: both are recorded in the same history. */
@Composable
fun StatsScreen(songs: List<Song>, currentId: Long?, actions: LibraryActions, bottomPadding: Dp, onBack: () -> Unit) {
    val app = LocalContext.current.nadeko
    val plays by app.history.plays.collectAsStateWithLifecycle()
    val streak by app.history.streak.collectAsStateWithLifecycle()
    val daily by app.history.daily.collectAsStateWithLifecycle()

    val remote = remember(plays) { app.yt.remote.all() }
    val byId = remember(songs, remote) { (songs + remote).associateBy { it.id } }
    val known = remember(plays, byId) { plays.mapNotNull { p -> byId[p.id]?.let { it to p.count } } }

    val totalPlays = plays.sumOf { it.count }
    val listenedMs = remember(known) { known.sumOf { (s, c) -> s.durationMs * c } }
    val activeDays = remember(plays) { app.history.activeDays() }

    val topSongs = remember(known) {
        known.sortedByDescending { it.second }.take(TOP_COUNT).map { (s, c) -> Ranked(s.title, s.artist, c, listOf(s)) }
    }
    val topArtists = remember(known) {
        val map = LinkedHashMap<String, Pair<Int, MutableList<Song>>>()
        for ((s, c) in known) {
            val name = s.artists.firstOrNull() ?: continue
            val e = map.getOrPut(name) { 0 to mutableListOf() }
            map[name] = (e.first + c) to e.second.also { it += s }
        }
        map.entries.sortedByDescending { it.value.first }.take(TOP_COUNT).map { Ranked(it.key, null, it.value.first, it.value.second) }
    }
    val topAlbums = remember(known) {
        val map = LinkedHashMap<String, Pair<Int, MutableList<Song>>>()
        for ((s, c) in known) {
            if (s.album.isBlank()) continue
            val e = map.getOrPut(s.album) { 0 to mutableListOf() }
            map[s.album] = (e.first + c) to e.second.also { it += s }
        }
        map.entries.sortedByDescending { it.value.first }.take(TOP_COUNT)
            .map { Ranked(it.key, it.value.second.first().artist, it.value.first, it.value.second) }
    }

    val today = remember(plays) { app.history.today() }
    val week = (today - 6..today).map { it to (daily[it] ?: 0) }
    val inWeek = week.sumOf { it.second }
    val inMonth = (today - 29..today).sumOf { daily[it] ?: 0 }

    CollapsingPage(tr("Listening stats"), onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "summary") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("$totalPlays", tr("Plays"), Modifier.weight(1f))
                        StatTile(formatListened(listenedMs), tr("Listening time"), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("${plays.size}", tr("Songs"), Modifier.weight(1f))
                        StatTile("$streak", tr("Day streak"), Modifier.weight(1f))
                        StatTile("$activeDays", tr("Active days"), Modifier.weight(1f))
                    }
                }
            }
            item(key = "periods") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("${daily[today] ?: 0}", tr("Today"), Modifier.weight(1f))
                    StatTile("$inWeek", tr("7 days"), Modifier.weight(1f))
                    StatTile("$inMonth", tr("30 days"), Modifier.weight(1f))
                }
            }
            item(key = "chart") { WeekChart(week) }
            if (topSongs.isNotEmpty()) item(key = "songs") {
                RankedCard(tr("Top songs"), topSongs, leading = { r -> SongArt(r.songs.first(), Modifier.size(48.dp), RoundedCornerShape(12.dp)) }) { i ->
                    val list = topSongs.map { it.songs.first() }
                    actions.onPlay(list, i)
                }
            }
            if (topArtists.isNotEmpty()) item(key = "artists") {
                RankedCard(tr("Top artists"), topArtists, leading = { r -> ArtistAvatar(r.title, 48.dp) }) { i ->
                    actions.onPlay(topArtists[i].songs.distinctBy { it.id }, 0)
                }
            }
            if (topAlbums.isNotEmpty()) item(key = "albums") {
                RankedCard(tr("Top albums"), topAlbums, leading = { r -> SongArt(r.songs.first(), Modifier.size(48.dp), RoundedCornerShape(12.dp)) }) { i ->
                    actions.onPlay(topAlbums[i].songs.distinctBy { it.id }, 0)
                }
            }
            item(key = "note") {
                Text(
                    tr("Per-day counts start from this update; time is estimated from song length."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

private fun formatListened(ms: Long): String {
    val minutes = ms / 60_000L
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** Plays on each of the last seven days; the bar for today is the accent color. */
@Composable
private fun WeekChart(week: List<Pair<Long, Int>>) {
    val peak = (week.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val scheme = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = scheme.surfaceContainerHigh) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Last 7 days"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                week.forEachIndexed { index, (_, count) ->
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text("$count", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((84.dp * count / peak).coerceAtLeast(4.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (index == week.lastIndex) scheme.primary else scheme.secondaryContainer),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                week.forEach { (day, _) ->
                    val name = LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    Text(
                        name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun RankedCard(title: String, items: List<Ranked>, leading: @Composable (Ranked) -> Unit, onClick: (Int) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text(
                title,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            items.forEachIndexed { index, item ->
                Row(
                    Modifier.fillMaxWidth().clickable { onClick(index) }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${index + 1}", modifier = Modifier.width(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    leading(item)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        item.subtitle?.let {
                            Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("${item.plays} ${tr("plays")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
