package com.solthariel.pawchan.media

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.size.SizeResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A long thread screenshot must reach the screen at its own size: shrunk to the view, its text turns blurry. */
class ViewerLongImageDecodeRuntimeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "viewer-long-image.png")
    private val screen = SizeResolver(Size(SCREEN_WIDTH, SCREEN_HEIGHT))

    @After fun cleanUp() {
        file.delete()
    }

    private fun decoded(decode: ViewerDecodeSize?): Pair<Int, Int> {
        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, IMAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        bitmap.recycle()
        val base = ImageRequest.Builder(context).data(file).build()
        val request = base.forViewer(screen, decode)
        val result = runBlocking { ImageLoader.Builder(context).build().execute(request) }
        val image = (result as SuccessResult).image
        return image.width to image.height
    }

    @Test fun aLongImageKeepsItsOwnSize() {
        assertEquals(IMAGE_WIDTH to IMAGE_HEIGHT, decoded(viewerDecodeSize(IMAGE_WIDTH, IMAGE_HEIGHT)))
    }

    @Test fun withoutTheOwnSizeTheImageIsShrunkToTheScreen() {
        val (width, height) = decoded(null)
        assertTrue(width < IMAGE_WIDTH)
        assertTrue(height <= SCREEN_HEIGHT)
    }

    private companion object {
        const val IMAGE_WIDTH = 1080
        const val IMAGE_HEIGHT = 5195
        const val SCREEN_WIDTH = 1080
        const val SCREEN_HEIGHT = 2201
        const val PNG_QUALITY = 100
    }
}
