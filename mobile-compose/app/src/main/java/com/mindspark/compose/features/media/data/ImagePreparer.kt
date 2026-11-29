package com.mindspark.compose.features.media.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.mindspark.compose.features.media.logic.ImageRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class PreparedImage(
    val bytes: ByteArray,
    val mime: String,
    val width: Int,
    val height: Int,
)

sealed interface PrepareResult {
    data class Ready(val image: PreparedImage) : PrepareResult
    data class Rejected(val message: String) : PrepareResult
}

interface ImagePreparer {
    suspend fun prepare(uriString: String): PrepareResult
}

class AndroidImagePreparer(private val context: Context) : ImagePreparer {
    override suspend fun prepare(uriString: String): PrepareResult = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
            true
        } ?: false
        if (!opened) {
            return@withContext PrepareResult.Rejected(ImageRules.UNSUPPORTED_FORMAT_MESSAGE)
        }

        val detectedMime = bounds.outMimeType ?: resolver.getType(uri)
        val mimeError = ImageRules.validateSourceMime(detectedMime)
        if (mimeError != null) {
            return@withContext PrepareResult.Rejected(mimeError)
        }

        val sampleSize = ImageRules.planDownscale(bounds.outWidth, bounds.outHeight, 2048)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext PrepareResult.Rejected(ImageRules.UNSUPPORTED_FORMAT_MESSAGE)

        try {
            val outW = bitmap.width
            val outH = bitmap.height
            val isPng = bounds.outMimeType.equals("image/png", ignoreCase = true)

            if (isPng) {
                val pngOut = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
                val pngBytes = pngOut.toByteArray()
                if (pngBytes.size <= ImageRules.TARGET_UPLOAD_BYTES) {
                    return@withContext PrepareResult.Ready(PreparedImage(pngBytes, "image/png", outW, outH))
                }
            }

            var jpegBytes = ByteArray(0)
            for (quality in intArrayOf(85, 70, 55)) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                jpegBytes = out.toByteArray()
                if (jpegBytes.size <= ImageRules.TARGET_UPLOAD_BYTES) break
            }
            PrepareResult.Ready(PreparedImage(jpegBytes, "image/jpeg", outW, outH))
        } finally {
            bitmap.recycle()
        }
    }
}
