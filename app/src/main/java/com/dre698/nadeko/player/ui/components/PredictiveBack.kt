package com.dre698.nadeko.player.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** True while the full player covers the pages, so the pages underneath leave the back gesture alone. */
val LocalBackBlocked = compositionLocalOf { false }

/** Drags the transition from [from] to [to] with the back gesture; [onBack] runs when it is let go past the edge. */
@Composable
fun <T> PredictiveSeekBack(
    state: SeekableTransitionState<T>,
    enabled: Boolean,
    from: T,
    to: T,
    onDragging: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled) { events ->
        val start = from
        val end = to
        try {
            events.collect {
                onDragging(true)
                state.seekTo(it.progress, end)
            }
            onBack()
        } catch (e: CancellationException) {
            scope.launch {
                animate(state.fraction, 0f) { value, _ -> launch { state.seekTo(value) } }
                state.snapTo(start)
                onDragging(false)
            }
        }
    }
}

/** For things that just close: returns how far the back gesture has gone, for [predictiveShrink]. */
@Composable
fun rememberBackProgress(enabled: Boolean = true, onBack: () -> Unit): () -> Float {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { progress.snapTo(it.progress) }
            onBack()
            progress.snapTo(0f)
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(0f, tween(200)) }
        }
    }
    return remember { { progress.value } }
}

fun Modifier.predictiveShrink(progress: () -> Float): Modifier = graphicsLayer {
    val p = progress()
    scaleX = 1f - 0.1f * p
    scaleY = 1f - 0.1f * p
    alpha = 1f - 0.3f * p
    shape = RoundedCornerShape(32.dp.toPx() * p)
    clip = p > 0f
}
