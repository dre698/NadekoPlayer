package com.dre698.nadeko.player.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.dre698.nadeko.player.data.BoolPref
import com.dre698.nadeko.player.nadeko
import com.materialkolor.dynamiccolor.ColorSpec

@Composable
fun SettingsScreen(bottomPadding: Dp) {
    val context = LocalContext.current
    val app = context.nadeko
    val settings = app.settings

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Settings")

        Section("Appearance") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SwitchRow("Wallpaper colors", "Take the accent color from your wallpaper", settings.dynamicColor)
            }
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

        Section("Lyrics") {
            SwitchRow("Fetch lyrics online", "Look up lyrics automatically when none are saved", settings.fetchOnline)
            SwitchRow("Prefer word-synced lyrics", "Try TTML sources first for per-word timing", settings.preferTtml)
            SwitchRow("Show translation", "When the lyrics include one", settings.showTranslation)
            SwitchRow("Show romanization", "Written in Latin letters for CJK, Cyrillic, Hangul and more", settings.showRomanization)
            SwitchRow("Blur inactive lines", "Android 12 and newer", settings.blurLyrics)
            ActionRow("Clear lyrics cache", "Removes fetched lyrics. Files you chose are kept.") {
                app.lyrics.clearAllCache {
                    Toast.makeText(context, "Lyrics cache cleared", Toast.LENGTH_SHORT).show()
                }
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
