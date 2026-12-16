package com.dre698.nadeko.player.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.BoolPref
import com.dre698.nadeko.player.data.Song
import com.dre698.nadeko.player.lyrics.Lyrics
import com.dre698.nadeko.player.nadeko
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.dre698.nadeko.player.i18n.tr

/** PixelPlayer-style lyrics menu: timing, display options, and saving/exporting the lyrics. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsOptionsSheet(
    song: Song,
    lyrics: Lyrics?,
    immersiveTempDisabled: Boolean,
    onImmersiveTempDisabled: (Boolean) -> Unit,
    onChooseFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.nadeko
    val settings = app.settings
    val scope = rememberCoroutineScope()
    val offset by app.lyrics.offsetMs.collectAsStateWithLifecycle()
    val align by settings.lyricsAlign.flow.collectAsStateWithLifecycle()
    val immersiveEnabled by settings.immersiveLyrics.flow.collectAsStateWithLifecycle()
    val size by settings.lyricsSize.flow.collectAsStateWithLifecycle()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            app.lyrics.export(song, uri) { ok ->
                Toast.makeText(context, if (ok) tr("Lyrics exported") else tr("Export failed"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Stop the fully expanded sheet right below the status bar.
        modifier = Modifier.statusBarsPadding(),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(tr("Lyrics"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                lyrics?.provider?.takeIf { it.isNotEmpty() } ?: tr("No lyrics loaded"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (lyrics?.synced == true) {
                SectionLabel(tr("Timing"))
                Row(
                    Modifier.fillMaxWidth().height(52.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(-500 to "−0.5", -100 to "−0.1").forEach { (d, label) ->
                        NudgeButton(label, Modifier.weight(1f)) { app.lyrics.setOffset(song, offset + d) }
                    }
                    NudgeButton(
                        if (offset == 0) "0s" else "%+.1fs".format(java.util.Locale.ROOT, offset / 1000f),
                        Modifier.weight(1.3f),
                        highlighted = offset != 0,
                    ) { app.lyrics.setOffset(song, 0) }
                    listOf(100 to "+0.1", 500 to "+0.5").forEach { (d, label) ->
                        NudgeButton(label, Modifier.weight(1f)) { app.lyrics.setOffset(song, offset + d) }
                    }
                }
                Text(
                    tr("Positive shows lines earlier, negative later. Saved per song."),
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionLabel(tr("Display"))
            if (lyrics?.hasTranslation == true) {
                val translator by app.lyrics.translator.collectAsStateWithLifecycle()
                ToggleRow(tr("Translation"), translator ?: tr("From the lyrics source"), settings.showTranslation)
            }
            if (lyrics?.hasRomanization == true) ToggleRow(tr("Romanization"), null, settings.showRomanization)
            ToggleRow(tr("Blur inactive lines"), null, settings.blurLyrics)
            ToggleRow(tr("Keep screen on"), tr("While lyrics are open"), settings.keepScreenOnLyrics)
            if (immersiveEnabled && lyrics?.synced == true) {
                Row(
                    Modifier.fillMaxWidth().clickable { onImmersiveTempDisabled(!immersiveTempDisabled) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Immersive mode"), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("Hide the controls after a while. Off for this session only."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = !immersiveTempDisabled, onCheckedChange = { onImmersiveTempDisabled(!it) })
                }
            }
            Text(tr("Alignment"), modifier = Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("start" to tr("Left"), "center" to tr("Center"), "end" to tr("Right")).forEach { (key, label) ->
                    FilterChip(selected = align == key, onClick = { settings.lyricsAlign.set(key) }, label = { Text(label) })
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Lyrics size"), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("$size%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // 70% to 150% in steps of 10.
            Slider(
                value = size.toFloat(),
                onValueChange = { settings.lyricsSize.set((it / 10f).roundToInt() * 10) },
                valueRange = 70f..150f,
                steps = 7,
            )

            ActionItem(Icons.Rounded.Translate, tr("Translate lyrics"), tr("Translate to the app language")) {
                onDismiss()
                app.lyrics.translate(song) { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
            }

            SectionLabel(tr("Lyrics file"))
            ActionItem(Icons.Rounded.Save, tr("Save lyrics"), tr("Keep them for good; clearing the cache won't remove them")) {
                app.lyrics.keep(song) { ok ->
                    Toast.makeText(context, if (ok) tr("Lyrics saved") else tr("Nothing to save"), Toast.LENGTH_SHORT).show()
                }
            }
            ActionItem(Icons.Rounded.IosShare, tr("Export as file"), tr("Write the lyrics as .ttml or .lrc")) {
                scope.launch {
                    val ext = app.lyrics.rawExtension(song)
                    if (ext == null) {
                        Toast.makeText(context, tr("Nothing to export"), Toast.LENGTH_SHORT).show()
                    } else {
                        exporter.launch("${song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")}.$ext")
                    }
                }
            }
            ActionItem(Icons.Rounded.FileOpen, tr("Choose file"), tr(".ttml, .lrc or .txt")) { onDismiss(); onChooseFile() }
            ActionItem(Icons.Rounded.Refresh, tr("Search again"), tr("Look the lyrics up online once more")) { onDismiss(); app.lyrics.refetch(song) }
            ActionItem(Icons.Rounded.Delete, tr("Remove saved lyrics"), null) { onDismiss(); app.lyrics.clear(song) }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun NudgeButton(text: String, modifier: Modifier, highlighted: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = CircleShape,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (highlighted) scheme.primary else scheme.secondaryContainer,
            contentColor = if (highlighted) scheme.onPrimary else scheme.onSecondaryContainer,
        ),
    ) { Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, pref: BoolPref) {
    val checked by pref.flow.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().clickable { pref.set(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = { pref.set(it) })
    }
}

@Composable
private fun ActionItem(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
