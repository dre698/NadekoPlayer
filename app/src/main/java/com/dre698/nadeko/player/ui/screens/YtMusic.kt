package com.dre698.nadeko.player.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.data.rememberUrlImage
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.yt.YtTracks
import com.dre698.nadeko.player.yt.YtPlaylist
import kotlinx.coroutines.launch
import com.dre698.nadeko.player.i18n.tr

private const val LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true" +
        "&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"

private const val WEBVIEW_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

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
    var showLogin by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    if (showLogin) {
        YtLoginScreen(onDone = { showLogin = false; reload++ })
        return
    }

    val playlists by produceState<Result<List<YtPlaylist>>?>(null, loggedIn, reload) {
        value = null
        if (loggedIn) value = runCatching { yt.playlists() }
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

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("YouTube Music")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; if (it.isEmpty()) results = null },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            placeholder = { Text(tr("Search songs")) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
        )
        Spacer(Modifier.size(8.dp))

        val found = results
        when {
            searching -> Centered { LoadingIndicator() }
            searchError -> Centered { Text(tr("Search failed. Check your connection.")) }
            found != null -> {
                if (found.isEmpty()) Centered { Text(tr("No results.")) }
                else SongList(found, currentId, isPlaying, actions, bottomPadding, Modifier.weight(1f))
            }
            !loggedIn -> Column(Modifier.padding(16.dp)) {
                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.padding(20.dp)) {
                        Text(tr("Sign in to play your playlists"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Sign in with your Google account to see your YouTube Music library and liked songs. The session stays on this device."),
                            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = { showLogin = true }) { Text(tr("Sign in with Google")) }
                    }
                }
            }
            else -> {
                val state = playlists
                when {
                    state == null -> Centered { LoadingIndicator() }
                    state.isFailure -> Centered {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Couldn't load your library.") + "\n${state.exceptionOrNull()?.message.orEmpty()}")
                            Spacer(Modifier.size(12.dp))
                            FilledTonalButton(onClick = { reload++ }) { Text(tr("Retry")) }
                            Spacer(Modifier.size(8.dp))
                            OutlinedButton(onClick = { showLogin = true }) { Text(tr("Sign in again")) }
                        }
                    }
                    else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = bottomPadding)) {
                        items(state.getOrThrow(), key = { it.id }) { p ->
                            val cover by rememberUrlImage(p.thumb, 192)
                            Row(
                                Modifier.fillMaxWidth().clickable { onOpenPlaylist(p.id, p.title) }.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val img = cover
                                    if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else Text(p.title.take(1).uppercase(), fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (p.subtitle.isNotEmpty()) {
                                        Text(p.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = {
                                    yt.auth.clear()
                                    CookieManager.getInstance().removeAllCookies(null)
                                },
                                modifier = Modifier.padding(16.dp),
                            ) { Text(tr("Sign out")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YtPlaylistScreen(
    id: String,
    title: String,
    currentId: Long?,
    isPlaying: Boolean,
    actions: LibraryActions,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val yt = LocalContext.current.nadeko.yt
    var reload by remember { mutableIntStateOf(0) }
    val result by produceState<Result<YtTracks>?>(null, id, reload) {
        value = null
        value = runCatching { yt.songs(id) }
    }
    val r = result
    if (r != null && r.isSuccess) {
        val tracks = r.getOrThrow()
        val songs = tracks.songs
        var info = "${songs.size} ${tr("songs")}"
        if (tracks.unavailable > 0) info += " · ${tracks.unavailable} ${tr("unavailable")}"
        if (tracks.duplicate > 0) info += " · ${tracks.duplicate} ${tr("duplicate")}"
        DetailScreen(title, info, songs, currentId, isPlaying, actions, bottomPadding, onBack)
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Centered {
                if (r == null) {
                    LoadingIndicator()
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("Couldn't load this playlist.") + "\n${r.exceptionOrNull()?.message.orEmpty()}")
                        Spacer(Modifier.size(12.dp))
                        FilledTonalButton(onClick = { reload++ }) { Text(tr("Retry")) }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YtLoginScreen(onDone: () -> Unit) {
    val yt = LocalContext.current.nadeko.yt
    BackHandler(onBack = onDone)
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
            Text(tr("Sign in"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Google refuses sign-in from the default WebView user agent ("wv").
                    settings.userAgentString = WEBVIEW_UA
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (url != null && url.startsWith("https://music.youtube.com")) {
                                val cookie = CookieManager.getInstance().getCookie("https://music.youtube.com")
                                if (cookie != null && yt.auth.save(cookie)) onDone()
                            }
                        }
                    }
                    loadUrl(LOGIN_URL)
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
