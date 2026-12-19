package com.dre698.yuki.player.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.i18n.tr
import com.dre698.yuki.player.lyrics.LyricLine
import com.dre698.yuki.player.lyrics.LyricsUi
import com.dre698.yuki.player.yuki
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos

/**
 * One-line lyrics preview shown on the player page above the seek bar: the line being sung now (or a short
 * status), tap to open the full lyrics. Keeps a fixed height so changing lines never moves the controls.
 */
@Composable
fun LyricsPreview(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalContext.current.yuki
    val ui by app.lyrics.state.collectAsStateWithLifecycle()
    val songOffset by app.lyrics.offsetMs.collectAsStateWithLifecycle()
    val syncMs by app.settings.lyricsSyncMs.flow.collectAsStateWithLifecycle()
    val offset = songOffset + syncMs
    val playing by app.controller.isPlaying.collectAsStateWithLifecycle()
    val color = MaterialTheme.colorScheme.onPrimaryContainer

    // The holder may still hold the previous song's lyrics for one frame after a skip.
    var requested by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
        app.lyrics.ensure(song)
        requested = true
    }

    val lyrics = (ui as? LyricsUi.Ready)?.lyrics?.takeIf { requested }
    var index by remember(lyrics) { mutableIntStateOf(-1) }
    // Read only in the draw phase, so the word fill does not recompose every frame.
    val frame = remember(lyrics) { mutableLongStateOf(0L) }
    LaunchedEffect(lyrics, playing, offset) {
        if (lyrics == null || !lyrics.synced) return@LaunchedEffect
        while (true) {
            val p = app.controller.livePosition() + offset
            frame.longValue = p
            val i = lyrics.indexAt(p)
            if (i != index) index = i
            if (playing) withFrameNanos { } else delay(250)
        }
    }

    val line: LyricLine = when {
        !requested || ui == LyricsUi.Idle || ui == LyricsUi.Loading -> LyricLine(0, tr("Loading lyrics…"))
        ui == LyricsUi.NotFound || ui == LyricsUi.Error -> LyricLine(0, tr("No lyrics found."))
        lyrics == null -> LyricLine(0, "")
        lyrics.instrumental -> LyricLine(0, tr("Instrumental"))
        !lyrics.synced -> LyricLine(0, lyrics.lines.firstOrNull { it.text.isNotBlank() }?.text.orEmpty())
        else -> lyrics.lines.getOrNull(index)?.takeIf { it.text.isNotBlank() } ?: LyricLine(0, "♪")
    }
    val dim = lyrics == null || lyrics.instrumental || !lyrics.synced

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = line,
                transitionSpec = {
                    (slideInVertically { it / 3 } + fadeIn()) togetherWith (slideOutVertically { -it / 3 } + fadeOut())
                },
                label = "lyricsPreview",
                modifier = Modifier.weight(1f, fill = false),
            ) { shown ->
                val words = shown.words
                var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                val featherPx = with(LocalDensity.current) { 10.dp.toPx() }
                val base = color.copy(alpha = if (dim) 0.55f else 1f)
                Text(
                    text = shown.text,
                    color = if (words != null && !dim) Color.Transparent else base,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layout = it },
                    modifier = if (words != null && !dim) {
                        Modifier.drawWithContent {
                            drawContent()
                            layout?.let { drawWordFill(it, words, frame.longValue, color, color.copy(alpha = UNSUNG_ALPHA), featherPx) }
                        }
                    } else Modifier,
                )
            }
            Spacer(Modifier.width(6.dp))
            // Disclosure hint: tapping the line opens the full lyrics.
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = color.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
