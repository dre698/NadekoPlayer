package com.dre698.nadeko.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Lists shorter than this never show a scroll bar. */
private const val MIN_ITEMS = 15

private fun bubbleText(f: Float, total: Int, headerItems: Int, label: ((Int) -> String?)?): String {
    val i = (f * (total - 1).coerceAtLeast(0)).roundToInt()
    label?.invoke(i)?.let { return it }
    val items = (total - headerItems).coerceAtLeast(1)
    return "${(i - headerItems + 1).coerceIn(1, items)} / $items"
}

/**
 * A scroll bar that appears while scrolling and can be dragged to jump through the list. While it is dragged a
 * bubble shows where it is (the letter of the section, or the position when the order has no letters).
 */
@Composable
private fun ScrollThumb(
    progress: () -> Float,
    scrolling: Boolean,
    enabled: Boolean,
    bottomInset: Dp,
    bubble: (Float) -> String,
    onDrag: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            visible = true
        } else {
            delay(1200)
            visible = false
        }
    }
    val fade by animateFloatAsState(if (visible && enabled) 1f else 0f, tween(200), label = "scrollThumb")
    val currentProgress by rememberUpdatedState(progress)
    val currentDrag by rememberUpdatedState(onDrag)
    if (fade < 0.01f && !dragging) return

    val scheme = MaterialTheme.colorScheme
    val thumbHeight = 72.dp
    BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = bottomInset)) {
        val density = LocalDensity.current
        val trackPx = with(density) { (maxHeight - thumbHeight).toPx() }.coerceAtLeast(1f)
        val shown = if (dragging) dragFraction else progress()
        val y = (shown * trackPx).roundToInt()
        if (dragging) {
            Box(
                Modifier.align(Alignment.TopEnd).offset { IntOffset(0, y) }.height(thumbHeight).padding(end = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = RoundedCornerShape(20.dp), color = scheme.primaryContainer, shadowElevation = 4.dp) {
                    Text(
                        bubble(shown),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = scheme.onPrimaryContainer,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, y) }
                .width(36.dp)
                .height(thumbHeight)
                .graphicsLayer { alpha = if (dragging) 1f else fade }
                .pointerInput(trackPx) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragging = true
                            dragFraction = currentProgress()
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, dy ->
                        change.consume()
                        dragFraction = (dragFraction + dy / trackPx).coerceIn(0f, 1f)
                        currentDrag(dragFraction)
                    }
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .width(if (dragging) 10.dp else 6.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (dragging) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.7f)),
            )
        }
    }
}

/** A [LazyColumn] with a draggable scroll bar. [headerItems] counts items before the first real row. */
@Composable
fun FastScrollLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    bottomInset: Dp = 0.dp,
    headerItems: Int = 0,
    label: ((Int) -> String?)? = null,
    content: LazyListScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val range = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
            val size = info.visibleItemsInfo.firstOrNull()?.size?.coerceAtLeast(1) ?: 1
            ((state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / size.toFloat()) / range).coerceIn(0f, 1f)
        }
    }
    val enabled by remember(state) {
        derivedStateOf { state.layoutInfo.totalItemsCount >= MIN_ITEMS && (state.canScrollForward || state.canScrollBackward) }
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = contentPadding, content = content)
        ScrollThumb(
            progress = { progress },
            scrolling = state.isScrollInProgress,
            enabled = enabled,
            bottomInset = bottomInset,
            bubble = { f -> bubbleText(f, state.layoutInfo.totalItemsCount, headerItems, label) },
            onDrag = { f ->
                val n = state.layoutInfo.totalItemsCount
                if (n > 0) scope.launch { state.scrollToItem((f * (n - 1)).roundToInt()) }
            },
        )
    }
}

/** A [LazyVerticalGrid] with a draggable scroll bar. */
@Composable
fun FastScrollLazyGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    bottomInset: Dp = 0.dp,
    label: ((Int) -> String?)? = null,
    content: LazyGridScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val range = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
            val size = info.visibleItemsInfo.firstOrNull()?.size?.height?.coerceAtLeast(1) ?: 1
            ((state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / size.toFloat()) / range).coerceIn(0f, 1f)
        }
    }
    val enabled by remember(state) {
        derivedStateOf { state.layoutInfo.totalItemsCount >= MIN_ITEMS && (state.canScrollForward || state.canScrollBackward) }
    }
    Box(modifier) {
        LazyVerticalGrid(
            columns, Modifier.fillMaxSize(), state = state, contentPadding = contentPadding,
            verticalArrangement = verticalArrangement, horizontalArrangement = horizontalArrangement, content = content,
        )
        ScrollThumb(
            progress = { progress },
            scrolling = state.isScrollInProgress,
            enabled = enabled,
            bottomInset = bottomInset,
            bubble = { f -> bubbleText(f, state.layoutInfo.totalItemsCount, 0, label) },
            onDrag = { f ->
                val n = state.layoutInfo.totalItemsCount
                if (n > 0) scope.launch { state.scrollToItem((f * (n - 1)).roundToInt()) }
            },
        )
    }
}
