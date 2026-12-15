package com.dre698.nadeko.player.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import com.dre698.nadeko.player.data.ArtCache
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.data.formatTime
import com.dre698.nadeko.player.lyrics.LyricsUi
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.ui.components.LyricsPane
import com.dre698.nadeko.player.ui.components.MorphIconButton
import com.dre698.nadeko.player.ui.components.WavySeekBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(song: Song, onExpand: () -> Unit, modifier: Modifier = Modifier) {
    val controller = LocalContext.current.nadeko.controller
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val position by controller.positionMs.collectAsStateWithLifecycle()
    val duration by controller.durationMs.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme

    Surface(
        onClick = onExpand,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.secondaryContainer,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SongArt(song, Modifier.size(48.dp), RoundedCornerShape(if (playing) 24.dp else 16.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = scheme.onSecondaryContainer)
                    Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
                }
                MorphIconButton(
                    onClick = controller::togglePlay,
                    container = scheme.primary,
                    content = scheme.onPrimary,
                    width = 48.dp,
                    height = 48.dp,
                    restCorner = if (playing) 14.dp else 24.dp,
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null) }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = controller::next) { Icon(Icons.Rounded.SkipNext, "Next", tint = scheme.onSecondaryContainer) }
            }
            LinearWavyProgressIndicator(
                progress = { if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                color = scheme.primary,
                trackColor = scheme.onSecondaryContainer.copy(alpha = 0.15f),
            )
        }
    }
}

@Composable
fun FullPlayer(onCollapse: () -> Unit) {
    val context = LocalContext.current
    val controller = context.nadeko.controller
    val song by controller.currentSong.collectAsStateWithLifecycle()
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val shuffle by controller.shuffle.collectAsStateWithLifecycle()
    val repeat by controller.repeat.collectAsStateWithLifecycle()
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    var accent by remember { mutableStateOf(Color.Transparent) }
    LaunchedEffect(song?.id) {
        val s = song
        accent = if (s == null) Color.Transparent else {
            val bmp = ArtCache.load(context, s, 128)
            withContext(Dispatchers.Default) {
                runCatching {
                    val soft = bmp?.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching Color.Transparent
                    val p = Palette.from(soft).generate()
                    Color(p.getVibrantColor(p.getMutedColor(p.getDominantColor(0))))
                }.getOrDefault(Color.Transparent)
            }
        }
    }
    val tint by animateColorAsState(accent.copy(alpha = 0.4f), label = "accent")
    val artCorner by animateDpAsState(
        targetValue = if (playing) 44.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "artCorner",
    )
    val artScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "artScale",
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(scheme.surface)
            .background(Brush.verticalGradient(listOf(tint, Color.Transparent)))
            // Swallow touches so the library underneath cannot be tapped through the player.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", Modifier.size(32.dp)) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PLAYING FROM", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    Text(
                        song?.album.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                IconButton(onClick = { showQueue = true }) { Icon(Icons.AutoMirrored.Filled.QueueMusic, "Queue") }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Crossfade(targetState = showLyrics, label = "artOrLyrics") { lyricsMode ->
                    val s = song
                    if (s == null) {
                        Box(Modifier.fillMaxSize())
                    } else if (lyricsMode) {
                        LyricsBlock(s, playing)
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val artShape = RoundedCornerShape(artCorner)
                            SongArt(
                                s,
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .shadow(elevation = 24.dp, shape = artShape, clip = false),
                                artShape,
                                px = 800,
                            )
                        }
                    }
                }
            }

            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(song?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                Text(song?.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, color = scheme.primary)
            }

            SeekSection()

            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                MorphIconButton(onClick = controller::previous, container = scheme.secondaryContainer, content = scheme.onSecondaryContainer, width = 72.dp, height = 64.dp) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(30.dp))
                }
                MorphIconButton(
                    onClick = controller::togglePlay,
                    container = scheme.primary,
                    content = scheme.onPrimary,
                    width = 112.dp,
                    height = 80.dp,
                    restCorner = if (playing) 24.dp else 40.dp,
                ) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(38.dp))
                }
                MorphIconButton(onClick = controller::next, container = scheme.secondaryContainer, content = scheme.onSecondaryContainer, width = 72.dp, height = 64.dp) {
                    Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(30.dp))
                }
            }

            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                MorphIconButton(
                    onClick = controller::toggleShuffle,
                    container = if (shuffle) scheme.primary else scheme.surfaceContainerHighest,
                    content = if (shuffle) scheme.onPrimary else scheme.onSurfaceVariant,
                    width = 56.dp,
                    height = 48.dp,
                    restCorner = if (shuffle) 14.dp else 24.dp,
                ) { Icon(Icons.Rounded.Shuffle, "Shuffle") }
                MorphIconButton(
                    onClick = { showLyrics = !showLyrics },
                    container = if (showLyrics) scheme.primary else scheme.surfaceContainerHighest,
                    content = if (showLyrics) scheme.onPrimary else scheme.onSurfaceVariant,
                    width = 96.dp,
                    height = 48.dp,
                    restCorner = if (showLyrics) 14.dp else 24.dp,
                ) { Text("Lyrics", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                MorphIconButton(
                    onClick = controller::cycleRepeat,
                    container = if (repeat != Player.REPEAT_MODE_OFF) scheme.primary else scheme.surfaceContainerHighest,
                    content = if (repeat != Player.REPEAT_MODE_OFF) scheme.onPrimary else scheme.onSurfaceVariant,
                    width = 56.dp,
                    height = 48.dp,
                    restCorner = if (repeat != Player.REPEAT_MODE_OFF) 14.dp else 24.dp,
                ) { Icon(if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat") }
            }
        }
    }

    if (showQueue) QueueSheet(onDismiss = { showQueue = false })
}

