package com.mindspark.compose.features.media.data

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageDecoder {
    suspend fun decode(bytes: ByteArray): ImageBitmap? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }
}
