@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import com.dre698.nadeko.player.ui.components.PredictiveAlertDialog
import com.dre698.nadeko.player.ui.components.RemovableChip
import com.dre698.nadeko.player.ui.components.ExpressiveTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.IconButtonDefaults
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import android.widget.Toast
import androidx.compose.ui.draw.clip
import com.dre698.nadeko.player.ui.components.ChoiceGroup
import com.dre698.nadeko.player.ui.components.CollapsingPage
import com.dre698.nadeko.player.ui.components.ExpressiveSwitch
import com.dre698.nadeko.player.ui.components.segment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dre698.nadeko.player.data.ArtistSplit
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.BuildConfig
import com.dre698.nadeko.player.data.ArtistImages
import com.dre698.nadeko.player.data.BoolPref
import com.dre698.nadeko.player.data.StringPref
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.stream.AudioQuality

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    bottomPadding: Dp,
    onOpenArtistSeparators: () -> Unit,
    onOpenExcludedFolders: () -> Unit,
    onOpenLyricsSourceOrder: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenStreamingSources: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val app = context.nadeko
    val settings = app.settings

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(settings.exportJson().toByteArray()) } != null
            }.getOrDefault(false)
            Toast.makeText(context, tr(if (ok) "Settings exported" else "Export failed"), Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (text != null && settings.importJson(text)) {
                Toast.makeText(context, tr("Settings restored. Restarting…"), Toast.LENGTH_SHORT).show()
                restartApp(context)
            } else {
                Toast.makeText(context, tr("Import failed"), Toast.LENGTH_SHORT).show()
            }
        }
    }
    var confirmReset by remember { mutableStateOf(false) }
    if (confirmReset) {
        PredictiveAlertDialog(
            onDismiss = { confirmReset = false },
            title = tr("Reset all settings?"),
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                    confirmReset = false
                    if (settings.reset()) restartApp(context)
                }) { Text(tr("Reset")) }
            },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmReset = false }) { Text(tr("Cancel")) } },
        ) {
            Text(tr("Every setting goes back to its default, including the AI key. Your library and history are kept."))
        }
    }

    CollapsingPage(tr("Settings"), onBack) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section(tr("Language")) {
            val language by settings.language.flow.collectAsStateWithLifecycle()
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    tr("App language and lyrics translation"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                ChoiceGroup(listOf("en" to "English", "id" to "Bahasa Indonesia"), language) { settings.language.set(it) }
            }
        }

        Section(tr("Appearance")) {
            val themeMode by settings.themeMode.flow.collectAsStateWithLifecycle()
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("App theme"), fontWeight = FontWeight.SemiBold)
                Text(
                    tr("Follow the system or force light or dark"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                ChoiceGroup(
                    listOf("system" to tr("System"), "light" to tr("Light"), "dark" to tr("Dark")),
                    themeMode,
                ) { settings.themeMode.set(it) }
            }
            SwitchRow(tr("Pure black"), tr("Use black backgrounds in the dark theme"), settings.amoledBlack)
            SwitchRow(tr("Compact bars"), tr("A smaller navigation bar and mini player"), settings.compactBars)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow(tr("Wallpaper colors"), tr("Take the accent color from your wallpaper"), settings.dynamicColor)
            }
            SwitchRow(tr("Album colors in player"), tr("Tint the player with colors from the cover"), settings.albumTheme)
            val paletteKey by settings.albumPalette.flow.collectAsStateWithLifecycle()
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Color style"), fontWeight = FontWeight.SemiBold)
                Text(
                    tr("How strongly the cover colors show in the player"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                ChoiceGroup(
                    listOf("tonal_spot" to "Tonal Spot", "vibrant" to "Vibrant", "expressive" to "Expressive", "fruit_salad" to "Fruit Salad"),
                    paletteKey,
                    perRow = 2,
                ) { settings.albumPalette.set(it) }
            }
        }

        Section(tr("Library")) {
            ActionRow(tr("Excluded folders"), tr("Hide songs from chosen folders"), onOpenExcludedFolders)
        }

        Section(tr("Player")) {
            SwitchRow(tr("Cover carousel"), tr("Show the previous and next covers beside the current one"), settings.coverCarousel)
            SwitchRow(tr("Immersive lyrics"), tr("Hide the controls while lyrics are open and idle"), settings.immersiveLyrics)
            val immersive by settings.immersiveLyrics.flow.collectAsStateWithLifecycle()
            AnimatedVisibility(immersive) {
                val timeout by settings.immersiveTimeout.flow.collectAsStateWithLifecycle()
                Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text(tr("Immersive delay"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.padding(top = 8.dp))
                    ChoiceGroup(listOf(3, 5, 8, 12).map { it to "${it}s" }, timeout) { settings.immersiveTimeout.set(it) }
                }
            }
            SwitchRow(tr("Lyrics preview"), tr("Show the current line above the seek bar"), settings.lyricsPreview)
            SwitchRow(tr("Keep screen on"), tr("While lyrics are open"), settings.keepScreenOnLyrics)
            SwitchRow(tr("File info"), tr("Show sample rate, bitrate and codec under the seek bar"), settings.showFileInfo)
        }

        Section(tr("Playback")) {
            SwitchRow(tr("Pause on unplug"), tr("Pause when headphones are unplugged or Bluetooth disconnects"), settings.pauseOnUnplug)
            SwitchRow(tr("Skip silence"), tr("Skip quiet parts at the start, middle and end of songs"), settings.skipSilence)
            ActionRow(tr("Equalizer"), tr("Shape the sound with a seven-band equalizer"), onOpenEqualizer)
        }

        Section(tr("Streaming")) {
            QualityPicker(tr("Wi-Fi quality"), settings.qualityWifi, AudioQuality.LOSSLESS)
            QualityPicker(tr("Mobile data quality"), settings.qualityCellular, AudioQuality.MEDIUM)
            val addons by app.addons.flow.collectAsStateWithLifecycle()
            ActionRow(
                tr("Lossless sources"),
                if (addons.isEmpty()) tr("Add an addon server to stream lossless") else "${addons.count { it.enabled }}/${addons.size} ${tr("active")}",
                onOpenStreamingSources,
            )
        }

        Section(tr("Behavior")) {
            SwitchRow(tr("Haptic feedback"), tr("Vibrate lightly when switching tabs"), settings.hapticFeedback)
        }

        Section(tr("Lyrics")) {
            SwitchRow(tr("Fetch lyrics online"), tr("Look up lyrics automatically when none are saved"), settings.fetchOnline)
            ActionRow(tr("Lyrics source priority"), tr("Choose which lyrics source is tried first"), onOpenLyricsSourceOrder)
            SwitchRow(tr("Prefer word-synced lyrics"), tr("Try TTML sources first for per-word timing"), settings.preferTtml)
            SwitchRow(tr("Avoid censored lyrics"), tr("Prefer sources without masked words like ****. Clear the lyrics cache to refetch."), settings.avoidCensored)
            SwitchRow(tr("Show translation"), tr("Translated to the app language automatically"), settings.showTranslation)
            SwitchRow(tr("Show romanization"), tr("Written in Latin letters for CJK, Cyrillic, Hangul and more"), settings.showRomanization)
            SwitchRow(tr("Online romanization"), tr("Readings for Japanese kanji (uses Google Translate)"), settings.onlineRomanization)
            SwitchRow(tr("Blur inactive lines"), tr("Android 12 and newer"), settings.blurLyrics)
            ActionRow(tr("Clear lyrics cache"), tr("Removes fetched lyrics. Files you chose are kept.")) {
                app.lyrics.clearAllCache {
                    Toast.makeText(context, tr("Lyrics cache cleared"), Toast.LENGTH_SHORT).show()
                }
            }
        }

        Section(tr("AI translation")) {
            val useAi by settings.useAiTranslation.flow.collectAsStateWithLifecycle()
            SwitchRow(tr("Translate with AI"), tr("Off: lyrics are translated with Google Translate"), settings.useAiTranslation)
            if (useAi) {
                val provider by settings.aiProvider.flow.collectAsStateWithLifecycle()
                val model by settings.aiModel.flow.collectAsStateWithLifecycle()
                val key by settings.aiApiKey.flow.collectAsStateWithLifecycle()
                Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    ChoiceGroup(listOf("gemini" to "Gemini", "openai" to "OpenAI-compatible"), if (provider == "openai") "openai" else "gemini") { code ->
                        // A model name of one provider means nothing to the other.
                        if (provider != code) settings.aiModel.set("")
                        settings.aiProvider.set(code)
                    }
                    Spacer(Modifier.padding(top = 8.dp))
                    PrefTextField(tr("API key"), settings.aiApiKey, secret = true)
                    if (key.isBlank()) {
                        Text(
                            tr("Without an API key Google Translate is still used."),
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (provider != "openai") {
                        Spacer(Modifier.padding(top = 8.dp))
                        Text(tr("Gemini model"), fontWeight = FontWeight.SemiBold)
                        ChoiceGroup(
                            listOf(
                                "gemini-3.5-flash-lite" to "3.5 Flash-Lite",
                                "gemini-3.8-flash" to "3.8 Flash",
                                "gemini-4-hydrogen" to "4 Hydrogen",
                                "gemini-4-neon" to "4 Neon",
                                "gemini-4-carbon" to "4 Carbon",
                            ),
                            model.ifBlank { "gemini-3.5-flash-lite" },
                            perRow = 2,
                        ) { settings.aiModel.set(it) }
                    }
                    Spacer(Modifier.padding(top = 8.dp))
                    PrefTextField(tr("Model (optional)"), settings.aiModel)
                    if (provider == "openai") {
                        Spacer(Modifier.padding(top = 8.dp))
                        PrefTextField("Base URL", settings.aiBaseUrl)
                    }
                }
            }
        }

        Section(tr("Artists")) {
            SwitchRow(tr("Artist photos"), tr("Download photos from Deezer"), settings.artistPhotos)
            ActionRow(tr("Artist separators"), tr("How tags with several artists are split"), onOpenArtistSeparators)
            ActionRow(tr("Clear artist photos"), tr("Removes downloaded photos")) {
                ArtistImages.clear(context)
                Toast.makeText(context, tr("Artist photos cleared"), Toast.LENGTH_SHORT).show()
            }
        }

        Section(tr("Backup and reset")) {
            ActionRow(tr("Export settings"), tr("Save your settings to a file. The AI key is not included.")) {
                exportLauncher.launch("nadeko_player_settings.json")
            }
            ActionRow(tr("Import settings"), tr("Restore settings from a backup file. The app restarts.")) {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
            ActionRow(tr("Reset settings"), tr("Back to the defaults. The app restarts.")) { confirmReset = true }
        }

        Section(tr("About")) {
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Nadeko Player", fontWeight = FontWeight.SemiBold)
                Text(
                    "${tr("Version")} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SwitchRow(tr("Check for updates"), tr("Looks for a new version when the app opens"), settings.autoUpdateCheck)
            ActionRow(tr("Check for updates now"), tr("Shows what changed since your version")) { app.updater.check(manual = true) }
        }
        Spacer(Modifier.padding(bottom = bottomPadding))
    }
    }
}

