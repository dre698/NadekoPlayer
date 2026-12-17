@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dre698.nadeko.player.ui.components

import androidx.compose.material3.IconButtonDefaults
import com.dre698.nadeko.player.ui.components.ExpressiveMenuItem
import com.dre698.nadeko.player.ui.components.ExpressiveMenu
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dre698.nadeko.player.data.SortOption
import com.dre698.nadeko.player.data.SortSpec
import com.dre698.nadeko.player.i18n.tr

/** Round button that opens the sort menu. Picking the current option again flips its direction. */
@Composable
fun SortButton(options: List<SortOption>, spec: SortSpec, onChange: (SortSpec) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = { open = true }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.Sort, tr("Sort"))
        }
        ExpressiveMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                tr("Sort by"),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            options.forEach { o ->
                val selected = o.key == spec.key
                ExpressiveMenuItem(
                    selected = selected,
                    text = { Text(tr(o.label), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                    trailingIcon = {
                        if (selected) Icon(if (spec.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null)
                    },
                    onClick = {
                        open = false
                        onChange(if (selected) spec.copy(ascending = !spec.ascending) else SortSpec(o.key, o.defaultAscending))
                    },
                )
            }
        }
    }
}
