package com.dre698.yuki.player.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** The pieces the mini player and the full player share; each one travels from its mini spot to its full spot while the player opens. */
enum class MorphPart { Title, Artist, Seek, Play, Next }

/** How a piece is resized on the way: text and buttons keep their proportions, the seek bar stretches. */
enum class MorphMode { Text, Button, Bar }

/** Where each shared piece sits on screen in the mini player and in the full player. */
@Stable
class MorphSpots {
    val mini = mutableStateMapOf<MorphPart, Rect>()
    val full = mutableStateMapOf<MorphPart, Rect>()
}

/** Reports this piece's bounds; put it before [morphFromMini] so the bounds are the untransformed ones. */
internal fun Modifier.morphSpot(into: MutableMap<MorphPart, Rect>, part: MorphPart): Modifier =
    onGloballyPositioned { into[part] = it.boundsInRoot() }

/** Draws a full-player piece at its mini-player spot when [progress] is 0 and at its own spot when it is 1. */
internal fun Modifier.morphFromMini(spots: MorphSpots, part: MorphPart, mode: MorphMode, progress: () -> Float): Modifier =
    graphicsLayer {
        val f = progress().coerceIn(0f, 1f)
        val from = spots.mini[part]
        val to = spots.full[part]
        if (f >= 1f || from == null || to == null || from.isEmpty || to.isEmpty) return@graphicsLayer
        val inv = 1f - f
        when (mode) {
            MorphMode.Text -> {
                // Same size as the mini text at the start, anchored at its left edge.
                val k = from.height / to.height * inv + f
                transformOrigin = TransformOrigin(0f, 0.5f)
                scaleX = k
                scaleY = k
                translationX = (from.left - to.left) * inv
                translationY = (from.center.y - to.center.y) * inv
            }
            MorphMode.Button -> {
                val k = from.height / to.height * inv + f
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                scaleX = k
                scaleY = k
                translationX = (from.center.x - to.center.x) * inv
                translationY = (from.center.y - to.center.y) * inv
            }
            MorphMode.Bar -> {
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                scaleX = from.width / to.width * inv + f
                scaleY = from.height / to.height * inv + f
                translationX = (from.center.x - to.center.x) * inv
                translationY = (from.center.y - to.center.y) * inv
            }
        }
    }
