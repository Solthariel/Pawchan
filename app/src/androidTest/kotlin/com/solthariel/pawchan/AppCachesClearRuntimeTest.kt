package com.solthariel.pawchan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import com.solthariel.pawchan.infrastructure.AppMediaCaches
import com.solthariel.pawchan.infrastructure.MediaLoaders
import com.solthariel.pawchan.infrastructure.media.MediaDownloadQueue
import com.solthariel.pawchan.media.PostMediaDisplay
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoader
import com.solthariel.pawchan.media.video.VideoFileCache
import com.solthariel.pawchan.navigation.defaultThreadAddress
import com.solthariel.pawchan.settings.SettingsCacheState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** «Очистить кэш» в настройках сбрасывает и превью ОП в памяти, и скачанные видео на диске. */
class AppCachesClearRuntimeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val http = OkHttpClient()
    private val imageLoader = ImageLoader.Builder(context).build()
    private val thumbnails = ThumbnailLoader(context, http, diskEnabled = false)

    @After fun close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { thumbnails.close() }
        imageLoader.shutdown()
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }

    @Test fun clearingTheCacheDropsTheSharedPreviews() {
        val loaders = MediaLoaders(imageLoader, thumbnails, queue(), http)
        val address = defaultThreadAddress(1)
        loaders.caches.previews.put(address, PostMediaDisplay(emptyList()))
        assertNotNull(loaders.caches.previews[address])
        runBlocking(Dispatchers.Main) { SettingsCacheState(context, loaders).clear() }
        assertNull(loaders.caches.previews[address])
    }

    @Test fun clearingTheCacheDeletesSavedVideos() {
        val folder = File(context.cacheDir, "video_cache_clear_test").apply { deleteRecursively() }
        val videos = VideoFileCache(folder, MAX_VIDEO_BYTES)
        val loaders = MediaLoaders(imageLoader, thumbnails, queue(), http, caches = AppMediaCaches(videos = videos))
        val clip = File(context.cacheDir, "clip-to-save.media").apply { writeBytes(ByteArray(CLIP_BYTES)) }
        assertTrue(videos.retain("https://example.test/clip.mp4", clip))
        assertNotNull(videos.find("https://example.test/clip.mp4"))
        runBlocking(Dispatchers.Main) { SettingsCacheState(context, loaders).clear() }
        assertNull(videos.find("https://example.test/clip.mp4"))
        folder.deleteRecursively()
    }

    private fun queue() = MediaDownloadQueue(context, (context.applicationContext as PawchanApplication).preferences)

    private companion object {
        const val MAX_VIDEO_BYTES = 1_000_000L
        const val CLIP_BYTES = 2_048
    }
}