/** Starts the launcher activity again and ends this process, so every setting is read afresh. */
private fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) }
    if (intent != null) context.startActivity(intent)
    Handler(Looper.getMainLooper()).postDelayed({ Runtime.getRuntime().exit(0) }, 300)
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
    )
    Column(
        Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, pref: BoolPref) {
    val checked by pref.flow.collectAsStateWithLifecycle()
    Row(
        Modifier.segment().clickable { pref.set(!checked) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(checked) { pref.set(it) }
    }
}

/** Low, Medium or Lossless for one kind of connection, with what the chosen one costs in data. */
@Composable
private fun QualityPicker(title: String, pref: StringPref, default: AudioQuality) {
    val key by pref.flow.collectAsStateWithLifecycle()
    val current = AudioQuality.fromKey(key, default)
    Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.padding(top = 8.dp))
        ChoiceGroup(AudioQuality.entries.map { it to tr(it.label) }, current) { pref.set(it.key) }
        Text(
            "${tr(current.detail)} · ${current.hourly}",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.segment().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtistSeparatorsScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val settings = LocalContext.current.nadeko.settings
    val chars by settings.artistDelimiters.flow.collectAsStateWithLifecycle()
    val words by settings.artistWordDelimiters.flow.collectAsStateWithLifecycle()
    val fromTitle by settings.artistFromTitle.flow.collectAsStateWithLifecycle()
    var charInput by remember { mutableStateOf("") }
    var wordInput by remember { mutableStateOf("") }
    var sample by remember { mutableStateOf("Artist A feat. Artist B; Artist C") }

    CollapsingPage(tr("Artist separators"), onBack) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section(tr("Characters")) {
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Split wherever one of these appears"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    chars.forEach { d ->
                        RemovableChip("\"$d\"") { settings.artistDelimiters.set(chars - d) }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveTextField(
                        value = charInput,
                        onValueChange = { charInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(tr("e.g. / or &")) },
                    )
                    IconButton(shapes = IconButtonDefaults.shapes(),
                        onClick = {
                            if (charInput.isNotEmpty() && charInput !in chars) settings.artistDelimiters.set(chars + charInput)
                            charInput = ""
                        },
                    ) { Icon(Icons.Rounded.Add, tr("Add")) }
                }
            }
        }

        Section(tr("Words")) {
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Split on these words, with spaces around them"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    words.forEach { w ->
                        RemovableChip(w) { settings.artistWordDelimiters.set(words - w) }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveTextField(
                        value = wordInput,
                        onValueChange = { wordInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(tr("e.g. x or and")) },
                    )
                    IconButton(shapes = IconButtonDefaults.shapes(),
                        onClick = {
                            val w = wordInput.trim()
                            if (w.isNotEmpty() && w !in words) settings.artistWordDelimiters.set(words + w)
                            wordInput = ""
                        },
                    ) { Icon(Icons.Rounded.Add, tr("Add")) }
                }
            }
        }

        Section(tr("Options")) {
            SwitchRow(tr("Featured artists in title"), tr("Also read \"(feat. X)\" from the song title"), settings.artistFromTitle)
            ActionRow(tr("Reset to defaults"), tr("Restore the default separators")) {
                settings.artistDelimiters.reset()
                settings.artistWordDelimiters.reset()
            }
        }

        Section(tr("Preview")) {
            Column(Modifier.segment().padding(horizontal = 20.dp, vertical = 12.dp)) {
                ExpressiveTextField(value = sample, onValueChange = { sample = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                val parts = remember(sample, chars, words, fromTitle) {
                    ArtistSplit.collect(sample, if (fromTitle) sample else "", chars, words, fromTitle)
                }
                Text(
                    parts.joinToString("  •  "),
                    modifier = Modifier.padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.padding(bottom = bottomPadding))
    }
    }
}

@Composable
private fun PrefTextField(label: String, pref: StringPref, secret: Boolean = false) {
    val value by pref.flow.collectAsStateWithLifecycle()
    ExpressiveTextField(
        value = value,
        onValueChange = { pref.set(it) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}
