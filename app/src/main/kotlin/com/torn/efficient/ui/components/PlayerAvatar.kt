package com.torn.efficient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * Circular Torn player avatar.
 *
 * Renders [imageUrl] through Coil when present, sized to [size] so a large
 * source picture is downsampled at decode time (Torn has no thumbnail
 * endpoint). When the player has no custom picture — or the cached URL 404s
 * after they change it — the letter circle is the permanent fallback.
 *
 * The name is always rendered next to the avatar by the caller, so this is
 * decorative: [contentDescription] is null.
 */
@Composable
fun PlayerAvatar(
    name: String,
    imageUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    if (imageUrl == null) {
        AvatarLetter(name = name, size = size, modifier = modifier)
        return
    }
    val context = LocalPlatformContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(imageUrl)
            .crossfade(true)
            .build(),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentScale = ContentScale.Crop,
        loading = { AvatarLetter(name = name, size = size) },
        error = { AvatarLetter(name = name, size = size) },
    )
}

/** Letter circle shown when there is no usable picture. */
@Composable
private fun AvatarLetter(
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.take(1).uppercase(),
            style = if (size >= 48.dp) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.labelLarge
            },
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
