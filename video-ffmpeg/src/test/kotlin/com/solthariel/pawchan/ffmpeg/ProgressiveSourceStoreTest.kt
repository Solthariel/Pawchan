package com.solthariel.pawchan.ffmpeg

import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/** A video that was downloaded in full is kept for the next time; anything cut short is still deleted. */
class ProgressiveSourceStoreTest {
    private lateinit var directory: File
    private lateinit var vault: File
    private val url = "https://example.test/clip.mp4"
    private val delivered = CopyOnWriteArrayList<File>()

    @Before fun create() {
        directory = Files.createTempDirectory("paw-store-temp").toFile()
        vault = Files.createTempDirectory("paw-store-kept").toFile()
    }

    @After fun remove() {
        directory.deleteRecursively()
        vault.deleteRecursively()
    }

    @Test fun finishedDownloadIsHandedToTheStoreInsteadOfBeingDeleted() {
        val store = FakeStore(vault)
        val source = source(store, bytes(64))
        source.start()
        awaitTrue("download must finish") { source.isComplete }
        val temporary = checkNotNull(source.file)
        source.close()
        source.deleteFile()
        awaitTrue("the store must receive the file") { store.kept.isNotEmpty() }
        assertEquals(listOf(url), store.kept.keys.toList())
        assertEquals(64L, checkNotNull(store.kept[url]).length())
        assertFalse("the temporary name is gone: the file moved", temporary.exists())
    }

    @Test fun cutShortDownloadIsDeletedAndNeverStored() {
        val store = FakeStore(vault)
        val source = source(store, truncated(declared = 100, actual = 40))
        source.start()
        awaitTrue("the download must fail") { source.failed }
        val temporary = checkNotNull(source.file)
        source.close()
        source.deleteFile()
        awaitTrue("the temporary file must go") { !temporary.exists() }
        assertTrue(store.kept.isEmpty())
        assertEquals(0, store.refused)
    }

    @Test fun storedVideoIsServedWithoutTheNetworkAndIsNotDeleted() {
        val store = FakeStore(vault)
        val stored = File(vault, "old.media").apply { writeBytes(ByteArray(64) { 7 }) }
        store.known[url] = stored
        val source = source(store, null)
        source.start()
        awaitTrue("a stored video counts as finished") { source.isComplete && delivered.isNotEmpty() }
        assertEquals(stored, source.file)
        assertEquals(64L, source.progress)
        assertTrue("the file is in use until the reader is gone", store.released.isEmpty())
        source.close()
        source.deleteFile()
        awaitTrue("the store must be told the reader is done") { store.released.isNotEmpty() }
        Thread.sleep(SETTLE_MILLIS)
        assertTrue("the store keeps its file", stored.exists())
        assertTrue(store.kept.isEmpty())
        assertEquals(listOf(stored), delivered)
        assertEquals("released exactly once", listOf(url), store.released)
    }

    @Test fun storedVideoIsNotReleasedBeforeTheNativeReaderIsGone() {
        val store = FakeStore(vault)
        store.known[url] = File(vault, "old.media").apply { writeBytes(ByteArray(64) { 7 }) }
        val source = source(store, null)
        source.start()
        awaitTrue("a stored video counts as finished") { source.isComplete && delivered.isNotEmpty() }
        source.close()
        Thread.sleep(SETTLE_MILLIS)
        assertTrue("closing the source alone leaves the reader holding the file", store.released.isEmpty())
        source.deleteFile()
        awaitTrue("released after the reader is destroyed") { store.released.size == 1 }
    }

    @Test fun downloadedVideoNeverReleasesAFileItDidNotBorrow() {
        val store = FakeStore(vault)
        val source = source(store, bytes(64))
        source.start()
        awaitTrue("download must finish") { source.isComplete }
        source.close()
        source.deleteFile()
        awaitTrue("the store must receive the file") { store.kept.isNotEmpty() }
        assertTrue(store.released.isEmpty())
    }

    @Test fun withoutAStoreTheFinishedFileIsDeletedAsBefore() {
        val source = source(null, bytes(64))
        source.start()
        awaitTrue("download must finish") { source.isComplete }
        val temporary = checkNotNull(source.file)
        source.close()
        source.deleteFile()
        awaitTrue("the temporary file must go") { !temporary.exists() }
    }

    private fun source(
        store: DownloadedVideoStore?,
        body: ResponseBody?,
    ): ProgressiveSource {
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor { chain ->
                    check(body != null) { "a stored video must not touch the network" }
                    Response
                        .Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(body)
                        .build()
                }.build()
        val listener =
            object : ProgressiveSource.Listener {
                override fun onFile(file: File) {
                    delivered += file
                }

                override fun onError(error: IOException) = Unit
            }
        return ProgressiveSource(client, directory, url, listener, TimingProbe.disabled(), store)
    }

    private fun bytes(count: Int): ResponseBody = ByteArray(count) { it.toByte() }.toResponseBody()

    private fun truncated(
        declared: Long,
        actual: Int,
    ): ResponseBody =
        object : ResponseBody() {
            override fun contentType(): MediaType? = null

            override fun contentLength(): Long = declared

            override fun source(): BufferedSource = Buffer().apply { write(ByteArray(actual)) }
        }

    private fun awaitTrue(
        message: String,
        condition: () -> Boolean,
    ) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(POLL_MILLIS)
        assertTrue(message, condition())
    }

    private class FakeStore(
        private val vault: File,
    ) : DownloadedVideoStore {
        val known = mutableMapOf<String, File>()
        val kept = ConcurrentHashMap<String, File>()
        val released = CopyOnWriteArrayList<String>()
        var refused = 0

        override fun find(url: String): File? = known[url]

        override fun release(url: String) {
            released += url
        }

        override fun retain(
            url: String,
            file: File,
        ): Boolean {
            val target = File(vault, "kept-${kept.size}.media")
            val moved = file.renameTo(target)
            if (moved) kept[url] = target else refused++
            return moved
        }
    }

    private companion object {
        const val WAIT_SECONDS = 5L
        const val POLL_MILLIS = 10L
        const val SETTLE_MILLIS = 200L
    }
}
