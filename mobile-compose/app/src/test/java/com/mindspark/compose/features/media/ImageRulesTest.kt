package com.mindspark.compose.features.media

import com.mindspark.compose.features.media.logic.ImageRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageRulesTest {
    @Test
    fun `validateImage rejects over 5 MB`() {
        val msg = ImageRules.validateImage(6L * 1024 * 1024, "image/jpeg")
        assertEquals("File size exceeds the 5 MB maximum limit", msg)
    }

    @Test
    fun `validateImage rejects gif, null, svg, heic and accepts allowed`() {
        val unsupported = "Unsupported image format. Allowed formats: PNG, JPEG, WebP"
        assertEquals(unsupported, ImageRules.validateImage(1024, "image/gif"))
        assertEquals(unsupported, ImageRules.validateImage(1024, null))
        assertEquals(unsupported, ImageRules.validateImage(1024, "image/svg+xml"))
        assertEquals(unsupported, ImageRules.validateImage(1024, "image/heic"))
        assertNull(ImageRules.validateImage(1024, "image/png"))
        assertNull(ImageRules.validateImage(1024, "image/jpeg"))
        assertNull(ImageRules.validateImage(1024, "image/jpg"))
        assertNull(ImageRules.validateImage(1024, "image/webp"))
    }

    @Test
    fun `validateSourceMime rejects gif, null, svg, heic and accepts allowed`() {
        val unsupported = "Unsupported image format. Allowed formats: PNG, JPEG, WebP"
        assertEquals(unsupported, ImageRules.validateSourceMime("image/gif"))
        assertEquals(unsupported, ImageRules.validateSourceMime(null))
        assertEquals(unsupported, ImageRules.validateSourceMime("image/svg+xml"))
        assertEquals(unsupported, ImageRules.validateSourceMime("image/heic"))
        assertNull(ImageRules.validateSourceMime("image/png"))
        assertNull(ImageRules.validateSourceMime("image/jpeg"))
        assertNull(ImageRules.validateSourceMime("image/webp"))
    }

    @Test
    fun `planDownscale computes power of two`() {
        val sample6k = ImageRules.planDownscale(6000, 4000, 2048)
        assertEquals(2, sample6k)
        assertTrue(6000 / sample6k in 2048..4096)

        assertEquals(1, ImageRules.planDownscale(1000, 800, 2048))

        val sample12k = ImageRules.planDownscale(12000, 8000, 2048)
        assertTrue(sample12k >= 4)
        assertTrue(12000 / sample12k <= 4096)
    }

    @Test
    fun `canDeleteMedia allows owner or uploader`() {
        assertTrue(ImageRules.canDeleteMedia(isOwner = true, uploaderId = 2L, myId = 1L))
        assertTrue(ImageRules.canDeleteMedia(isOwner = false, uploaderId = 1L, myId = 1L))
        assertFalse(ImageRules.canDeleteMedia(isOwner = false, uploaderId = 2L, myId = 1L))
        assertFalse(ImageRules.canDeleteMedia(isOwner = false, uploaderId = null, myId = 1L))
    }
}
