package com.dre698.yuki.player.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import com.dre698.yuki.player.ui.components.ButtonMorph
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The pieces the mini player and the full player share; each one travels from its mini spot to its full spot while the player opens. */
enum class MorphPart { Title, Artist, Seek, Play, Next, Prev, Preview, Labels }

/** How a piece is resized on the way: text and buttons keep their proportions, the seek bar stretches. */
enum class MorphMode { Text, Button, Bar, Move }

/** Where each shared piece sits on screen in the mini player and in the full player. */
@Stable
class MorphSpots {
    val mini = mutableStateMapOf<MorphPart, Rect>()
    val full = mutableStateMapOf<MorphPart, Rect>()
    /** The mini player's own font sizes (sp) and the corner of its play button (px), so the full player can start from the same look. */
    val miniSp = mutableStateMapOf<MorphPart, Float>()
    val miniCorner = mutableStateMapOf<MorphPart, Float>()
}

/** Reports this piece's bounds; put it before [morphFromMini] so the bounds are the untransformed ones. */
internal fun Modifier.morphSpot(into: MutableMap<MorphPart, Rect>, part: MorphPart): Modifier =
    onGloballyPositioned { into[part] = it.boundsInRoot() }

/** Draws a full-player piece at its mini-player spot when [progress] is 0 and at its own spot when it is 1. */
internal fun Modifier.morphFromMini(
    spots: MorphSpots,
    part: MorphPart,
    mode: MorphMode,
    progress: () -> Float,
    /** Text: the font size (sp) it has in the full player, to scale from the mini player's size. */
    fullSp: Float = 0f,
    /** Bar: how far the drawn bar is inset from the measured bounds on each side. */
    inset: Dp = 0.dp,
): Modifier =
    graphicsLayer {
        val f = progress().coerceIn(0f, 1f)
        val from = spots.mini[part]
        val to = spots.full[part]
        if (f >= 1f) return@graphicsLayer
        // Spots not measured yet (first frame): stay hidden instead of flashing at the final position.
        if (from == null || to == null || from.isEmpty || to.isEmpty) {
            alpha = 0f
            return@graphicsLayer
        }
        val inv = 1f - f
        when (mode) {
            MorphMode.Text -> {
                // Same size as the mini text at the start, anchored at its left edge.
                val sp = spots.miniSp[part] ?: 0f
                val k0 = if (fullSp > 0f && sp > 0f) sp / fullSp else from.height / to.height
                val k = k0 * inv + f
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
            MorphMode.Move -> {
                // Only travels; the button reshapes itself (see ButtonMorph).
                translationX = (from.center.x - to.center.x) * inv
                translationY = (from.center.y - to.center.y) * inv
            }
            MorphMode.Bar -> {
                // The drawn bar is narrower than the box around it; scale so the bar itself lands on the mini bar.
                val drawn = (to.width - 2f * inset.toPx()).coerceAtLeast(1f)
                val k = from.width / drawn * inv + f
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                scaleX = k
                scaleY = k
                translationX = (from.center.x - to.center.x) * inv
                translationY = (from.center.y - to.center.y) * inv
            }
        }
    }

private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

/**
 * For pieces the mini player does not have: invisible until the player is [from] open, fully there at [to].
 * [dy] is how far below (or above, if negative) it starts, [scaleFrom] the size it grows from.
 */
internal fun Modifier.morphEnter(progress: () -> Float, from: Float, to: Float, dy: Dp = 0.dp, scaleFrom: Float = 1f): Modifier =
    graphicsLayer {
        val t = smooth(((progress() - from) / (to - from)).coerceIn(0f, 1f))
        alpha = t
        translationY = (1f - t) * dy.toPx()
        val s = scaleFrom + (1f - scaleFrom) * t
        scaleX = s
        scaleY = s
    }

/** Like [morphEnter], but the piece slides out sideways from behind [anchor] (a piece that is already there). */
internal fun Modifier.morphEmerge(spots: MorphSpots, part: MorphPart, anchor: MorphPart, progress: () -> Float, from: Float, to: Float): Modifier =
    graphicsLayer {
        val t = smooth(((progress() - from) / (to - from)).coerceIn(0f, 1f))
        alpha = t
        val s = 0.6f + 0.4f * t
        scaleX = s
        scaleY = s
        val own = spots.full[part]
        val a = spots.full[anchor]
        if (own != null && a != null) translationX = (a.center.x - own.center.x) * (1f - t)
    }

/** A piece that waits off screen ([dx] to the right, [dy] down; negative goes left or up) and slides to its place between [from] and [to]. */
internal fun Modifier.morphSlide(progress: () -> Float, from: Float, to: Float, dx: Dp = 0.dp, dy: Dp = 0.dp): Modifier =
    graphicsLayer {
        val t = smooth(((progress() - from) / (to - from)).coerceIn(0f, 1f))
        translationX = (1f - t) * dx.toPx()
        translationY = (1f - t) * dy.toPx()
    }

/** Blends the piece's colour from [miniColor] (at the start) into its own: only text and icon pixels change colour. */
internal fun Modifier.morphTint(miniColor: Color, progress: () -> Float): Modifier =
    graphicsLayer {
        // Only while it travels is the piece drawn through its own layer.
        compositingStrategy = if (progress() < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val a = 1f - progress().coerceIn(0f, 1f)
        if (a > 0f) drawRect(miniColor.copy(alpha = a), blendMode = BlendMode.SrcAtop)
    }

/** For [morphFromMini] on a button that reshapes itself: the look it starts from and how it changes. */
internal fun morphButton(
    spots: MorphSpots,
    part: MorphPart,
    progress: () -> Float,
    miniContainer: Color,
    miniContent: Color,
    miniIconScale: Float,
): () -> ButtonMorph? = {
    val f = progress().coerceIn(0f, 1f)
    val from = spots.mini[part]
    val to = spots.full[part]
    if (f >= 1f || from == null || to == null || from.isEmpty || to.isEmpty) {
        null
    } else {
        ButtonMorph(f, from.width, from.height, spots.miniCorner[part] ?: (from.height / 2f), miniContainer, miniContent, miniIconScale)
    }
}

/** Grows out of the gap between two mini player pieces: it follows the middle of the gap as the pieces move apart and fades in between [from] and [to]. */
internal fun Modifier.morphGap(spots: MorphSpots, part: MorphPart, above: MorphPart, below: MorphPart, progress: () -> Float, from: Float, to: Float): Modifier =
    graphicsLayer {
        val f = progress().coerceIn(0f, 1f)
        alpha = smooth(((f - from) / (to - from)).coerceIn(0f, 1f))
        val own = spots.full[part]
        val a = spots.mini[above]
        val b = spots.mini[below]
        if (own != null && a != null && b != null) translationY = ((a.bottom + b.top) / 2f - own.center.y) * (1f - f)
    }

/** Slides out from under a mini player piece ([anchor]) and follows it while it moves, fading in between [from] and [to]. */
internal fun Modifier.morphTrail(spots: MorphSpots, part: MorphPart, anchor: MorphPart, progress: () -> Float, from: Float, to: Float): Modifier =
    graphicsLayer {
        val f = progress().coerceIn(0f, 1f)
        alpha = smooth(((f - from) / (to - from)).coerceIn(0f, 1f))
        val own = spots.full[part]
        val a = spots.mini[anchor]
        if (own != null && a != null) translationY = (a.bottom - own.center.y) * (1f - f)
    }
