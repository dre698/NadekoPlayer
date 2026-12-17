package com.dre698.nadeko.player.ui.screens

import android.os.Build
import android.widget.Toast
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(bottomPadding: Dp, onOpenArtistSeparators: () -> Unit, onOpenExcludedFolders: () -> Unit) {
    val context = LocalContext.current
    val app = context.nadeko
    val settings = app.settings

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle(tr("Settings"))

        Section(tr("Language")) {
            val language by settings.language.flow.collectAsStateWithLifecycle()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    tr("App language and lyrics translation"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "id" to "Bahasa Indonesia").forEach { (code, name) ->
                        FilterChip(
                            selected = language == code,
                            onClick = { settings.language.set(code) },
                            label = { Text(name) },
                        )
                    }
                }
            }
        }

        Section(tr("Appearance")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow(tr("Wallpaper colors"), tr("Take the accent color from your wallpaper"), settings.dynamicColor)
            }
            SwitchRow(tr("Album colors in player"), tr("Tint the player with colors from the cover"), settings.albumTheme)
            val paletteKey by settings.albumPalette.flow.collectAsStateWithLifecycle()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Color style"), fontWeight = FontWeight.SemiBold)
                Text(
                    tr("How strongly the cover colors show in the player"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "tonal_spot" to "Tonal Spot",
                        "vibrant" to "Vibrant",
                        "expressive" to "Expressive",
                        "fruit_salad" to "Fruit Salad",
                    ).forEach { (key, name) ->
                        FilterChip(selected = paletteKey == key, onClick = { settings.albumPalette.set(key) }, label = { Text(name) })
                    }
                }
            }
        }

        Section(tr("Library")) {
            ActionRow(tr("Excluded folders"), tr("Hide songs from chosen folders"), onOpenExcludedFolders)
        }

        Section(tr("Player")) {
            SwitchRow(tr("Cover carousel"), tr("Show the previous and next covers beside the current one"), settings.coverCarousel)
            SwitchRow(tr("Immersive lyrics"), tr("Hide the controls while lyrics are open and idle"), settings.immersiveLyrics)
            val timeout by settings.immersiveTimeout.flow.collectAsStateWithLifecycle()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Immersive delay"), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 8, 12).forEach { sec ->
                        FilterChip(selected = timeout == sec, onClick = { settings.immersiveTimeout.set(sec) }, label = { Text("${sec}s") })
                    }
                }
            }
            SwitchRow(tr("Keep screen on"), tr("While lyrics are open"), settings.keepScreenOnLyrics)
        }

        Section(tr("Lyrics")) {
            SwitchRow(tr("Fetch lyrics online"), tr("Look up lyrics automatically when none are saved"), settings.fetchOnline)
            SwitchRow(tr("Prefer word-synced lyrics"), tr("Try TTML sources first for per-word timing"), settings.preferTtml)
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
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini" to "Gemini", "openai" to "OpenAI-compatible").forEach { (code, name) ->
                            FilterChip(
                                selected = provider == code,
                                onClick = {
                                    // A model name of one provider means nothing to the other.
                                    if (provider != code) settings.aiModel.set("")
                                    settings.aiProvider.set(code)
                                },
                                label = { Text(name) },
                            )
                        }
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
                        listOf(
                            "gemini-3.5-flash-lite" to "3.5 Flash-Lite",
                            "gemini-3.8-flash" to "3.8 Flash",
                            "gemini-4-hydrogen" to "4 Hydrogen",
                            "gemini-4-neon" to "4 Neon",
                            "gemini-4-carbon" to "4 Carbon",
                        ).chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { (id, name) ->
                                    FilterChip(
                                        selected = model.ifBlank { "gemini-3.5-flash-lite" } == id,
                                        onClick = { settings.aiModel.set(id) },
                                        label = { Text(name) },
                                    )
                                }
                            }
                        }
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

        Section(tr("About")) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Nadeko Player", fontWeight = FontWeight.SemiBold)
                Text(
                    "${tr("Version")} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.padding(bottom = bottomPadding))
    }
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
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(vertical = 4.dp), content = content)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, pref: BoolPref) {
    val checked by pref.flow.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().clickable { pref.set(!checked) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = { pref.set(it) })
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back")) }
            Text(tr("Artist separators"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Section(tr("Characters")) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Split wherever one of these appears"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    chars.forEach { d ->
                        InputChip(
                            selected = false,
                            onClick = { settings.artistDelimiters.set(chars - d) },
                            label = { Text("\"$d\"") },
                            trailingIcon = { Icon(Icons.Rounded.Close, tr("Remove"), Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = charInput,
                        onValueChange = { charInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(tr("e.g. / or &")) },
                    )
                    IconButton(
                        onClick = {
                            if (charInput.isNotEmpty() && charInput !in chars) settings.artistDelimiters.set(chars + charInput)
                            charInput = ""
                        },
                    ) { Icon(Icons.Rounded.Add, tr("Add")) }
                }
            }
        }

        Section(tr("Words")) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(tr("Split on these words, with spaces around them"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    words.forEach { w ->
                        InputChip(
                            selected = false,
                            onClick = { settings.artistWordDelimiters.set(words - w) },
                            label = { Text(w) },
                            trailingIcon = { Icon(Icons.Rounded.Close, tr("Remove"), Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wordInput,
                        onValueChange = { wordInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(tr("e.g. x or and")) },
                    )
                    IconButton(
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
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                OutlinedTextField(value = sample, onValueChange = { sample = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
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

@Composable
private fun PrefTextField(label: String, pref: StringPref, secret: Boolean = false) {
    val value by pref.flow.collectAsStateWithLifecycle()
    OutlinedTextField(
        value = value,
        onValueChange = { pref.set(it) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}
