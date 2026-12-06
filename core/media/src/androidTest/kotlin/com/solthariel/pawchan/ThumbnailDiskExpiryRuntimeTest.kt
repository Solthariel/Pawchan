package com.solthariel.pawchan

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.media.thumbnail.ThumbnailDiskCache
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

class ThumbnailDiskExpiryRuntimeTest {
    private val directory =
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "thumbnail-expiry-test")

    @Before fun clean() {
        directory.deleteRecursively()
        directory.mkdirs()
    }

    @After fun remove() {
        directory.deleteRecursively()
    }

    @Test fun thumbnailsUnusedForTheIdlePeriodAreRemovedOnTheNextStart() {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val first = ThumbnailDiskCache(directory, CACHE_BYTES)
        first.store("fresh", bitmap)
        first.store("stale", bitmap)
        first.close()
        File(directory, "stale").setLastModified(System.currentTimeMillis() - IDLE_MILLIS - HOUR_MILLIS)
        val second = ThumbnailDiskCache(directory, CACHE_BYTES, IDLE_MILLIS)
        assertNull(second.load("stale"))
        assertNotNull(second.load("fresh"))
        second.close()
    }

    private companion object {
        const val SIDE = 16
        const val CACHE_BYTES = 1_024L * 1_024L
        const val HOUR_MILLIS = 60L * 60L * 1000L
        const val IDLE_MILLIS = 30L * 24L * HOUR_MILLIS
    }
}
