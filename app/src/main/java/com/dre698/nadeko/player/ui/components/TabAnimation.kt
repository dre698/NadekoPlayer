package com.dre698.nadeko.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.dre698.nadeko.player.nadeko
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A tab drawn as a pill, after PixelPlayer: it fills with [selectedColor] when open, bounces once on selection and
 * nudges its direct neighbours sideways.
 */
@Composable
fun TabAnimation(
    modifier: Modifier = Modifier,
    index: Int,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    onSelectedColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    onUnselectedColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
    title: String,
    selectedIndex: Int,
    onClick: () -> Unit,
    transformOrigin: TransformOrigin = TransformOrigin.Center,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val settings = LocalContext.current.nadeko.settings
    val isSelected = index == selectedIndex
    val scale = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    var animatedOnce by remember { mutableStateOf(false) }
    val spec = tween<Float>(durationMillis = 250, easing = FastOutSlowInEasing)

    val background by animateColorAsState(
        if (isSelected) selectedColor else unselectedColor,
        tween(durationMillis = 200),
        label = "Tab background $title",
    )
    val contentColor by animateColorAsState(
        if (isSelected) onSelectedColor else onUnselectedColor,
        tween(durationMillis = 200),
        label = "Tab content $title",
    )

    // Only real selection changes animate, not the first composition.
    LaunchedEffect(selectedIndex) {
        if (!animatedOnce) {
            animatedOnce = true
            scale.snapTo(1f)
            offsetX.snapTo(0f)
            return@LaunchedEffect
        }
        if (isSelected) {
            offsetX.snapTo(0f)
            launch {
                scale.animateTo(1.05f, spec)
                scale.animateTo(1f, spec)
            }
        } else {
            scale.snapTo(1f)
            val distance = index - selectedIndex
            if (abs(distance) == 1) {
                val dir = if (distance > 0) 1 else -1
                launch {
                    offsetX.animateTo(12f * dir, spec)
                    offsetX.animateTo(0f, spec)
                }
            } else {
                offsetX.snapTo(0f)
            }
        }
    }

    Tab(
        modifier = modifier
            .padding(5.dp)
            .graphicsLayer {
                scaleX = scale.value
                translationX = offsetX.value
                this.transformOrigin = transformOrigin
            }
            .clip(CircleShape)
            .background(background, RoundedCornerShape(50)),
        selected = isSelected,
        text = content,
        onClick = {
            if (settings.hapticFeedback.flow.value) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        selectedContentColor = contentColor,
        unselectedContentColor = contentColor,
    )
}
