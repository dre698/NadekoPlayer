@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.dre698.yuki.player.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.yuki.player.data.formatTime
import com.dre698.yuki.player.i18n.tr
import com.dre698.yuki.player.playback.QueueEntry
import com.dre698.yuki.player.yuki
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.coroutines.cancellation.CancellationException

/**
 * Where the queue sheet is, 0 (hidden) to 1 (open). It is plain state, not an animation, so a finger
 * can move it directly: [dragByPx] puts the sheet exactly under the finger on every touch event and
 * [settle] only runs a spring once the finger lets go (same idea as PixelPlayer's queue sheet).
 */
@Stable
class QueueSheetState(private val scope: CoroutineScope) {
    var open by mutableFloatStateOf(0f)
        private set

    /** Height the sheet travels, set from its measured size. */
    var heightPx by mutableFloatStateOf(0f)

    /** True while the full player is up, so the sheet is already laid out when the first drag arrives. */
    var armed by mutableStateOf(false)

    private var job: Job? = null

    /** Moves the sheet by [upPx] (positive = up) right now and stops any running animation. */
    fun dragByPx(upPx: Float) {
        job?.cancel()
        open = (open + upPx / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    fun animateTo(target: Float, velocity: Float = 0f) {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = open,
                targetValue = target,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            ) { v, _ -> open = v.coerceIn(0f, 1f) }
            open = target
        }
    }

    /** Lets go at [velocityPx] (px/s, positive = down) and picks open or closed. */
    fun settle(velocityPx: Float, fromOpen: Boolean) {
        val target = when {
            velocityPx < -700f -> 1f
            velocityPx > 700f -> 0f
            fromOpen -> if (open > 0.7f) 1f else 0f
            else -> if (open > 0.25f) 1f else 0f
        }
        animateTo(target, -velocityPx / heightPx.coerceAtLeast(1f))
    }

    fun reset() {
        job?.cancel()
        open = 0f
    }
}

private enum class QueueState { Played, Current, Upcoming }

private data class QItem(val entry: QueueEntry, val key: String)

