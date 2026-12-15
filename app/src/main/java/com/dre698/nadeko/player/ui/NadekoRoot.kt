package com.dre698.nadeko.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Album
import com.dre698.nadeko.player.data.Artist
import com.dre698.nadeko.player.data.Playlist
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.ui.components.FloatingNavBar
import com.dre698.nadeko.player.ui.components.NavDestination
import com.dre698.nadeko.player.ui.screens.AddToPlaylistDialog
import com.dre698.nadeko.player.ui.screens.AlbumsTab
import com.dre698.nadeko.player.ui.screens.ArtistsTab
import com.dre698.nadeko.player.ui.screens.DetailScreen
import com.dre698.nadeko.player.ui.screens.FullPlayer
import com.dre698.nadeko.player.ui.screens.LibraryActions
import com.dre698.nadeko.player.ui.screens.MiniPlayer
import com.dre698.nadeko.player.ui.screens.PlaylistsTab
import com.dre698.nadeko.player.ui.screens.SettingsScreen
import com.dre698.nadeko.player.ui.screens.SongsTab

private sealed interface Detail {
    data class OfAlbum(val id: Long) : Detail
    data class OfArtist(val name: String) : Detail
    data class OfPlaylist(val id: String) : Detail
}

private val destinations = listOf(
    NavDestination("Songs", Icons.Rounded.LibraryMusic),
    NavDestination("Albums", Icons.Rounded.Album),
    NavDestination("Artists", Icons.Rounded.Person),
    NavDestination("Playlists", Icons.AutoMirrored.Rounded.PlaylistPlay),
    NavDestination("Settings", Icons.Rounded.Settings),
)

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun NadekoRoot() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        RootContent()
    }
}

@Composable
private fun RootContent() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
    }
    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(104.dp).clip(RoundedCornerShape(36.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(
                "Nadeko Player",
                modifier = Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Allow access to your audio files to build your library.",
                modifier = Modifier.padding(vertical = 16.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = {
                val perms = buildList {
                    add(audioPermission)
                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                launcher.launch(perms.toTypedArray())
            }) { Text("Grant access") }
        }
        return
    }
    MainContent()
}

@Composable
private fun MainContent() {
    val app = LocalContext.current.nadeko
    LaunchedEffect(Unit) { app.reloadLibrary() }

    val songs by app.repo.songs.collectAsStateWithLifecycle()
    val playlists by app.playlists.playlists.collectAsStateWithLifecycle()
    val current by app.controller.currentSong.collectAsStateWithLifecycle()
    val playing by app.controller.isPlaying.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var addTarget by remember { mutableStateOf<Song?>(null) }

    val albums = remember(songs) {
        songs.groupBy { it.albumId }
            .map { (id, list) -> Album(id, list.first().album, list.first().artist, list.sortedBy { it.trackNo }) }
            .sortedBy { it.name.lowercase() }
    }
    val artists = remember(songs) {
        songs.groupBy { it.artist }.map { (n, l) -> Artist(n, l) }.sortedBy { it.name.lowercase() }
    }
    val songsById = remember(songs) { songs.associateBy { it.id } }

    val actions = remember(app) {
        LibraryActions(
            onPlay = { list, i -> app.controller.play(list, i) },
            onShuffle = { list -> app.controller.playShuffled(list) },
            onPlayNext = { app.controller.playNext(it) },
            onEnqueue = { app.controller.enqueue(it) },
            onAddToPlaylist = { addTarget = it },
        )
    }

    // The floating bar and mini player sit on top of the content, so lists need room below them.
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barBlock = navInset + 12.dp + 64.dp
    val bottomPadding = barBlock + if (current != null) 104.dp else 16.dp

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            val d = detail
            when {
                d is Detail.OfAlbum -> {
                    val a = albums.firstOrNull { it.id == d.id }
                    DetailScreen(a?.name.orEmpty(), a?.artist.orEmpty(), a?.songs.orEmpty(), current?.id, playing, actions, bottomPadding, { detail = null })
                }
                d is Detail.OfArtist -> {
                    val a = artists.firstOrNull { it.name == d.name }
                    DetailScreen(d.name, "${a?.songs?.size ?: 0} songs", a?.songs.orEmpty(), current?.id, playing, actions, bottomPadding, { detail = null })
                }
                d is Detail.OfPlaylist -> {
                    val p = playlists.firstOrNull { it.id == d.id }
                    val list = p?.songIds.orEmpty().mapNotNull { songsById[it] }
                    DetailScreen(
                        p?.name.orEmpty(), "${list.size} songs", list, current?.id, playing, actions, bottomPadding,
                        onBack = { detail = null },
                        onRemove = { s -> p?.let { app.playlists.removeSong(it.id, s.id) } },
                    )
                }
                tab == 0 -> SongsTab(songs, current?.id, playing, actions, bottomPadding)
                tab == 1 -> AlbumsTab(albums, bottomPadding) { detail = Detail.OfAlbum(it.id) }
                tab == 2 -> ArtistsTab(artists, bottomPadding) { detail = Detail.OfArtist(it.name) }
                tab == 3 -> PlaylistsTab(
                    playlists = playlists,
                    bottomPadding = bottomPadding,
                    onOpen = { detail = Detail.OfPlaylist(it.id) },
                    onCreate = { app.playlists.create(it) },
                    onDelete = { app.playlists.delete(it.id) },
                )
                else -> SettingsScreen(bottomPadding)
            }
        }

        current?.let { s ->
            MiniPlayer(
                s,
                onExpand = { expanded = true },
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = barBlock + 8.dp),
            )
        }

        FloatingNavBar(
            destinations = destinations,
            selectedIndex = tab,
            onSelect = {
                tab = it
                detail = null
            },
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 24.dp, end = 24.dp, bottom = navInset + 12.dp),
        )

        AnimatedVisibility(
            visible = expanded && current != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FullPlayer(onCollapse = { expanded = false })
        }
    }

    BackHandler(enabled = expanded) { expanded = false }
    BackHandler(enabled = !expanded && detail != null) { detail = null }

    addTarget?.let { song ->
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { addTarget = null },
            onPick = { p: Playlist -> app.playlists.addSong(p.id, song.id); addTarget = null },
            onCreate = { name -> app.playlists.addSong(app.playlists.create(name).id, song.id); addTarget = null },
        )
    }
}
