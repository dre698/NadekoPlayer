package com.dre698.nadeko.player.ui.screens

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.data.formatTime
import com.dre698.nadeko.player.lyrics.LyricsUi
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.ui.components.ArtistAvatar
import com.dre698.nadeko.player.ui.components.LyricsOptionsSheet
import com.dre698.nadeko.player.ui.components.LyricsPane
import com.dre698.nadeko.player.ui.components.MorphIconButton
import com.dre698.nadeko.player.ui.components.WavySeekBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.dre698.nadeko.player.i18n.tr

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(song: Song, onExpand: () -> Unit, modifier: Modifier = Modifier) {
    val controller = LocalContext.current.nadeko.controller
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val position by controller.positionMs.collectAsStateWithLifecycle()
    val duration by controller.durationMs.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val swipe = rememberDraggableState { d -> scope.launch { dragX.snapTo(dragX.value + d) } }

    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = dragX.value * 0.6f
                alpha = 1f - (abs(dragX.value) / 900f).coerceAtMost(0.5f)
            }
            .draggable(
                state = swipe,
                orientation = Orientation.Horizontal,
                onDragStopped = { v ->
                    val dx = dragX.value
                    if (dx < -threshold || v < -1800f) controller.next()
                    else if (dx > threshold || v > 1800f) controller.skipPrevious()
                    scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)) }
                },
            ),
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
                    Text(song.artists.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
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
                IconButton(onClick = controller::next) { Icon(Icons.Rounded.SkipNext, tr("Next"), tint = scheme.onSecondaryContainer) }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(
    onCollapse: () -> Unit,
    onOpenArtist: (String) -> Unit,
    showQueue: Boolean,
    onShowQueueChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.nadeko
    val controller = app.controller
    val settings = app.settings
    val song by controller.currentSong.collectAsStateWithLifecycle()
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val shuffle by controller.shuffle.collectAsStateWithLifecycle()
    val repeat by controller.repeat.collectAsStateWithLifecycle()
    val lyricsUi by app.lyrics.state.collectAsStateWithLifecycle()
    val immersiveEnabled by settings.immersiveLyrics.flow.collectAsStateWithLifecycle()
    val timeoutSec by settings.immersiveTimeout.flow.collectAsStateWithLifecycle()
    val keepOn by settings.keepScreenOnLyrics.flow.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showArtists by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(false) }
    var immersiveOff by rememberSaveable { mutableStateOf(false) }
    var touchTick by remember { mutableIntStateOf(0) }
    var lastTouch by remember { mutableLongStateOf(0L) }
    val lyricsSynced = (lyricsUi as? LyricsUi.Ready)?.lyrics?.synced == true

    LaunchedEffect(showLyrics, immersiveEnabled, immersiveOff, lyricsSynced, touchTick, timeoutSec) {
        if (showLyrics && immersiveEnabled && !immersiveOff && lyricsSynced) {
            delay(timeoutSec * 1000L)
            immersive = true
        } else {
            immersive = false
        }
    }

    val view = LocalView.current
    DisposableEffect(showLyrics, keepOn) {
        view.keepScreenOn = showLyrics && keepOn
        onDispose { view.keepScreenOn = false }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val s = song
        if (uri != null && s != null) app.lyrics.import(s, uri)
    }

    val playingState by rememberUpdatedState(playing)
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
    val lyricsScale by animateFloatAsState(if (immersive) 1.2f else 1f, spring(stiffness = Spring.StiffnessLow), label = "lyricsScale")

    val dragX = remember { Animatable(0f) }
    val swipeThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    val artDrag = rememberDraggableState { d -> scope.launch { dragX.snapTo(dragX.value + d) } }

    Box(
        modifier
            .fillMaxSize()
            .background(scheme.surface)
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer.copy(alpha = 0.6f), scheme.surface)))
            // Swallow touches so the library underneath cannot be tapped through the player.
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.any { it.pressed }) {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTouch > 300) {
                                lastTouch = now
                                touchTick++
                            }
                            if (immersive) immersive = false
                        }
                    }
                }
            }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
            AnimatedVisibility(
                visible = !immersive,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, tr("Collapse"), Modifier.size(32.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("PLAYING FROM"), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        Text(
                            song?.album.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                    IconButton(onClick = { onShowQueueChange(true) }) { Icon(Icons.AutoMirrored.Filled.QueueMusic, tr("Queue")) }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Crossfade(targetState = showLyrics, label = "artOrLyrics") { lyricsMode ->
                    val s = song
                    if (s == null) {
                        Box(Modifier.fillMaxSize())
                    } else if (lyricsMode) {
                        LyricsBlock(s, playing, immersive, lyricsScale, onMore = { showLyricsMenu = true }, onChooseFile = { picker.launch(arrayOf("*/*")) })
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val artShape = RoundedCornerShape(artCorner)
                            SongArt(
                                s,
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        translationX = dragX.value
                                        rotationZ = dragX.value / 80f
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .draggable(
                                        state = artDrag,
                                        orientation = Orientation.Horizontal,
                                        onDragStopped = { v ->
                                            val dx = dragX.value
                                            if (dx < -swipeThreshold || v < -1800f) controller.next()
                                            else if (dx > swipeThreshold || v > 1800f) controller.skipPrevious()
                                            scope.launch { dragX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)) }
                                        },
                                    )
                                    .shadow(elevation = 24.dp, shape = artShape, clip = false),
                                artShape,
                                px = 800,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !immersive,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
            ) {
                Column {
                    val artists = song?.artists.orEmpty()
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(song?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                        Text(
                            artists.joinToString(", "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (artists.size > 1) showArtists = true
                                    else artists.firstOrNull()?.let(onOpenArtist)
                                },
                        )
                    }

                    SeekSection()

                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        MorphIconButton(onClick = controller::previous, container = scheme.secondaryContainer, content = scheme.onSecondaryContainer, width = 72.dp, height = 64.dp) {
                            Icon(Icons.Rounded.SkipPrevious, tr("Previous"), Modifier.size(30.dp))
                        }
                        MorphIconButton(
                            onClick = controller::togglePlay,
                            container = scheme.primary,
                            content = scheme.onPrimary,
                            width = 112.dp,
                            height = 80.dp,
                            restCorner = if (playingState) 24.dp else 40.dp,
                        ) {
                            Icon(if (playingState) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playingState) tr("Pause") else tr("Play"), Modifier.size(38.dp))
                        }
                        MorphIconButton(onClick = controller::next, container = scheme.secondaryContainer, content = scheme.onSecondaryContainer, width = 72.dp, height = 64.dp) {
                            Icon(Icons.Rounded.SkipNext, tr("Next"), Modifier.size(30.dp))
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
                        ) { Icon(Icons.Rounded.Shuffle, tr("Shuffle")) }
                        MorphIconButton(
                            onClick = { showLyrics = !showLyrics },
                            container = if (showLyrics) scheme.primary else scheme.surfaceContainerHighest,
                            content = if (showLyrics) scheme.onPrimary else scheme.onSurfaceVariant,
                            width = 96.dp,
                            height = 48.dp,
                            restCorner = if (showLyrics) 14.dp else 24.dp,
                        ) { Text(tr("Lyrics"), fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        MorphIconButton(
                            onClick = controller::cycleRepeat,
                            container = if (repeat != Player.REPEAT_MODE_OFF) scheme.primary else scheme.surfaceContainerHighest,
                            content = if (repeat != Player.REPEAT_MODE_OFF) scheme.onPrimary else scheme.onSurfaceVariant,
                            width = 56.dp,
                            height = 48.dp,
                            restCorner = if (repeat != Player.REPEAT_MODE_OFF) 14.dp else 24.dp,
                        ) { Icon(if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, tr("Repeat")) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = immersive,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
        ) {
            FilledIconButton(onClick = { immersive = false; touchTick++ }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, tr("Show controls"))
            }
        }
    }

    if (showQueue) QueueSheet(onDismiss = { onShowQueueChange(false) })
    if (showArtists) {
        ArtistPickerSheet(
            artists = song?.artists.orEmpty(),
            onDismiss = { showArtists = false },
            onPick = { showArtists = false; onOpenArtist(it) },
        )
    }
    val current = song
    if (showLyricsMenu && current != null) {
        LyricsOptionsSheet(
            song = current,
            lyrics = (lyricsUi as? LyricsUi.Ready)?.lyrics,
            immersiveTempDisabled = immersiveOff,
            onImmersiveTempDisabled = { immersiveOff = it },
            onChooseFile = { picker.launch(arrayOf("*/*")) },
            onDismiss = { showLyricsMenu = false },
        )
    }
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
private fun LyricsBlock(
    song: Song,
    playing: Boolean,
    immersive: Boolean,
    textScale: Float,
    onMore: () -> Unit,
    onChooseFile: () -> Unit,
) {
    val app = LocalContext.current.nadeko
    val ui by app.lyrics.state.collectAsStateWithLifecycle()
    LaunchedEffect(song.id) { app.lyrics.ensure(song) }
    val settings = app.settings
    val showTranslation by settings.showTranslation.flow.collectAsStateWithLifecycle()
    val showRomanization by settings.showRomanization.flow.collectAsStateWithLifecycle()
    val blurLyrics by settings.blurLyrics.flow.collectAsStateWithLifecycle()
    val alignPref by settings.lyricsAlign.flow.collectAsStateWithLifecycle()
    val lyricsSize by settings.lyricsSize.flow.collectAsStateWithLifecycle()
    val offset by app.lyrics.offsetMs.collectAsStateWithLifecycle()
    val offsetState = rememberUpdatedState(offset)
    val position = remember { { app.controller.livePosition() + offsetState.value } }
    val align = when (alignPref) {
        "center" -> TextAlign.Center
        "end" -> TextAlign.End
        else -> TextAlign.Start
    }

    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = !immersive, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (ui as? LyricsUi.Ready)?.lyrics?.provider.orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, tr("Lyrics options")) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (val state = ui) {
                is LyricsUi.Ready -> LyricsPane(
                    lyrics = state.lyrics,
                    positionMs = position,
                    isPlaying = playing,
                    onSeek = { app.controller.seekTo((it - offsetState.value).coerceAtLeast(0L)) },
                    showTranslation = showTranslation,
                    showRomanization = showRomanization,
                    blurInactive = blurLyrics,
                    align = align,
                    textScale = textScale * lyricsSize / 100f,
                )
                LyricsUi.Idle, LyricsUi.Loading -> LoadingIndicator()
                LyricsUi.NotFound, LyricsUi.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (state == LyricsUi.Error) tr("Couldn't load lyrics. Check your connection.") else tr("No lyrics found."),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    FilledTonalButton(onClick = { app.lyrics.refetch(song) }) { Text(tr("Search again")) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onChooseFile) { Text(tr("Choose file")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistPickerSheet(artists: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("Go to artist"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            artists.forEachIndexed { i, name ->
                val shape = RoundedCornerShape(
                    topStart = if (i == 0) 26.dp else 6.dp,
                    topEnd = if (i == 0) 26.dp else 6.dp,
                    bottomStart = if (i == artists.lastIndex) 26.dp else 6.dp,
                    bottomEnd = if (i == artists.lastIndex) 26.dp else 6.dp,
                )
                Surface(
                    onClick = { onPick(name) },
                    shape = shape,
                    color = if (i == 0) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtistAvatar(name, 48.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (i == 0) Text(tr("Main artist"), style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
                        }
                    }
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
        Text(tr("Queue"), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                        Text(s.artists.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
