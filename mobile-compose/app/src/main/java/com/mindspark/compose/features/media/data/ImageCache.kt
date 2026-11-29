package com.mindspark.compose.features.media.data

import androidx.compose.ui.graphics.ImageBitmap
import com.mindspark.compose.features.media.logic.BitmapCacheIndex

class ImageCache(max: Int = 40) {
    private val index = BitmapCacheIndex(max)
    private val map = HashMap<String, ImageBitmap>()

    @Synchronized
    fun get(roomId: String, mediaId: String): ImageBitmap? {
        val key = "$roomId:$mediaId"
        val bmp = map[key] ?: return null
        index.touch(key)
        return bmp
    }

    @Synchronized
    fun put(roomId: String, mediaId: String, bitmap: ImageBitmap) {
        val key = "$roomId:$mediaId"
        map[key] = bitmap
        index.touch(key)
        for (evicted in index.evictions()) {
            map.remove(evicted)
        }
    }

    @Synchronized
    fun clear() {
        map.clear()
        index.clear()
    }
}
