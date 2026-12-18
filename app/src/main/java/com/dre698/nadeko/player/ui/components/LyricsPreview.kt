package com.dre698.nadeko.player.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.lyrics.LyricsUi
import com.dre698.nadeko.player.nadeko
import kotlinx.coroutines.delay

/**
 * One-line lyrics preview shown on the player page above the seek bar: the line being sung now (or a short
 * status), tap to open the full lyrics. Keeps a fixed height so changing lines never moves the controls.
 */
@Composable
fun LyricsPreview(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val app = LocalContext.current.nadeko
    val ui by app.lyrics.state.collectAsStateWithLifecycle()
    val offset by app.lyrics.offsetMs.collectAsStateWithLifecycle()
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
    LaunchedEffect(lyrics, playing, offset) {
        if (lyrics == null || !lyrics.synced) return@LaunchedEffect
        while (true) {
            index = lyrics.indexAt(app.controller.livePosition() + offset)
            delay(if (playing) 100 else 250)
        }
    }

    val text: String = when {
        !requested || ui == LyricsUi.Idle || ui == LyricsUi.Loading -> tr("Loading lyrics…")
        ui == LyricsUi.NotFound || ui == LyricsUi.Error -> tr("No lyrics found.")
        lyrics == null -> ""
        lyrics.instrumental -> tr("Instrumental")
        !lyrics.synced -> lyrics.lines.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
        else -> lyrics.lines.getOrNull(index)?.text?.takeIf { it.isNotBlank() } ?: "♪"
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
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (slideInVertically { it / 3 } + fadeIn()) togetherWith (slideOutVertically { -it / 3 } + fadeOut())
            },
            label = "lyricsPreview",
        ) { line ->
            Text(
                text = line,
                color = color.copy(alpha = if (dim) 0.55f else 0.9f),
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
