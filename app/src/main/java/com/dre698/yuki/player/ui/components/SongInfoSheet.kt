package com.dre698.yuki.player.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.data.TagEditor
import com.dre698.yuki.player.data.formatTime
import com.dre698.yuki.player.i18n.tr
import com.dre698.yuki.player.ui.screens.SongArt
import com.dre698.yuki.player.ui.screens.groupShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** What the audio file itself says about its stream. */
private data class FileInfo(val codec: String?, val sampleRate: Int?, val kbps: Int?, val channels: Int?, val sizeBytes: Long)

private suspend fun loadFileInfo(context: Context, song: Song): FileInfo? = withContext(Dispatchers.IO) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, song.uri, null)
        val format = (0 until extractor.trackCount)
            .map(extractor::getTrackFormat)
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?: return@withContext null
        val size = runCatching {
            context.contentResolver.openFileDescriptor(song.uri, "r")?.use { it.statSize }
        }.getOrNull()?.coerceAtLeast(0L) ?: 0L
        val bps = when {
            format.containsKey(MediaFormat.KEY_BIT_RATE) -> format.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
            song.durationMs > 0 && size > 0 -> size * 8000 / song.durationMs
            else -> 0L
        }
        val codec = when (val mime = format.getString(MediaFormat.KEY_MIME).orEmpty().removePrefix("audio/")) {
            "mpeg" -> "MP3"
            "mp4a-latm" -> "AAC"
            "raw" -> song.path?.substringAfterLast('.', "")?.uppercase(Locale.ROOT)?.ifEmpty { null } ?: "PCM"
            "" -> null
            else -> mime.uppercase(Locale.ROOT)
        }
        FileInfo(
            codec = codec,
            sampleRate = format.takeIf { it.containsKey(MediaFormat.KEY_SAMPLE_RATE) }?.getInteger(MediaFormat.KEY_SAMPLE_RATE),
            kbps = (bps / 1000).toInt().takeIf { it > 0 },
            channels = format.takeIf { it.containsKey(MediaFormat.KEY_CHANNEL_COUNT) }?.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
            sizeBytes = size,
        )
    } catch (e: Exception) {
        null
    } finally {
        extractor.release()
    }
}

private class InfoLine(val icon: ImageVector, val label: String, val value: String, val copy: Boolean = false)

/** Details of one song: tags, the audio stream and where the file is. Tapping the path copies it. */
@Composable
fun SongInfoSheet(song: Song, onDismiss: () -> Unit, onEditTags: ((Song) -> Unit)? = null) {
    val context = LocalContext.current
    val local = song.videoId == null
    val file by produceState<FileInfo?>(null, song.id) { if (local) value = loadFileInfo(context, song) }
    val tags by produceState<TagEditor.Tags?>(null, song.id) { if (local) value = TagEditor(context.applicationContext).read(song) }
    val scheme = MaterialTheme.colorScheme

    val lines = remember(song, file, tags) {
        val t = tags
        val f = file
        buildList {
            add(InfoLine(Icons.Rounded.Album, tr("Album"), song.album))
            t?.albumArtist?.takeIf { it.isNotBlank() }?.let { add(InfoLine(Icons.Rounded.Person, tr("Album artist"), it)) }
            val genre = t?.genre?.takeIf { it.isNotBlank() } ?: song.genre
            if (genre.isNotBlank()) add(InfoLine(Icons.Rounded.Category, tr("Genre"), genre))
            val year = t?.year?.takeIf { it.isNotBlank() } ?: song.year.takeIf { it > 0 }?.toString()
            if (year != null) add(InfoLine(Icons.Rounded.CalendarMonth, tr("Year"), year))
            val trackNo = t?.track?.takeIf { it.isNotBlank() } ?: song.trackNo.takeIf { it > 0 }?.toString()
            val disc = t?.disc?.takeIf { it.isNotBlank() }
            if (trackNo != null || disc != null) {
                add(InfoLine(Icons.Rounded.MusicNote, tr("Track"), listOfNotNull(trackNo, disc?.let { "${tr("Disc")} $it" }).joinToString(" · ")))
            }
            if (song.durationMs > 0) add(InfoLine(Icons.Rounded.Schedule, tr("Duration"), formatTime(song.durationMs)))
            if (!local) add(InfoLine(Icons.Rounded.Info, tr("Source"), "YouTube Music"))
            f?.codec?.let { add(InfoLine(Icons.Rounded.GraphicEq, tr("Format"), it)) }
            f?.sampleRate?.let {
                val channels = f.channels?.let { c -> if (c == 1) tr("Mono") else if (c == 2) tr("Stereo") else "$c ch" }
                add(InfoLine(Icons.Rounded.GraphicEq, tr("Sample rate"), listOfNotNull("%.1f kHz".format(Locale.ROOT, it / 1000f), channels).joinToString(" · ")))
            }
            f?.kbps?.let { add(InfoLine(Icons.Rounded.Speed, tr("Bitrate"), "$it kbps")) }
            f?.sizeBytes?.takeIf { it > 0 }?.let { add(InfoLine(Icons.Rounded.Storage, tr("File size"), Formatter.formatFileSize(context, it))) }
            if (song.addedAt > 0) {
                add(InfoLine(Icons.Rounded.CalendarMonth, tr("Added"), DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(song.addedAt * 1000))))
            }
            song.path?.let { add(InfoLine(Icons.Rounded.Folder, tr("Location"), it, copy = true)) }
        }
    }

    // A window of its own, like the other overlays, so it never depends on where it is called from.
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        PredictiveBottomSheet(onDismiss = onDismiss) {
            val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SongArt(song, Modifier.size(88.dp), RoundedCornerShape(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            song.artists.joinToString(", "),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                FilledTonalButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = { shareSong(context, song) },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Share"))
                }
                if (onEditTags != null && local && song.path != null) {
                    FilledTonalButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = { onEditTags(song) },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Edit tags"))
                    }
                }
                lines.forEachIndexed { i, line ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(groupShape(i, lines.size))
                            .background(scheme.surfaceContainerHigh)
                            .then(
                                if (line.copy) Modifier.clickable {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard.setPrimaryClip(ClipData.newPlainText("path", line.value))
                                    Toast.makeText(context, tr("Copied"), Toast.LENGTH_SHORT).show()
                                } else Modifier,
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(line.icon, null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(line.label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            Text(line.value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
