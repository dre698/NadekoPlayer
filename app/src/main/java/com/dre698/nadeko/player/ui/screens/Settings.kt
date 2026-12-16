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
import com.dre698.nadeko.player.nadeko
import com.materialkolor.dynamiccolor.ColorSpec

@Composable
fun SettingsScreen(bottomPadding: Dp, onOpenArtistSeparators: () -> Unit) {
    val context = LocalContext.current
    val app = context.nadeko
    val settings = app.settings

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Settings")

        Section("Appearance") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow("Wallpaper colors", "Take the accent color from your wallpaper", settings.dynamicColor)
            }
            SwitchRow("Album colors in player", "Tint the player with colors from the cover", settings.albumTheme)
            val spec by settings.colorSpec.flow.collectAsStateWithLifecycle()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Color spec", fontWeight = FontWeight.SemiBold)
                Text(
                    "Version of the Material color specification used to build the palette",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorSpec.SpecVersion.entries.forEach { entry ->
                        FilterChip(
                            selected = entry.name == spec,
                            onClick = { settings.colorSpec.set(entry.name) },
                            label = { Text(entry.name.removePrefix("SPEC_")) },
                        )
                    }
                }
            }
        }

        Section("Player") {
            SwitchRow("Immersive lyrics", "Hide the controls while lyrics are open and idle", settings.immersiveLyrics)
            val timeout by settings.immersiveTimeout.flow.collectAsStateWithLifecycle()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Immersive delay", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 8, 12).forEach { sec ->
                        FilterChip(selected = timeout == sec, onClick = { settings.immersiveTimeout.set(sec) }, label = { Text("${sec}s") })
                    }
                }
            }
            SwitchRow("Keep screen on", "While lyrics are open", settings.keepScreenOnLyrics)
        }

        Section("Lyrics") {
            SwitchRow("Fetch lyrics online", "Look up lyrics automatically when none are saved", settings.fetchOnline)
            SwitchRow("Prefer word-synced lyrics", "Try TTML sources first for per-word timing", settings.preferTtml)
            SwitchRow("Show translation", "When the lyrics include one", settings.showTranslation)
            SwitchRow("Show romanization", "Written in Latin letters for CJK, Cyrillic, Hangul and more", settings.showRomanization)
            SwitchRow("Online romanization", "Readings for Japanese kanji (uses Google Translate)", settings.onlineRomanization)
            SwitchRow("Blur inactive lines", "Android 12 and newer", settings.blurLyrics)
            ActionRow("Clear lyrics cache", "Removes fetched lyrics. Files you chose are kept.") {
                app.lyrics.clearAllCache {
                    Toast.makeText(context, "Lyrics cache cleared", Toast.LENGTH_SHORT).show()
                }
            }
        }

        Section("Artists") {
            SwitchRow("Artist photos", "Download photos from Deezer", settings.artistPhotos)
            ActionRow("Artist separators", "How tags with several artists are split", onOpenArtistSeparators)
            ActionRow("Clear artist photos", "Removes downloaded photos") {
                ArtistImages.clear(context)
                Toast.makeText(context, "Artist photos cleared", Toast.LENGTH_SHORT).show()
            }
        }

        Section("About") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Nadeko Player", fontWeight = FontWeight.SemiBold)
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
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
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Artist separators", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Section("Characters") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Split wherever one of these appears", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    chars.forEach { d ->
                        InputChip(
                            selected = false,
                            onClick = { settings.artistDelimiters.set(chars - d) },
                            label = { Text("\"$d\"") },
                            trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = charInput,
                        onValueChange = { charInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("e.g. / or &") },
                    )
                    IconButton(
                        onClick = {
                            if (charInput.isNotEmpty() && charInput !in chars) settings.artistDelimiters.set(chars + charInput)
                            charInput = ""
                        },
                    ) { Icon(Icons.Rounded.Add, "Add") }
                }
            }
        }

        Section("Words") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Split on these words, with spaces around them", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    words.forEach { w ->
                        InputChip(
                            selected = false,
                            onClick = { settings.artistWordDelimiters.set(words - w) },
                            label = { Text(w) },
                            trailingIcon = { Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wordInput,
                        onValueChange = { wordInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("e.g. x or and") },
                    )
                    IconButton(
                        onClick = {
                            val w = wordInput.trim()
                            if (w.isNotEmpty() && w !in words) settings.artistWordDelimiters.set(words + w)
                            wordInput = ""
                        },
                    ) { Icon(Icons.Rounded.Add, "Add") }
                }
            }
        }

        Section("Options") {
            SwitchRow("Featured artists in title", "Also read \"(feat. X)\" from the song title", settings.artistFromTitle)
            ActionRow("Reset to defaults", "Restore the default separators") {
                settings.artistDelimiters.reset()
                settings.artistWordDelimiters.reset()
            }
        }

        Section("Preview") {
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
