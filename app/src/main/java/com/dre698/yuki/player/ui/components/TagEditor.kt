package com.dre698.yuki.player.ui.components

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dre698.yuki.player.data.Song
import com.dre698.yuki.player.data.TagEditor
import com.dre698.yuki.player.i18n.tr
import com.dre698.yuki.player.ui.screens.SongArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Edits the tags and the embedded cover of a song stored on the phone. [onSaved] runs after the file changed. */
@Composable
fun TagEditorDialog(song: Song, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val editor = remember { TagEditor(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var loaded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(song.title) }
    var artist by remember { mutableStateOf(song.artist) }
    var album by remember { mutableStateOf(song.album) }
    var albumArtist by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf(song.genre) }
    var year by remember { mutableStateOf(if (song.year > 0) song.year.toString() else "") }
    var track by remember { mutableStateOf(if (song.trackNo > 0) song.trackNo.toString() else "") }
    var disc by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf<TagEditor.CoverChange>(TagEditor.CoverChange.Keep) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    // What the file really holds wins over what the library showed.
    LaunchedEffect(song.id) {
        editor.read(song)?.let {
            title = it.title.ifBlank { title }
            artist = it.artist
            album = it.album
            albumArtist = it.albumArtist
            genre = it.genre
            year = it.year
            track = it.track
            disc = it.disc
        }
        loaded = true
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) retry++ else saving = false
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val picked = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1200) sample *= 2
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?: return@runCatching null
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    TagEditor.CoverChange.Set(out.toByteArray(), "image/jpeg") to bmp.asImageBitmap()
                }.getOrNull()
            }
            if (picked == null) {
                Toast.makeText(context, tr("Couldn't read that image"), Toast.LENGTH_SHORT).show()
            } else {
                cover = picked.first
                preview = picked.second
            }
        }
    }

    suspend fun save() {
        saving = true
        val tags = TagEditor.Tags(title, artist, album, albumArtist, genre, year, track, disc)
        when (val r = editor.write(song, tags, cover)) {
            TagEditor.SaveResult.Done -> {
                Toast.makeText(context, tr("Tags saved"), Toast.LENGTH_SHORT).show()
                onSaved()
                onDismiss()
            }
            is TagEditor.SaveResult.NeedsPermission -> permission.launch(IntentSenderRequest.Builder(r.sender).build())
            is TagEditor.SaveResult.Failed -> {
                saving = false
                Toast.makeText(context, tr(r.message), Toast.LENGTH_LONG).show()
            }
        }
    }

    // The person allowed the write: try again.
    LaunchedEffect(retry) { if (retry > 0) save() }

    PredictiveAlertDialog(
        onDismiss = { if (!saving) onDismiss() },
        title = tr("Edit tags"),
        confirmButton = {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                enabled = loaded && !saving && title.isNotBlank(),
                onClick = { scope.launch { save() } },
            ) { Text(tr(if (saving) "Saving…" else "Save")) }
        },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), enabled = !saving, onClick = onDismiss) { Text(tr("Cancel")) } },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val shown = preview
                when {
                    shown != null -> Image(
                        shown, null,
                        Modifier.size(88.dp).clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    cover == TagEditor.CoverChange.Remove -> androidx.compose.foundation.layout.Box(
                        Modifier.size(88.dp).clip(RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(tr("No cover"), style = androidx.compose.material3.MaterialTheme.typography.labelMedium) }
                    else -> SongArt(song, Modifier.size(88.dp), RoundedCornerShape(20.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { picker.launch("image/*") }) { Text(tr("Change cover")) }
                    TextButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = { cover = TagEditor.CoverChange.Remove; preview = null },
                    ) { Text(tr("Remove cover")) }
                }
            }
            Spacer(Modifier.height(4.dp))
            ExpressiveTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(tr("Title")) })
            ExpressiveTextField(artist, { artist = it }, Modifier.fillMaxWidth(), label = { Text(tr("Artist")) })
            ExpressiveTextField(album, { album = it }, Modifier.fillMaxWidth(), label = { Text(tr("Album")) })
            ExpressiveTextField(albumArtist, { albumArtist = it }, Modifier.fillMaxWidth(), label = { Text(tr("Album artist")) })
            ExpressiveTextField(genre, { genre = it }, Modifier.fillMaxWidth(), label = { Text(tr("Genre")) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveTextField(year, { year = it }, Modifier.weight(1f), label = { Text(tr("Year")) })
                ExpressiveTextField(track, { track = it }, Modifier.weight(1f), label = { Text(tr("Track")) })
                ExpressiveTextField(disc, { disc = it }, Modifier.weight(1f), label = { Text(tr("Disc")) })
            }
        }
    }
}
