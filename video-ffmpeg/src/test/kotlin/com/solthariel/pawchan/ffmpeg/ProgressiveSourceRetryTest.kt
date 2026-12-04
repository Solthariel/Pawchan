package com.solthariel.pawchan.ffmpeg

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The first GET may be refused by a rate limit. Nothing has reached the player yet, so it is repeated. */
class ProgressiveSourceRetryTest {
    private val directory = Files.createTempDirectory("paw-source-retry").toFile()
    private val attempts = AtomicInteger()
    private val delivered = CountDownLatch(1)
    private val failures = CopyOnWriteArrayList<IOException>()
    private val asked = CopyOnWriteArrayList<IOException>()

    @Test fun refusedStartIsRepeatedAfterThePauseAndThenDeliversTheFile() {
        val source =
            source(pause = 10L) { chain ->
                if (attempts.incrementAndGet() == 1) throw IOException("cooling down")
                chain.answer(200, ByteArray(64))
            }
        try {
            source.start()
            assertTrue(delivered.await(5, TimeUnit.SECONDS))
            assertEquals(2, attempts.get())
            assertEquals(1, asked.size)
            assertTrue(failures.isEmpty())
            assertFalse(source.failed)
        } finally {
            release(source)
        }
    }

    @Test fun rateLimitStatusReachesTheListenerAsATypedError() {
        val source =
            source(pause = 10L) { chain ->
                chain.answer(if (attempts.incrementAndGet() == 1) 429 else 200, ByteArray(64))
            }
        try {
            source.start()
            assertTrue(delivered.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(429), asked.map { (it as MediaHttpException).status })
            assertTrue(failures.isEmpty())
        } finally {
            release(source)
        }
    }

    @Test fun withoutAPauseTheFirstErrorIsReportedAsBefore() {
        val source =
            source(pause = null) { chain ->
                attempts.incrementAndGet()
                chain.answer(429)
            }
        try {
            source.start()
            awaitUntil { failures.isNotEmpty() }
            assertEquals(1, attempts.get())
            assertEquals(429, (failures.single() as MediaHttpException).status)
            assertTrue(source.failed)
            assertEquals(1L, delivered.count)
        } finally {
            release(source)
        }
    }

    @Test fun failureAfterTheFileWasHandedOverIsNeverRepeated() {
        val source =
            source(pause = 10L) { chain ->
                attempts.incrementAndGet()
                chain.answer(200)
            }
        try {
            source.start()
            assertTrue(delivered.await(5, TimeUnit.SECONDS))
            awaitUntil { failures.isNotEmpty() }
            assertEquals(1, attempts.get())
            assertTrue(asked.isEmpty())
        } finally {
            release(source)
        }
    }

    @Test fun closingDuringThePauseReportsNothingAndFreesTheFile() {
        val source = source(pause = 60_000L) { throw IOException("cooling down") }
        try {
            source.start()
            awaitUntil { asked.isNotEmpty() }
            val temporary = checkNotNull(source.file)
            source.close()
            source.deleteFile()
            awaitUntil { !temporary.exists() }
            assertTrue(failures.isEmpty())
            assertEquals(1L, delivered.count)
        } finally {
            release(source)
        }
    }

    private fun source(
        pause: Long?,
        respond: (Interceptor.Chain) -> Response,
    ): ProgressiveSource {
        val client = OkHttpClient.Builder().addInterceptor { chain -> respond(chain) }.build()
        return ProgressiveSource(client, directory, "https://example.test/video", listener(pause))
    }

    private fun listener(pause: Long?): ProgressiveSource.Listener =
        object : ProgressiveSource.Listener {
            override fun onFile(file: File) = delivered.countDown()

            override fun onError(error: IOException) {
                failures += error
            }

            override fun retryAfterMillis(
                error: IOException,
                waitedMillis: Long,
            ): Long? {
                asked += error
                return pause
            }
        }

    private fun Interceptor.Chain.answer(
        code: Int,
        body: ByteArray = ByteArray(0),
    ): Response =
        Response
            .Builder()
            .request(request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .body(body.toResponseBody())
            .build()

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(10)
        assertTrue(condition())
    }

    private fun release(source: ProgressiveSource) {
        source.close()
        source.deleteFile()
        directory.deleteRecursively()
    }
}
