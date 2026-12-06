package com.solthariel.pawchan

import com.solthariel.pawchan.infrastructure.vocaroo.VocarooNetwork
import com.solthariel.pawchan.thread.vocaroo.VocarooHttpException
import com.solthariel.pawchan.thread.vocaroo.VocarooRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class VocarooNetworkRuntimeTest {
    private val seen = mutableListOf<Seen>()
    private var code = 200
    private val bytes = byteArrayOf(1, 2, 3, 4, 5)
    private val target = File.createTempFile("vocaroo-network", ".part")
    private val shared =
        OkHttpClient
            .Builder()
            .addInterceptor { chain -> answer(chain) }
            .build()
    private val network = VocarooNetwork(shared)
    private val request = VocarooRequest("abc123", "https://example.invalid/abc123.mp3", 1)

    @After fun cleanUp() {
        network.close()
        shared.dispatcher.executorService.shutdown()
        target.delete()
    }

    @Test fun recordIsStoredThroughTheSharedClientInterceptors() {
        val progress = mutableListOf<Float?>()
        runBlocking { network.download(request, target) { progress += it } }
        assertArrayEquals(bytes, target.readBytes())
        assertEquals(1.0f, requireNotNull(progress.last()), 0f)
        val call = seen.single()
        assertEquals(request.url, call.url)
        assertTrue(call.userAgent.orEmpty().contains("Pawchan"))
    }

    @Test fun attemptsUseShortConnectReadAndCallTimeouts() {
        runBlocking { network.download(request, target) {} }
        val call = seen.single()
        assertEquals(5_000, call.connectMillis)
        assertEquals(10_000, call.readMillis)
        assertEquals(TimeUnit.SECONDS.toNanos(20), call.callNanos)
    }

    @Test fun errorStatusBecomesAnHttpExceptionWithItsCode() {
        code = 404
        val failure =
            assertThrows(VocarooHttpException::class.java) {
                runBlocking { network.download(request, target) {} }
            }
        assertEquals(404, failure.code)
    }

    @Test fun closingDoesNotShutDownTheSharedClientOfThumbnailsAndPreviews() {
        network.close()
        assertFalse(shared.dispatcher.executorService.isShutdown)
        assertThrows(IOException::class.java) { runBlocking { network.download(request, target) {} } }
    }

    private fun answer(chain: Interceptor.Chain): Response {
        val sent = chain.request()
        seen +=
            Seen(
                url = sent.url.toString(),
                userAgent = sent.header("User-Agent"),
                connectMillis = chain.connectTimeoutMillis(),
                readMillis = chain.readTimeoutMillis(),
                callNanos = chain.call().timeout().timeoutNanos(),
            )
        return Response
            .Builder()
            .request(sent)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .body(bytes.toResponseBody("audio/mpeg".toMediaType()))
            .build()
    }

    private data class Seen(
        val url: String,
        val userAgent: String?,
        val connectMillis: Int,
        val readMillis: Int,
        val callNanos: Long,
    )
}
