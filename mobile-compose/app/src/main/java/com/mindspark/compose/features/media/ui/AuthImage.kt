package com.mindspark.compose.features.media.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.mindspark.compose.features.media.data.ImageCache
import com.mindspark.compose.features.media.data.ImageDecoder
import com.mindspark.compose.features.media.data.MediaRepository

@Composable
fun AuthImage(
    roomId: String,
    mediaId: String,
    repo: MediaRepository,
    cache: ImageCache,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(roomId, mediaId) { mutableStateOf(cache.get(roomId, mediaId)) }
    var failed by remember(roomId, mediaId) { mutableStateOf(false) }

    LaunchedEffect(roomId, mediaId) {
        if (bitmap != null) return@LaunchedEffect
        failed = false
        try {
            val bytes = repo.download(roomId, mediaId)
            val decoded = ImageDecoder.decode(bytes)
            if (decoded != null) {
                cache.put(roomId, mediaId, decoded)
                bitmap = decoded
            } else {
                failed = true
            }
        } catch (_: Throwable) {
            failed = true
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        when {
            bmp != null -> Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
            failed -> Icon(
                imageVector = Icons.Default.BrokenImage,
                contentDescription = "Image failed to load",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> CircularProgressIndicator()
        }
    }
}
