package com.dre698.nadeko.player.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dre698.nadeko.player.data.rememberArtistImage
import com.dre698.nadeko.player.nadeko

/** Round artist photo (from Deezer, cached), or the first letter on a tonal circle until one is found. */
@Composable
fun ArtistAvatar(name: String, size: Dp, modifier: Modifier = Modifier) {
    val enabled by LocalContext.current.nadeko.settings.artistPhotos.flow.collectAsStateWithLifecycle()
    val photo by rememberArtistImage(name, enabled)
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val img = photo
        if (img != null) {
            Image(bitmap = img, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                name.trim().take(1).uppercase(),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
