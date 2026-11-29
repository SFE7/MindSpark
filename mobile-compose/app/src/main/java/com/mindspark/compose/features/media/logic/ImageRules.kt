package com.mindspark.compose.features.media.logic

import java.util.Locale

object ImageRules {
    const val MAX_BYTES: Long = 5L * 1024L * 1024L
    const val TARGET_UPLOAD_BYTES: Int = 3 * 1024 * 1024
    const val MAX_DIMENSION: Int = 4096
    const val MAX_ATTACHMENTS_PER_IDEA: Int = 3

    val ALLOWED: Set<String> = setOf("image/png", "image/jpeg", "image/jpg", "image/webp")

    const val SIZE_LIMIT_MESSAGE = "File size exceeds the 5 MB maximum limit"
    const val UNSUPPORTED_FORMAT_MESSAGE = "Unsupported image format. Allowed formats: PNG, JPEG, WebP"
    const val ATTACHMENT_LIMIT_MESSAGE = "Maximum 3 images per idea."

    fun validateSourceMime(mime: String?): String? {
        val normalized = mime?.trim()?.lowercase(Locale.ROOT)
        if (normalized.isNullOrEmpty() || normalized !in ALLOWED) {
            return UNSUPPORTED_FORMAT_MESSAGE
        }
        return null
    }

    fun validateImage(sizeBytes: Long, mime: String?): String? {
        if (sizeBytes > MAX_BYTES) return SIZE_LIMIT_MESSAGE
        return validateSourceMime(mime)
    }

    fun planDownscale(width: Int, height: Int, maxSide: Int = 2048): Int {
        if (width <= 0 || height <= 0) return 1
        val longest = maxOf(width, height)
        var inSampleSize = 1
        while (longest / inSampleSize > MAX_DIMENSION || longest / (inSampleSize * 2) >= maxSide) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    fun canDeleteMedia(isOwner: Boolean, uploaderId: Long?, myId: Long?): Boolean {
        if (isOwner) return true
        return uploaderId != null && myId != null && uploaderId == myId
    }
}
