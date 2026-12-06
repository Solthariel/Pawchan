package com.solthariel.pawchan

import android.graphics.Bitmap
import com.solthariel.pawchan.media.thumbnail.ThumbnailMemoryCache
import com.solthariel.pawchan.media.thumbnail.memoryToKeep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailMemoryTrimRuntimeTest {
    private fun filled(count: Int): ThumbnailMemoryCache {
        val cache = ThumbnailMemoryCache(maxEntries = 100, maxSizeBytes = count * BITMAP_BYTES)
        repeat(count) { cache.put("k$it", Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)) }
        return cache
    }

    @Test fun trimmingKeepsTheNewestHalfAndDropsTheOldest() {
        val cache = filled(10)
        cache.trimTo(0.5f)
        assertNull(cache["k0"])
        assertNull(cache["k4"])
        assertNotNull(cache["k5"])
        assertNotNull(cache["k9"])
    }

    @Test fun trimmingToZeroEmptiesTheCacheAndOneKeepsEverything() {
        val cache = filled(4)
        cache.trimTo(1f)
        assertNotNull(cache["k0"])
        cache.trimTo(0f)
        assertNull(cache["k3"])
    }

    @Test fun systemPressureLevelsShrinkTheCacheStepByStep() {
        assertEquals(1f, memoryToKeep(0), 0f)
        assertEquals(0.5f, memoryToKeep(10), 0f)
        assertEquals(0.25f, memoryToKeep(15), 0f)
        assertEquals(1f, memoryToKeep(20), 0f)
        assertEquals(0f, memoryToKeep(40), 0f)
        assertEquals(0f, memoryToKeep(80), 0f)
    }

    private companion object {
        const val SIDE = 32
        const val BITMAP_BYTES = SIDE * SIDE * 4L
    }
}
