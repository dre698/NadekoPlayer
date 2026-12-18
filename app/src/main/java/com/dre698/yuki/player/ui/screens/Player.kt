@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.yuki.player.ui.screens

import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.animation.core.animate
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.ui.graphics.TransformOrigin
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import com.dre698.yuki.player.ui.components.PredictiveSeekBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.IconButtonDefaults
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.dre698.yuki.player.data.PlaylistStore
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.Lyrics as LyricsIcon
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.RowScope
import android.media.MediaFormat
import com.dre698.yuki.player.playback.LiveAudio
import com.dre698.yuki.player.stream.QualityResolver
import android.media.MediaExtractor
import android.content.Context
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.toMutableStateList
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.ui.zIndex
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
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.data.formatTime
import com.dre698.yuki.player.lyrics.Lyrics
import com.dre698.yuki.player.lyrics.LyricsUi
import com.dre698.yuki.player.yuki
import com.dre698.yuki.player.ui.components.ArtistAvatar
import com.dre698.yuki.player.ui.components.LyricsOptionsSheet
import com.dre698.yuki.player.ui.components.PlaybackSheet
import com.dre698.yuki.player.ui.components.PredictiveBottomSheet
import com.dre698.yuki.player.ui.theme.AlbumTheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.dre698.yuki.player.ui.components.LocalLyricsThrottle
import com.dre698.yuki.player.ui.components.LyricsPane
import com.dre698.yuki.player.ui.components.LyricsPreview
import com.dre698.yuki.player.ui.components.MorphIconButton
import com.dre698.yuki.player.ui.components.WavySeekBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import com.dre698.yuki.player.playback.QueueEntry
import kotlin.math.abs
import com.dre698.yuki.player.i18n.tr

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(song: Song, onExpand: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val controller = LocalContext.current.yuki.controller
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
        // Square bottom corners: the nav bar docks flush underneath.
        shape = RoundedCornerShape(topStart = if (compact) 28.dp else 32.dp, topEnd = if (compact) 28.dp else 32.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        color = scheme.secondaryContainer,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column {
            val unit = if (compact) 40.dp else 48.dp
            Row(Modifier.padding(if (compact) 8.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                SongArt(song, Modifier.size(unit), RoundedCornerShape(if (playing) unit / 2 else if (compact) 14.dp else 16.dp))
                Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = scheme.onSecondaryContainer)
                    Text(song.artists.joinToString(", "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
                }
                MorphIconButton(
                    onClick = controller::togglePlay,
                    container = scheme.primary,
                    content = scheme.onPrimary,
                    width = unit,
                    height = unit,
                    restCorner = if (playing) (if (compact) 12.dp else 14.dp) else unit / 2,
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null) }
                Spacer(Modifier.width(if (compact) 2.dp else 6.dp))
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = controller::next) { Icon(Icons.Rounded.SkipNext, tr("Next"), tint = scheme.onSecondaryContainer) }
            }
            LinearWavyProgressIndicator(
                progress = { if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = if (compact) 6.dp else 8.dp),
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
    onLyricsOpenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.yuki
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
    val showPreview by settings.lyricsPreview.flow.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showLyrics) { onLyricsOpenChange(showLyrics) }
    DisposableEffect(Unit) { onDispose { onLyricsOpenChange(false) } }
    var showArtists by remember { mutableStateOf(false) }
    var showPlayback by remember { mutableStateOf(false) }
    val speedNow by controller.speed.collectAsStateWithLifecycle()
    val sleepAt by controller.sleepEndsAt.collectAsStateWithLifecycle()
    val sleepSong by controller.sleepAfterSong.collectAsStateWithLifecycle()
    var showLyricsMenu by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(false) }
    var immersiveOff by rememberSaveable { mutableStateOf(false) }
    var touchTick by remember { mutableIntStateOf(0) }
    var lastTouch by remember { mutableLongStateOf(0L) }
    val lyricsSynced = (lyricsUi as? LyricsUi.Ready)?.lyrics?.synced == true
    var staticLyrics by rememberSaveable { mutableStateOf(false) }
    val lyricsPage = remember { SeekableTransitionState(showLyrics) }
    var draggingBack by remember { mutableStateOf(false) }
    LaunchedEffect(showLyrics) {
        lyricsPage.animateTo(showLyrics)
        draggingBack = false
    }
    PredictiveSeekBack(
        state = lyricsPage,
        enabled = showLyrics,
        from = true,
        to = false,
        onDragging = { draggingBack = it },
        onBack = { showLyrics = false },
    )

    LaunchedEffect(showLyrics, immersiveEnabled, immersiveOff, lyricsSynced, staticLyrics, touchTick, timeoutSec) {
        if (showLyrics && immersiveEnabled && !immersiveOff && lyricsSynced && !staticLyrics) {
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
        targetValue = if (playing) 28.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "artCorner",
    )
    val artScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "artScale",
    )
    val lyricsScale by animateFloatAsState(if (immersive) 1.2f else 1f, spring(stiffness = Spring.StiffnessLow), label = "lyricsScale")

    Box(
        modifier
            .fillMaxSize()
            .background(scheme.primaryContainer)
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
        CompositionLocalProvider(LocalContentColor provides scheme.onPrimaryContainer, LocalLyricsThrottle provides showLyricsMenu) {
        rememberTransition(lyricsPage, label = "lyricsSlide").AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val slide = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
                if (targetState) {
                    (slideInVertically(slide) { it } togetherWith ExitTransition.KeepUntilTransitionsFinished)
                        .apply { targetContentZIndex = 1f }
                } else {
                    val out = if (draggingBack) tween<IntOffset>(300, easing = LinearEasing) else slide
                    (EnterTransition.None togetherWith slideOutVertically(out) { it })
                        .apply { targetContentZIndex = -1f }
                }
            },
        ) { lyricsOpen ->
        if (lyricsOpen) {
            // Lyrics fill the screen and fade out as they pass behind the title pill and the controls.
            var topPx by remember { mutableIntStateOf(0) }
            var bottomPx by remember { mutableIntStateOf(0) }
            val s = song
            // Sideways swipes skip songs; vertical drags still scroll the lyrics.
            val skipX = remember { Animatable(0f) }
            val skipThreshold = with(LocalDensity.current) { 80.dp.toPx() }
            val skipDrag = rememberDraggableState { d -> scope.launch { skipX.snapTo(skipX.value + d) } }
            Box(
                Modifier.fillMaxSize().background(scheme.primaryContainer).draggable(
                    state = skipDrag,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { v ->
                        val dx = skipX.value
                        if (dx < -skipThreshold || v < -1800f) controller.next()
                        else if (dx > skipThreshold || v > 1800f) controller.skipPrevious()
                        scope.launch { skipX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)) }
                    },
                ),
            ) {
                if (s != null) {
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer {
                                translationX = skipX.value * 0.6f
                                alpha = 1f - (abs(skipX.value) / 900f).coerceAtMost(0.5f)
                            }
                            .edgeFade({ topPx }, { bottomPx })
                            .padding(horizontal = 24.dp),
                    ) {
                        LyricsBlock(s, playing, staticLyrics, lyricsScale, topPx, bottomPx, onChooseFile = { picker.launch(arrayOf("*/*")) })
                    }
                }
                Column(
                    // The bars take the touches, so a tap cannot seek to a line hidden behind them.
                    Modifier.align(Alignment.TopStart).fillMaxWidth().onSizeChanged { topPx = it.height }
                        .pointerInput(Unit) { detectTapGestures { } }
                        .statusBarsPadding().padding(horizontal = 24.dp),
                ) {
                    AnimatedVisibility(
                        visible = !immersive,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column {
                            if (s != null) NowPlayingPill(s, onClick = { showLyrics = false })
                            Text(
                                (lyricsUi as? LyricsUi.Ready)?.lyrics?.provider.orEmpty(),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomPx = it.height }
                        .pointerInput(Unit) { detectTapGestures { } }
                        .navigationBarsPadding().padding(horizontal = 24.dp),
                ) {
                    AnimatedVisibility(
                        visible = !immersive,
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
                    ) {
                        LyricsControls(
                            playing = playingState,
                            synced = lyricsSynced,
                            static = staticLyrics,
                            onStatic = { staticLyrics = it },
                            onBack = { showLyrics = false },
                            onMore = { showLyricsMenu = true },
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MorphIconButton(onClick = onCollapse, container = scheme.onPrimary, content = scheme.primary, width = 48.dp, height = 48.dp) {
                        Icon(Icons.Rounded.KeyboardArrowDown, tr("Collapse"))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(tr("Now Playing"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            song?.album.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                        )
                    }
                    val tuned = speedNow != 1f || sleepAt != null || sleepSong
                    MorphIconButton(
                        onClick = { showPlayback = true },
                        container = if (tuned) scheme.secondary else scheme.onPrimary,
                        content = if (tuned) scheme.onSecondary else scheme.primary,
                        width = 48.dp,
                        height = 48.dp,
                    ) {
                        Icon(Icons.Rounded.Tune, tr("Playback"))
                    }
                    Spacer(Modifier.width(8.dp))
                    MorphIconButton(onClick = { onShowQueueChange(true) }, container = scheme.onPrimary, content = scheme.primary, width = 56.dp, height = 48.dp, restCorner = 16.dp) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, tr("Queue"))
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    val s = song
                    if (s != null) {
                        ArtCarousel(s, artCorner, artScale)
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SongSwitcher(song, Modifier.weight(1f).padding(end = 12.dp)) { shown ->
                        val names = shown?.artists.orEmpty()
                        Column(Modifier.fillMaxWidth()) {
                            Text(shown?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                            Text(
                                names.joinToString(", "),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (names.size > 1) showArtists = true
                                        else names.firstOrNull()?.let(onOpenArtist)
                                    },
                            )
                        }
                    }
                    MorphIconButton(onClick = { showLyrics = true }, container = scheme.onPrimary, content = scheme.primary) {
                        Icon(Icons.Rounded.LyricsIcon, tr("Lyrics"))
                    }
                }

                val previewSong = song
                if (showPreview && previewSong != null) {
                    LyricsPreview(previewSong, onClick = { showLyrics = true }, modifier = Modifier.padding(top = 4.dp))
                } else {
                    Spacer(Modifier.height(8.dp))
                }
                SeekSection(song)

                Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    MorphIconButton(onClick = controller::previous, container = scheme.primary, content = scheme.onPrimary, modifier = Modifier.weight(1f), height = 88.dp) {
                        Icon(Icons.Rounded.SkipPrevious, tr("Previous"), Modifier.size(32.dp))
                    }
                    MorphIconButton(
                        onClick = controller::togglePlay,
                        container = scheme.tertiary,
                        content = scheme.onTertiary,
                        modifier = Modifier.weight(1f),
                        height = 88.dp,
                        restCorner = if (playingState) 28.dp else 44.dp,
                    ) {
                        Icon(if (playingState) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playingState) tr("Pause") else tr("Play"), Modifier.size(40.dp))
                    }
                    MorphIconButton(onClick = controller::next, container = scheme.primary, content = scheme.onPrimary, modifier = Modifier.weight(1f), height = 88.dp) {
                        Icon(Icons.Rounded.SkipNext, tr("Next"), Modifier.size(32.dp))
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(scheme.onPrimary)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ToggleSegment(shuffle, controller::toggleShuffle, position = -1) { Icon(Icons.Rounded.Shuffle, tr("Shuffle")) }
                    ToggleSegment(repeat != Player.REPEAT_MODE_OFF, controller::cycleRepeat) {
                        Icon(if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, tr("Repeat"))
                    }
                    val s = song
                    if (s != null) {
                        val playlists by app.playlists.playlists.collectAsStateWithLifecycle()
                        val localFav = playlists.any { it.id == PlaylistStore.FAVORITES_ID && s.id in it.songIds }
                        // A YouTube Music song also follows the like on the signed-in account.
                        val vid = s.videoId
                        val loggedIn by app.yt.auth.loggedIn.collectAsStateWithLifecycle()
                        val liked by app.yt.liked.collectAsStateWithLifecycle()
                        val synced = vid != null && loggedIn
                        LaunchedEffect(synced) { if (synced) runCatching { app.yt.ensureLiked() } }
                        val favorite = if (vid != null && synced) vid in liked else localFav
                        ToggleSegment(favorite, onClick = {
                            val target = !favorite
                            val flipLocal = localFav != target
                            if (flipLocal) app.playlists.toggleFavorite(s.id, tr("Favorites"))
                            if (vid != null && synced) scope.launch {
                                runCatching { app.yt.setLiked(vid, target) }.onFailure {
                                    if (flipLocal) app.playlists.toggleFavorite(s.id, tr("Favorites"))
                                    Toast.makeText(context, tr("Couldn't update the like on YouTube Music"), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }, position = 1) {
                            Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, tr("Favorite"))
                        }
                    }
                }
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
            FilledIconButton(onClick = { immersive = false; touchTick++ }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, tr("Show controls"))
            }
        }
    }

    if (showQueue) {
        AlbumTheme(song, ColorSpec.SpecVersion.SPEC_2025) { QueueSheet(onDismiss = { onShowQueueChange(false) }) }
    }
    if (showPlayback) PlaybackSheet(onDismiss = { showPlayback = false })
    if (showArtists) {
        ArtistPickerSheet(
            artists = song?.artists.orEmpty(),
            onDismiss = { showArtists = false },
            onPick = { showArtists = false; onOpenArtist(it) },
        )
    }
    val current = song
    if (showLyricsMenu && current != null) {
        AlbumTheme(current, ColorSpec.SpecVersion.SPEC_2025) {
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
}

/** Fades content out towards the top and bottom edges, over the areas covered by the overlaid bars. */
private fun Modifier.edgeFade(top: () -> Int, bottom: () -> Int): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val h = size.height
            if (h <= 0f) return@drawWithContent
            val soft = 40.dp.toPx()
            val t = top().toFloat()
            val b = bottom().toFloat()
            val topEnd = ((t + soft) / h).coerceAtMost(0.45f)
            val bottomStart = (1f - (b + soft) / h).coerceAtLeast(0.55f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    topEnd * 0.6f to Color.Black.copy(alpha = 0.2f),
                    topEnd to Color.Black,
                    bottomStart to Color.Black,
                    bottomStart + (1f - bottomStart) * 0.4f to Color.Black.copy(alpha = 0.2f),
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }

@Composable
private fun RowScope.ToggleSegment(active: Boolean, onClick: () -> Unit, position: Int = 0, icon: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MorphIconButton(
        onClick = onClick,
        // Inactive segments are a lighter step of the group color, which matches the prev/next icons.
        container = if (active) scheme.secondary else scheme.primary.copy(alpha = 0.16f).compositeOver(scheme.onPrimary),
        content = if (active) scheme.onSecondary else scheme.onSurface,
        modifier = Modifier.weight(1f),
        height = 56.dp,
        restCorner = if (active) 28.dp else 14.dp,
        // Outer ends of the group stay fully round so they follow the container.
        restCornerStart = if (active || position < 0) 28.dp else 14.dp,
        restCornerEnd = if (active || position > 0) 28.dp else 14.dp,
        icon = icon,
    )
}

@Composable
private fun NowPlayingPill(song: Song, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(40.dp), color = scheme.onPrimary, contentColor = scheme.onPrimaryContainer, modifier = Modifier.padding(top = 8.dp)) {
        Row(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            SongArt(song, Modifier.size(48.dp), RoundedCornerShape(24.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Text(
                    song.artists.joinToString(", "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun LyricsControls(
    playing: Boolean,
    synced: Boolean,
    static: Boolean,
    onStatic: (Boolean) -> Unit,
    onBack: () -> Unit,
    onMore: () -> Unit,
) {
    val controller = LocalContext.current.yuki.controller
    val position by controller.positionMs.collectAsStateWithLifecycle()
    val duration by controller.durationMs.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MorphIconButton(
                onClick = controller::togglePlay,
                container = scheme.tertiary,
                content = scheme.onTertiary,
                width = 72.dp,
                height = 72.dp,
                restCorner = if (playing) 22.dp else 36.dp,
            ) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) tr("Pause") else tr("Play"), Modifier.size(34.dp))
            }
            Spacer(Modifier.width(12.dp))
            Surface(shape = RoundedCornerShape(36.dp), color = scheme.onPrimary, modifier = Modifier.weight(1f)) {
                WavySeekBar(
                    progress = if (duration > 0) position.toFloat() / duration else 0f,
                    isPlaying = playing,
                    onSeek = { f -> controller.seekTo((f * duration).toLong()) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = scheme.primary,
                    trackColor = scheme.primary.copy(alpha = 0.3f),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MorphIconButton(onClick = onBack, container = scheme.onPrimary, content = scheme.primary, width = 52.dp, height = 52.dp) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back"))
            }
            if (synced) {
                listOf(false to tr("Synced"), true to tr("Static")).forEach { (value, label) ->
                    val selected = static == value
                    MorphIconButton(
                        onClick = { onStatic(value) },
                        container = if (selected) scheme.primary else scheme.onPrimary,
                        content = if (selected) scheme.onPrimary else scheme.primary,
                        modifier = Modifier.weight(1f),
                        height = 52.dp,
                        restCorner = if (selected) 26.dp else 12.dp,
                    ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            MorphIconButton(onClick = onMore, container = scheme.onPrimary, content = scheme.primary, width = 52.dp, height = 52.dp) {
                Icon(Icons.Rounded.MoreVert, tr("Lyrics options"))
            }
        }
    }
}

/**
 * The same chip for a streamed song, e.g. "44.1 kHz • 891 kbps • FLAC". The decoder's sample rate and codec
 * win; the bitrate is the one the source stated or that was measured from the file size, since the decoder
 * rarely knows it for lossless audio. Null until the player has opened the song.
 */
private fun streamInfo(song: Song, live: LiveAudio?): String? {
    val videoId = song.videoId ?: return null
    if (live == null || live.mediaId != song.id.toString()) return null
    val source = QualityResolver.formatOf(videoId)
    val rate = (live.sampleRate ?: source?.sampleRateHz)?.let { "%.1f kHz".format(java.util.Locale.ROOT, it / 1000f) }
    val kbps = source?.kbps ?: live.bitrate?.div(1000)
    var codec = when (val mime = live.mime?.removePrefix("audio/")) {
        null -> source?.codec
        "flac" -> "FLAC"
        "alac" -> "ALAC"
        "opus" -> "OPUS"
        "vorbis" -> "VORBIS"
        "mpeg" -> "MP3"
        "mp4a-latm" -> "AAC"
        "raw" -> "WAV"
        else -> mime.uppercase(java.util.Locale.ROOT)
    }
    val depth = source?.bitDepth
    if (codec != null && source?.lossless == true && depth != null && depth > 16) codec = "$codec $depth-bit"
    return listOfNotNull(rate, kbps?.takeIf { it > 0 }?.let { "$it kbps" }, codec).joinToString(" • ").ifEmpty { null }
}

/** Sample rate, bitrate and codec of a local file, e.g. "44.1 kHz • 785 kbps • FLAC". */
private fun audioInfo(context: Context, song: Song): String? {
    if (song.videoId != null) return null
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(context, song.uri, null)
        val format = (0 until extractor.trackCount)
            .map(extractor::getTrackFormat)
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?: return null
        val rate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            "%.1f kHz".format(java.util.Locale.ROOT, format.getInteger(MediaFormat.KEY_SAMPLE_RATE) / 1000f)
        } else null
        // Lossless files rarely declare a bitrate, so fall back to file size over duration.
        val size = song.path?.let { java.io.File(it).length() } ?: 0L
        val bps = when {
            format.containsKey(MediaFormat.KEY_BIT_RATE) -> format.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
            song.durationMs > 0 -> size * 8000 / song.durationMs
            else -> 0L
        }
        val codec = when (val mime = format.getString(MediaFormat.KEY_MIME).orEmpty().removePrefix("audio/")) {
            "mpeg" -> "MP3"
            "mp4a-latm" -> "AAC"
            "raw" -> song.path?.substringAfterLast('.', "")?.uppercase(java.util.Locale.ROOT)?.ifEmpty { null } ?: "PCM"
            else -> mime.uppercase(java.util.Locale.ROOT)
        }
        listOfNotNull(rate, if (bps > 0) "${bps / 1000} kbps" else null, codec).joinToString(" • ")
    } catch (e: Exception) {
        null
    } finally {
        extractor.release()
    }
}

@Composable
private fun SeekSection(song: Song?) {
    val context = LocalContext.current
    val controller = context.yuki.controller
    val position by controller.positionMs.collectAsStateWithLifecycle()
    val duration by controller.durationMs.collectAsStateWithLifecycle()
    val playing by controller.isPlaying.collectAsStateWithLifecycle()
    val showInfo by context.yuki.settings.showFileInfo.flow.collectAsStateWithLifecycle()
    val live by controller.audioFormat.collectAsStateWithLifecycle()
    val localInfo by produceState<String?>(null, song?.id, showInfo) {
        value = null
        if (showInfo) value = song?.let { withContext(Dispatchers.IO) { audioInfo(context, it) } }
    }
    // Streamed songs are read from memory (the decoder's format plus what the source said), so no IO is needed.
    val info = if (song?.videoId != null) {
        remember(song.id, live, showInfo) { if (showInfo) streamInfo(song, live) else null }
    } else {
        localInfo
    }
    Column(Modifier.fillMaxWidth()) {
        WavySeekBar(
            progress = if (duration > 0) position.toFloat() / duration else 0f,
            isPlaying = playing,
            onSeek = { f -> controller.seekTo((f * duration).toLong()) },
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(formatTime(position), style = MaterialTheme.typography.labelMedium)
            info?.let {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f), contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                    Text(it, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Text(formatTime(duration), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LyricsBlock(
    song: Song,
    playing: Boolean,
    static: Boolean,
    textScale: Float,
    topInsetPx: Int,
    bottomInsetPx: Int,
    onChooseFile: () -> Unit,
) {
    val app = LocalContext.current.yuki
    // Loading and message states sit between the bars that overlay the page, not on the screen centre.
    val density = LocalDensity.current
    val barInsets = Modifier.padding(top = with(density) { topInsetPx.toDp() }, bottom = with(density) { bottomInsetPx.toDp() })
    val ui by app.lyrics.state.collectAsStateWithLifecycle()
    LaunchedEffect(song.id) { app.lyrics.ensure(song) }
    val settings = app.settings
    val showTranslation by settings.showTranslation.flow.collectAsStateWithLifecycle()
    val showRomanization by settings.showRomanization.flow.collectAsStateWithLifecycle()
    val blurLyrics by settings.blurLyrics.flow.collectAsStateWithLifecycle()
    val blurStrength by settings.blurStrength.flow.collectAsStateWithLifecycle()
    val alignPref by settings.lyricsAlign.flow.collectAsStateWithLifecycle()
    val lyricsSize by settings.lyricsSize.flow.collectAsStateWithLifecycle()
    val offset by app.lyrics.offsetMs.collectAsStateWithLifecycle()
    val offsetState = rememberUpdatedState(offset)
    val syncMs by settings.lyricsSyncMs.flow.collectAsStateWithLifecycle()
    val syncState = rememberUpdatedState(syncMs)
    val position = remember { { app.controller.livePosition() + offsetState.value + syncState.value } }
    val align = when (alignPref) {
        "center" -> TextAlign.Center
        "end" -> TextAlign.End
        else -> TextAlign.Start
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (val state = ui) {
                is LyricsUi.Ready -> LyricsPane(
                    lyrics = remember(state.lyrics, static) {
                        val l = state.lyrics
                        if (static) Lyrics(l.lines, false, l.instrumental, l.provider) else l
                    },
                    positionMs = position,
                    isPlaying = playing,
                    onSeek = { app.controller.seekTo((it - offsetState.value).coerceAtLeast(0L)) },
                    showTranslation = showTranslation,
                    showRomanization = showRomanization,
                    blurInactive = blurLyrics,
                    blurStrength = blurStrength / 100f,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    align = align,
                    textScale = textScale * lyricsSize / 100f,
                )
                LyricsUi.Idle, LyricsUi.Loading -> Box(Modifier.fillMaxSize().then(barInsets), contentAlignment = Alignment.Center) { LoadingIndicator() }
                LyricsUi.NotFound, LyricsUi.Error -> Column(Modifier.fillMaxSize().then(barInsets), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(
                        if (state == LyricsUi.Error) tr("Couldn't load lyrics. Check your connection.") else tr("No lyrics found."),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    // Same pairs as the controls around this page: primary on onPrimary for the main action,
                    // the reverse for the quiet one, so both follow the cover's palette.
                    val scheme = MaterialTheme.colorScheme
                    Button(
                        shapes = ButtonDefaults.shapes(),
                        onClick = { app.lyrics.refetch(song) },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    ) { Text(tr("Search again")) }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = onChooseFile,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = scheme.onPrimary, contentColor = scheme.primary),
                    ) { Text(tr("Choose file")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistPickerSheet(artists: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PredictiveBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

private enum class QueueState { Played, Current, Upcoming }

/** The queue in play order: what already played (dimmed), the current song as a pill, then what comes next. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(onDismiss: () -> Unit) {
    val controller = LocalContext.current.yuki.controller
    val entries by controller.queueOrder.collectAsStateWithLifecycle()
    val index by controller.queueIndex.collectAsStateWithLifecycle()
    val shuffle by controller.shuffle.collectAsStateWithLifecycle()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val cur = entries.indexOfFirst { it.window == index }
    val played = if (cur > 0) entries.subList(0, cur) else emptyList()
    val upcoming = if (cur >= 0) entries.subList(cur + 1, entries.size) else entries
    val total = entries.sumOf { it.song.durationMs }

    PredictiveBottomSheet(onDismiss = onDismiss, fillHeight = true) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(tr("Queue"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(
                buildString {
                    append("${entries.size} ${tr("songs")}")
                    if (total > 0) append(" · ${formatTime(total)}")
                    if (shuffle) append(" · ${tr("Shuffle")}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        // Open with the playing song at the top, the played ones just above it.
        val start = if (played.isEmpty()) 0 else played.size + 1
        val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
        // Dragging reorders this copy only; the player is told once, when the finger lifts.
        val local = remember(upcoming) { upcoming.toMutableStateList() }
        val upcomingNow by rememberUpdatedState(upcoming)
        val localNow by rememberUpdatedState(local)
        var dragKey by remember { mutableStateOf<String?>(null) }
        var dragY by remember { mutableFloatStateOf(0f) }
        LazyColumn(state = state, contentPadding = PaddingValues(bottom = navInset + 16.dp)) {
            if (played.isNotEmpty()) {
                item(key = "played-label") { QueueLabel(tr("Played")) }
                itemsIndexed(played, key = { _, e -> "p${e.window}" }) { i, e ->
                    QueueRow(e, groupShape(i, played.size), QueueState.Played, { controller.skipTo(e.window) }, null, Modifier.animateItem())
                }
            }
            if (cur >= 0) {
                item(key = "now-label") { QueueLabel(tr("Now playing")) }
                item(key = "now") {
                    QueueRow(entries[cur], RoundedCornerShape(36.dp), QueueState.Current, { controller.skipTo(entries[cur].window) }, null, Modifier.animateItem())
                }
            }
            if (local.isNotEmpty()) {
                item(key = "up-label") { QueueLabel("${tr("Up next")} · ${local.size}") }
                itemsIndexed(local, key = { _, e -> "u${e.window}" }) { i, e ->
                    val key = "u${e.window}"
                    val dragging = dragKey == key
                    val shape = groupShape(i, local.size)
                    val remove = { controller.removeFromQueue(e.window) }
                    // In shuffle the list is the shuffled order, which a move would not follow; no handle there.
                    val handle = if (shuffle) null else Modifier.pointerInput(key) {
                        val finish = {
                            val from = upcomingNow.indexOfFirst { it.window == e.window }
                            val to = localNow.indexOfFirst { it.window == e.window }
                            dragKey = null
                            dragY = 0f
                            if (from >= 0 && to >= 0 && from != to) controller.moveInQueue(e.window, upcomingNow[to].window)
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragKey = key
                                dragY = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragY += amount.y
                                val at = localNow.indexOfFirst { it.window == e.window }
                                val size = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.size ?: 0
                                if (at >= 0 && size > 0) {
                                    if (dragY > size && at < localNow.lastIndex) {
                                        localNow.add(at + 1, localNow.removeAt(at))
                                        dragY -= size
                                    } else if (dragY < -size && at > 0) {
                                        localNow.add(at - 1, localNow.removeAt(at))
                                        dragY += size
                                    }
                                }
                            },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() },
                        )
                    }
                    // Swipe either way to drop a song from the queue; the neighbours slide up to close the gap.
                    // The dragged row follows the finger, so it skips the placement animation.
                    SwipeToRemove(
                        shape,
                        onRemove = { remove() },
                        modifier = if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = dragY } else Modifier.animateItem(),
                    ) {
                        QueueRow(e, shape, QueueState.Upcoming, { controller.skipTo(e.window) }, { remove() }, dragHandle = handle)
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueLabel(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    shape: Shape,
    state: QueueState,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
    dragHandle: Modifier? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val current = state == QueueState.Current
    val dim = if (state == QueueState.Played) 0.55f else 1f
    val title = if (current) scheme.onSecondaryContainer else scheme.onSurface
    val sub = if (current) scheme.onSecondaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(shape)
            .background(if (current) scheme.secondaryContainer else scheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = if (onRemove != null) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongArt(
            entry.song,
            Modifier.size(52.dp).alpha(dim),
            RoundedCornerShape(if (current) 26.dp else 16.dp),
            px = 128,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.song.title,
                color = title.copy(alpha = dim),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                entry.song.artists.joinToString(", "),
                color = sub.copy(alpha = sub.alpha * dim),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (dragHandle != null) {
            Icon(
                Icons.Rounded.DragHandle,
                tr("Reorder"),
                dragHandle.padding(horizontal = 8.dp).size(24.dp),
                tint = scheme.onSurfaceVariant,
            )
        }
        if (onRemove != null) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onRemove) { Icon(Icons.Rounded.Close, tr("Remove from queue")) }
        }
    }
}

/** Swipe a row sideways to remove it; the red track grows under the row as it moves. */
@Composable
private fun SwipeToRemove(shape: Shape, onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onRemove()
            value != SwipeToDismissBoxValue.Settled
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val dir = state.dismissDirection
            if (dir != SwipeToDismissBoxValue.Settled) {
                val progress = state.progress.coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 1.dp)
                        .clip(shape)
                        .background(scheme.errorContainer.copy(alpha = 0.4f + 0.6f * progress))
                        .padding(horizontal = 24.dp),
                    contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        tr("Remove from queue"),
                        Modifier.graphicsLayer {
                            val k = 0.6f + 0.4f * progress
                            scaleX = k
                            scaleY = k
                        },
                        tint = scheme.onErrorContainer,
                    )
                }
            }
        },
    ) { content() }
}
