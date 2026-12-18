@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.BuildConfig
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import com.dre698.nadeko.player.update.UpdateInfo
import com.dre698.nadeko.player.update.UpdateState

/** Checks for an update once per launch and shows the update dialog when there is something to say. */
@Composable
fun UpdateHost() {
    val context = LocalContext.current
    val updater = context.nadeko.updater
    val open by updater.dialogOpen.collectAsStateWithLifecycle()
    val state by updater.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { updater.autoCheck() }
    if (!open) return

    val close = { updater.dismiss() }
    val later: @Composable () -> Unit = { TextButton(shapes = ButtonDefaults.shapes(), onClick = close) { Text(tr("Later")) } }
    when (val s = state) {
        UpdateState.Idle, UpdateState.Checking -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("Checking for updates"),
            confirmButton = {},
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = close) { Text(tr("Close")) } },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { LoadingIndicator() }
        }

        UpdateState.UpToDate -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("You're up to date"),
            confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = close) { Text(tr("OK")) } },
            dismissButton = {},
        ) {
            Text("${tr("Version")} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        is UpdateState.Failed -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("Update failed"),
            confirmButton = {
                Button(shapes = ButtonDefaults.shapes(), onClick = { if (s.info != null) updater.download() else updater.check(manual = true) }) {
                    Text(tr("Try again"))
                }
            },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = close) { Text(tr("Close")) } },
        ) {
            Text(tr("Couldn't reach GitHub. Check your connection."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        is UpdateState.Available -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("Update available"),
            confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = { updater.download() }) { Text(tr("Download")) } },
            dismissButton = later,
        ) { UpdateBody(s.info, progress = null, note = null) }

        is UpdateState.Downloading -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("Downloading update"),
            confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = {}, enabled = false) { Text("${(s.progress * 100).toInt()}%") } },
            dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { updater.cancel() }) { Text(tr("Cancel")) } },
        ) { UpdateBody(s.info, progress = s.progress, note = null) }

        is UpdateState.Ready -> PredictiveAlertDialog(
            onDismiss = close,
            title = tr("Ready to install"),
            confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = { updater.install(context) }) { Text(tr("Install")) } },
            dismissButton = later,
        ) {
            UpdateBody(
                s.info,
                progress = null,
                note = if (s.needsPermission) tr("Allow installs from Nadeko Player in the settings page, then tap Install again.") else null,
            )
        }
    }
}

@Composable
private fun UpdateBody(info: UpdateInfo, progress: Float?, note: String?) {
    Column {
        Text(
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})  →  ${info.tag} (${info.versionCode})",
            fontWeight = FontWeight.SemiBold,
        )
        if (info.size > 0) {
            Text(
                "%.1f MB".format(info.size / 1_048_576.0),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (progress != null) {
            LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        }
        if (note != null) {
            Text(note, modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.primary)
        }
        if (info.commits.isNotEmpty()) {
            Text(
                tr("Changes since your version"),
                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                info.commits.forEach { c ->
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                        Text(
                            c.sha,
                            modifier = Modifier.width(56.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(c.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (info.totalCommits > info.commits.size + 20) {
                    Text(
                        "+ ${info.totalCommits - info.commits.size} ${tr("more")}",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
