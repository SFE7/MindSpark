package com.mindspark.compose.features.media.logic

class BitmapCacheIndex(private val max: Int = 40) {
    private val order = LinkedHashMap<String, Unit>(16, 0.75f, true)
    private val evicted = mutableListOf<String>()

    fun touch(key: String) {
        order[key] = Unit
        while (order.size > max) {
            val eldest = order.entries.first().key
            order.remove(eldest)
            evicted.add(eldest)
        }
    }

    fun remove(key: String) {
        order.remove(key)
    }

    fun evictions(): List<String> {
        val copy = evicted.toList()
        evicted.clear()
        return copy
    }

    fun clear() {
        order.clear()
        evicted.clear()
    }
}
