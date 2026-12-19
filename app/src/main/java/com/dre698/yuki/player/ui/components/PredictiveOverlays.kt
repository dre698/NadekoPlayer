package com.dre698.yuki.player.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/*
 * Sheets and dialogs drawn inside the app window instead of ModalBottomSheet / AlertDialog.
 * Those two live in their own window, which the back gesture cannot animate. An overlay in this
 * window can follow the gesture (same approach as PixelPlayer's queue and lyrics sheets).
 * Place them in a full-screen parent.
 */

@OptIn(ExperimentalMaterial3Api::class)
/** A bottom sheet that slides in, can be dragged down, and shrinks away with the back gesture. */
@Composable
fun PredictiveBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** True to take the whole height below the status bar, false to wrap the content. */
    fillHeight: Boolean = false,
    /** How dark the area behind the sheet gets once it is fully open. */
    scrimAlpha: Float = 0.4f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hidden = remember { Animatable(1f) }
    val back = remember { Animatable(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableFloatStateOf(1f) }
    val dismiss by rememberUpdatedState(onDismiss)

    fun close() {
        scope.launch {
            hidden.animateTo(1f, tween(250))
            dismiss()
        }
    }

    suspend fun settle(velocity: Float) {
        if (dragPx > height * 0.25f || (dragPx > 0f && velocity > 1200f)) {
            hidden.snapTo((dragPx / height).coerceIn(0f, 1f))
            dragPx = 0f
            close()
        } else {
            animate(dragPx, 0f, animationSpec = tween(200)) { v, _ -> dragPx = v }
        }
    }

    // Pulling down on content that is already at the top drags the sheet instead.
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || dragPx <= 0f) return Offset.Zero
                val used = maxOf(available.y, -dragPx)
                dragPx += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                dragPx += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragPx <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    LaunchedEffect(Unit) {
        // Let the first frames compose and lay out the content before sliding in, or the start of the slide stutters.
        withFrameNanos { }
        withFrameNanos { }
        hidden.animateTo(0f, tween(300))
    }

    PredictiveBackHandler { events ->
        try {
            events.collect { back.snapTo(it.progress) }
            close()
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f, tween(200)) }
        }
    }

    Box(modifier.fillMaxSize()) {
        // Scrim; tapping it closes the sheet.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val open = (1f - hidden.value - dragPx / height).coerceIn(0f, 1f) * (1f - back.value)
                    drawRect(Color.Black, alpha = scrimAlpha * open)
                }
                .pointerInput(Unit) { detectTapGestures { close() } },
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .statusBarsPadding()
                .padding(top = 8.dp)
                .onSizeChanged { height = it.height.toFloat().coerceAtLeast(1f) }
                .graphicsLayer {
                    val b = back.value
                    val scale = 1f - 0.1f * b
                    scaleX = scale
                    scaleY = scale
                    translationY = hidden.value * size.height + dragPx + b * 80.dp.toPx()
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .nestedScroll(nested),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .draggable(
                            rememberDraggableState { dragPx = (dragPx + it).coerceAtLeast(0f) },
                            Orientation.Vertical,
                            onDragStopped = { settle(it) },
                        ),
                    contentAlignment = Alignment.Center,
                ) { BottomSheetDefaults.DragHandle() }
                content()
            }
        }
    }
}

/** A centred dialog that fades in and shrinks away with the back gesture. */
@Composable
fun PredictiveDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    val back = remember { Animatable(0f) }
    val dismiss by rememberUpdatedState(onDismiss)

    fun close() {
        scope.launch {
            shown.animateTo(0f, tween(180))
            dismiss()
        }
    }

    LaunchedEffect(Unit) { shown.animateTo(1f, tween(220)) }

    PredictiveBackHandler { events ->
        try {
            events.collect { back.snapTo(it.progress) }
            close()
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f, tween(200)) }
        }
    }

    // A real window, so the dialog is never laid out inside the caller (e.g. an unbounded scrolling page, where weight(1f) collapses to 0).
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = 0.4f * shown.value * (1f - back.value)) }
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Surface(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = (0.9f + 0.1f * shown.value) * (1f - 0.1f * back.value)
                    scaleX = s
                    scaleY = s
                    alpha = shown.value * (1f - 0.3f * back.value)
                },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.padding(24.dp), content = content)
        }
    }
    }
}

/** [PredictiveDialog] laid out like an AlertDialog: title, scrolling body, then the buttons. */
@Composable
fun PredictiveAlertDialog(
    onDismiss: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    PredictiveDialog(onDismiss) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Box(Modifier.weight(1f, fill = false)) { content() }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            dismissButton()
            confirmButton()
        }
    }
}