/** The queue in play order: what already played (dimmed), the current song as a pill, then what comes next. */
@Composable
internal fun QueueSheet(state: QueueSheetState) {
    val app = LocalContext.current.yuki
    val controller = app.controller
    val entries by controller.queueOrder.collectAsStateWithLifecycle()
    val index by controller.queueIndex.collectAsStateWithLifecycle()
    val shuffle by controller.shuffle.collectAsStateWithLifecycle()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val visible by remember { derivedStateOf { state.open > 0f } }
    var back by remember { mutableFloatStateOf(0f) }

    // Keys follow the song, not its position, so a moved row keeps its identity and slides instead of popping.
    val items = remember(entries) {
        val seen = HashMap<Long, Int>()
        entries.map { e ->
            val n = seen[e.song.id] ?: 0
            seen[e.song.id] = n + 1
            QItem(e, "${e.song.id}#$n")
        }
    }
    val cur = items.indexOfFirst { it.entry.window == index }
    val played = if (cur > 0) items.subList(0, cur) else emptyList()
    val upcoming = if (cur >= 0) items.subList(cur + 1, items.size) else items
    val total = entries.sumOf { it.song.durationMs }

    PredictiveBackHandler(enabled = visible) { events ->
        try {
            events.collect { back = it.progress }
            state.animateTo(0f)
            scope.launch { animate(back, 0f, animationSpec = tween(250)) { v, _ -> back = v } }
        } catch (e: CancellationException) {
            scope.launch { animate(back, 0f, animationSpec = tween(200)) { v, _ -> back = v } }
        }
    }

    // Pulling down on a list that is already at its top drags the sheet, and the sheet follows the finger.
    val nested = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || state.open >= 1f) return Offset.Zero
                val up = minOf(-available.y, (1f - state.open) * state.heightPx)
                state.dragByPx(up)
                return Offset(0f, -up)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                state.dragByPx(-available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.open <= 0f || state.open >= 1f) return Velocity.Zero
                state.settle(available.y, fromOpen = true)
                return available
            }
        }
    }
    val headerDrag = rememberDraggableState { px -> state.dragByPx(-px) }

    Box(Modifier.fillMaxSize()) {
        // Scrim; tapping it closes the sheet.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = 0.4f * state.open * (1f - back)) }
                .then(if (visible) Modifier.pointerInput(Unit) { detectTapGestures { state.animateTo(0f) } } else Modifier),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 8.dp)
                .onSizeChanged { state.heightPx = it.height.toFloat().coerceAtLeast(1f) }
                .graphicsLayer {
                    val s = 1f - 0.1f * back
                    scaleX = s
                    scaleY = s
                    translationY = (1f - state.open) * size.height + back * 80.dp.toPx()
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .nestedScroll(nested),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                // Handle and title: dragging here moves the sheet with the finger.
                Column(
                    Modifier.draggable(
                        headerDrag,
                        Orientation.Vertical,
                        onDragStopped = { state.settle(it, fromOpen = true) },
                    ),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { BottomSheetDefaults.DragHandle() }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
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
                }

                // Open with the playing song at the top, the played ones just above it.
                val start = if (played.isEmpty()) 0 else played.size + 1
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
                // The sheet stays composed while the player is up, so jump to the playing song each time it starts to open.
                val startNow by rememberUpdatedState(start)
                LaunchedEffect(visible) { if (visible) listState.scrollToItem(startNow) }
                // Dragging reorders this copy only; the player is told once, when the finger lifts.
                val local = remember(upcoming) { upcoming.toMutableStateList() }
                val upcomingNow by rememberUpdatedState(upcoming)
                val localNow by rememberUpdatedState(local)
                val reorder = rememberReorderableLazyListState(listState) { from, to ->
                    val a = localNow.indexOfFirst { it.key == from.key }
                    val b = localNow.indexOfFirst { it.key == to.key }
                    if (a >= 0 && b >= 0 && a != b) {
                        localNow.add(b, localNow.removeAt(a))
                        if (app.settings.hapticFeedback.flow.value) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                LazyColumn(state = listState, contentPadding = PaddingValues(bottom = navInset + 16.dp)) {
                    if (played.isNotEmpty()) {
                        item(key = "played-label") { QueueLabel(tr("Played")) }
                        itemsIndexed(played, key = { _, q -> q.key }) { i, q ->
                            QueueRow(q.entry, groupShape(i, played.size), QueueState.Played, { controller.skipTo(q.entry.window) }, null, Modifier.animateItem())
                        }
                    }
                    if (cur >= 0) {
                        item(key = "now-label") { QueueLabel(tr("Now playing")) }
                        item(key = "now") {
                            QueueRow(items[cur].entry, RoundedCornerShape(36.dp), QueueState.Current, { controller.skipTo(items[cur].entry.window) }, null, Modifier.animateItem())
                        }
                    }
                    if (local.isNotEmpty()) {
                        item(key = "up-label") { QueueLabel("${tr("Up next")} · ${local.size}") }
                        itemsIndexed(local, key = { _, q -> q.key }) { i, q ->
                            ReorderableItem(reorder, key = q.key, enabled = !shuffle) { dragging ->
                                val lift by animateFloatAsState(if (dragging) 1f else 0f, label = "queueLift")
                                val shape = groupShape(i, local.size)
                                val remove = { controller.removeFromQueue(q.entry.window) }
                                // In shuffle the list is the shuffled order, which a move would not follow; no handle there.
                                val handle: Modifier? = if (shuffle) null else Modifier.draggableHandle(
                                    onDragStarted = {
                                        if (app.settings.hapticFeedback.flow.value) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragStopped = {
                                        val from = upcomingNow.indexOfFirst { it.key == q.key }
                                        val to = localNow.indexOfFirst { it.key == q.key }
                                        if (from >= 0 && to >= 0 && from != to) {
                                            controller.moveInQueue(q.entry.window, upcomingNow[to].entry.window)
                                        }
                                    },
                                )
                                // Swipe either way to drop a song from the queue; the neighbours slide up to close the gap.
                                SwipeToRemove(
                                    shape,
                                    onRemove = { remove() },
                                    modifier = Modifier.graphicsLayer {
                                        val s = 1f + 0.02f * lift
                                        scaleX = s
                                        scaleY = s
                                    },
                                ) {
                                    QueueRow(q.entry, shape, QueueState.Upcoming, { controller.skipTo(q.entry.window) }, { remove() }, dragHandle = handle, lifted = lift)
                                }
                            }
                        }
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
    lifted: Float = 0f,
) {
    val scheme = MaterialTheme.colorScheme
    val current = state == QueueState.Current
    val dim = if (state == QueueState.Played) 0.55f else 1f
    val title = if (current) scheme.onSecondaryContainer else scheme.onSurface
    val sub = if (current) scheme.onSecondaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant
    val container = if (current) scheme.secondaryContainer else lerp(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, lifted)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(shape)
            .background(container)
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
            // The handle drags right away on touch, no long press.
            IconButton(onClick = {}, modifier = dragHandle.size(40.dp)) {
                Icon(Icons.Rounded.DragHandle, tr("Reorder"), tint = scheme.onSurfaceVariant)
            }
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
