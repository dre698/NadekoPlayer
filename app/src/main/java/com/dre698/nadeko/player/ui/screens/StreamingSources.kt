@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.stream.AddonClient
import com.dre698.nadeko.player.stream.AddonConfig
import com.dre698.nadeko.player.stream.AddonManifest
import com.dre698.nadeko.player.ui.components.ChoiceGroup
import com.dre698.nadeko.player.ui.components.CollapsingPage
import com.dre698.nadeko.player.ui.components.ExpressiveSwitch
import com.dre698.nadeko.player.ui.components.ExpressiveTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The addon servers Lossless quality asks before YouTube, in the order they are asked. An addon is a plain
 * HTTP server (manifest, search, stream), so nothing it sends is ever run.
 */
@Composable
fun StreamingSourcesScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.nadeko
    val addons by app.addons.flow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun add() {
        val raw = input.trim()
        if (raw.isEmpty()) {
            toast(tr("Paste the address first"))
            return
        }
        checking = true
        scope.launch {
            val url = AddonClient.normalizeBase(raw)
            val (error, name) = withContext(Dispatchers.IO) {
                val client = AddonClient(AddonConfig("", url, ""))
                val problem = client.probe()
                problem to if (problem == null) runCatching { client.manifest().name }.getOrNull().orEmpty() else ""
            }
            checking = false
            if (error == null) {
                app.addons.add(url, name.ifBlank { AddonClient.hostOf(url) })
                input = ""
                toast(tr("Addon added"))
            } else {
                toast(tr(error))
            }
        }
    }

    CollapsingPage(tr("Lossless sources"), onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, null, Modifier.size(32.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(
                            tr("Lossless sources are addon servers you host or were given a link to. Lossless quality asks them first, in this order, and falls back to YouTube.\nSongs they have only in lower quality stay on YouTube."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExpressiveTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(tr("Paste the link of an addon server")) },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledTonalIconButton(onClick = ::add, enabled = !checking, shapes = IconButtonDefaults.shapes()) {
                        if (checking) Text("…") else Icon(Icons.Rounded.Add, tr("Add"))
                    }
                }
            }
            if (addons.isEmpty()) {
                item {
                    Text(
                        tr("No addons yet"),
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(addons, key = { _, it -> it.id }) { i, cfg ->
                val top = if (i == 0) 24.dp else 6.dp
                val bottom = if (i == addons.lastIndex) 24.dp else 6.dp
                val scheme = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                    color = scheme.surfaceContainer,
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    cfg.name.ifBlank { AddonClient.hostOf(cfg.url) },
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                // Host only: the address may carry a token.
                                Text(
                                    AddonClient.hostOf(cfg.url),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (i > 0) {
                                IconButton(onClick = { app.addons.moveUp(cfg.id) }, shapes = IconButtonDefaults.shapes()) {
                                    Icon(Icons.Rounded.ArrowUpward, tr("Ask this one earlier"))
                                }
                            }
                            IconButton(onClick = { app.addons.remove(cfg.id) }, shapes = IconButtonDefaults.shapes()) {
                                Icon(Icons.Rounded.Delete, tr("Remove addon"))
                            }
                            ExpressiveSwitch(cfg.enabled) { app.addons.setEnabled(cfg.id, it) }
                        }
                        // The renditions this addon offers, when its manifest lists more than one.
                        val options by produceState(emptyList<AddonManifest.Option>(), cfg.url) {
                            value = withContext(Dispatchers.IO) {
                                runCatching { AddonClient(cfg).manifest().qualityOptions }.getOrDefault(emptyList())
                            }
                        }
                        if (options.isNotEmpty()) {
                            Text(tr("Quality"), modifier = Modifier.padding(top = 8.dp, bottom = 6.dp), fontWeight = FontWeight.SemiBold)
                            ChoiceGroup(
                                options.map { it.value to it.label },
                                cfg.quality?.takeIf { q -> options.any { it.value == q } } ?: options.first().value,
                                perRow = 2,
                            ) { app.addons.setQuality(cfg.id, it) }
                        }
                    }
                }
            }
        }
    }
}