@Composable
private fun SeekSection() {
    val controller = LocalContext.current.nadeko.controller
    val position by controller.positionMs.collectAsStateWithLifecycle()
    val duration by controller.durationMs.collectAsStateWithLifecycle()
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth()) {
        WavySeekBar(
            progress = if (duration > 0) position.toFloat() / duration else 0f,
            isPlaying = playing,
            onSeek = { f -> controller.seekTo((f * duration).toLong()) },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), style = MaterialTheme.typography.labelMedium)
            Text(formatTime(duration), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LyricsBlock(song: Song, playing: Boolean) {
    val app = LocalContext.current.nadeko
    val ui by app.lyrics.state.collectAsStateWithLifecycle()
    LaunchedEffect(song.id) { app.lyrics.ensure(song) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) app.lyrics.import(song, uri)
    }
    var menu by remember { mutableStateOf(false) }
    val settings = app.settings
    val showTranslation by settings.showTranslation.flow.collectAsStateWithLifecycle()
    val showRomanization by settings.showRomanization.flow.collectAsStateWithLifecycle()
    val blurLyrics by settings.blurLyrics.flow.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = (ui as? LyricsUi.Ready)?.lyrics?.provider.orEmpty(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Lyrics options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    (ui as? LyricsUi.Ready)?.lyrics?.let { l ->
                        if (l.hasTranslation) {
                            DropdownMenuItem(
                                text = { Text(if (showTranslation) "Hide translation" else "Show translation") },
                                onClick = { menu = false; settings.showTranslation.set(!showTranslation) },
                            )
                        }
                        if (l.hasRomanization) {
                            DropdownMenuItem(
                                text = { Text(if (showRomanization) "Hide romanization" else "Show romanization") },
                                onClick = { menu = false; settings.showRomanization.set(!showRomanization) },
                            )
                        }
                    }
                    DropdownMenuItem(text = { Text("Choose lyrics file") }, onClick = { menu = false; picker.launch(arrayOf("*/*")) })
                    DropdownMenuItem(text = { Text("Search again") }, onClick = { menu = false; app.lyrics.refetch(song) })
                    DropdownMenuItem(text = { Text("Remove saved lyrics") }, onClick = { menu = false; app.lyrics.clear(song) })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (val state = ui) {
                is LyricsUi.Ready -> LyricsPane(
                    lyrics = state.lyrics,
                    positionMs = { app.controller.livePosition() },
                    isPlaying = playing,
                    onSeek = { app.controller.seekTo(it) },
                    showTranslation = showTranslation,
                    showRomanization = showRomanization,
                    blurInactive = blurLyrics,
                )
                LyricsUi.Idle, LyricsUi.Loading -> LoadingIndicator()
                LyricsUi.NotFound, LyricsUi.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (state == LyricsUi.Error) "Couldn't load lyrics. Check your connection." else "No lyrics found.",
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    FilledTonalButton(onClick = { app.lyrics.refetch(song) }) { Text("Search again") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Choose file") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(onDismiss: () -> Unit) {
    val controller = LocalContext.current.nadeko.controller
    val queue by controller.queue.collectAsStateWithLifecycle()
    val index by controller.queueIndex.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Queue", Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        val state = rememberLazyListState(initialFirstVisibleItemIndex = index.coerceAtLeast(0))
        LazyColumn(state = state) {
            itemsIndexed(queue) { i, s ->
                val current = i == index
                Row(
                    Modifier.fillMaxWidth().clickable { controller.skipTo(i) }.padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SongArt(s, Modifier.size(44.dp), RoundedCornerShape(14.dp), px = 128)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
