package com.mindspark.compose.features.media

import com.mindspark.compose.features.media.logic.BitmapCacheIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageCacheLogicTest {
    @Test
    fun `evicts oldest of 41 keys`() {
        val index = BitmapCacheIndex(max = 40)
        for (i in 1..40) {
            index.touch("k$i")
            assertEquals(emptyList<String>(), index.evictions())
        }
        index.touch("k41")
        assertEquals(listOf("k1"), index.evictions())
    }
}
