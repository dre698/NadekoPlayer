package com.dre698.yuki.player.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How a button looks while it travels from the mini player: [t] 0 is the mini player's look (a box of [width] x [height]
 * pixels, [corner] pixels round, in [container] with [content] icons at [iconScale] of their size), 1 is its own.
 */
class ButtonMorph(
    val t: Float,
    val width: Float,
    val height: Float,
    val corner: Float,
    val container: Color,
    val content: Color,
    val iconScale: Float,
)

/**
 * Expressive button: its corners morph and it squishes on press. [restCorner] can change with state
 * (e.g. play pill -> pause squircle) and the change is animated with a springy spec.
 */
@Composable
fun MorphIconButton(
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 56.dp,
    restCorner: Dp = height / 2,
    restCornerStart: Dp = restCorner,
    restCornerEnd: Dp = restCorner,
    pressedCorner: Dp = 14.dp,
    morph: (() -> ButtonMorph?)? = null,
    icon: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val cornerStart by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCornerStart,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "cornerStart",
    )
    val cornerEnd by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCornerEnd,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "cornerEnd",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    Box(
        modifier = modifier
            .size(width, height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (morph == null) {
                    Modifier
                        .clip(RoundedCornerShape(topStart = cornerStart, topEnd = cornerEnd, bottomEnd = cornerEnd, bottomStart = cornerStart))
                        .background(container)
                } else {
                    // Drawn by hand so the box, its corners and its colour can change shape on the way without relayout.
                    Modifier.drawBehind {
                        val m = morph()
                        val t = m?.t ?: 1f
                        val w = if (m != null) lerp(m.width, size.width, t) else size.width
                        val h = if (m != null) lerp(m.height, size.height, t) else size.height
                        val cs = if (m != null) lerp(m.corner, cornerStart.toPx(), t) else cornerStart.toPx()
                        val ce = if (m != null) lerp(m.corner, cornerEnd.toPx(), t) else cornerEnd.toPx()
                        val color = if (m != null) lerp(m.container, container, t) else container
                        // The buttons that morph have equal corners, so one radius is enough.
                        drawRoundRect(
                            color = color,
                            topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f),
                            size = Size(w, h),
                            cornerRadius = CornerRadius((cs + ce) / 2f),
                        )
                    }
                },
            )
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (morph == null) {
                icon()
            } else {
                Box(
                    Modifier
                        .graphicsLayer {
                            val m = morph()
                            val sc = if (m != null) lerp(m.iconScale, 1f, m.t) else 1f
                            scaleX = sc
                            scaleY = sc
                            compositingStrategy = if (m != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                        }
                        .drawWithContent {
                            drawContent()
                            val m = morph()
                            if (m != null) drawRect(m.content.copy(alpha = 1f - m.t), blendMode = BlendMode.SrcAtop)
                        },
                ) { icon() }
            }
        }
    }
}
