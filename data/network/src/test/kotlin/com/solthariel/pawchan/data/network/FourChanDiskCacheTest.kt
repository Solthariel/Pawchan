package com.solthariel.pawchan.data.network

import com.solthariel.pawchan.domain.model.DomainOutcome
import kotlinx.coroutines.runBlocking
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Новый запуск воркера не помнит прошлый: «не изменилось» должно приходить с диска, а не из памяти. */
class FourChanDiskCacheTest {
    private lateinit var directory: File
    private lateinit var cache: Cache

    @Before fun open() {
        directory = Files.createTempDirectory("four-chan-cache").toFile()
        cache = Cache(directory, CACHE_BYTES)
    }

    @After fun close() {
        cache.close()
        directory.deleteRecursively()
    }

    /** Каждый вызов даёт клиента и транспорт с пустой памятью, как новый запуск воркера. */
    private fun freshRun(server: LocalHttpServer): FourChanTransport {
        val toLocalhost =
            Interceptor { chain ->
                val request = chain.request()
                val local =
                    request.url
                        .newBuilder()
                        .scheme("http")
                        .host("127.0.0.1")
                        .port(server.port)
                        .build()
                chain.proceed(request.newBuilder().url(local).build())
            }
        val cached = OkHttpClient.Builder().build().withRevalidatingCache(cache)
        return FourChanTransport(cached.newBuilder().addInterceptor(toLocalhost).build())
    }

    private fun threadBody(transport: FourChanTransport): String? =
        runBlocking {
            (transport.get(listOf("g", "thread", "1.json"), isThread = true) as? DomainOutcome.Success)?.value
        }

    @Test fun secondRunAsksTheServerWithTheSavedLastModifiedAndGetsTheBodyFromDisk() {
        val modified = httpDate(System.currentTimeMillis() - ONE_HOUR_MILLIS)
        val server =
            LocalHttpServer { headers, _ ->
                if (headers["if-modified-since"] == modified) {
                    "HTTP/1.1 304 Not Modified\r\nLast-Modified: $modified\r\nConnection: close\r\n\r\n"
                } else {
                    val now = httpDate(System.currentTimeMillis())
                    answer("""{"posts":[]}""", "Last-Modified: $modified", "Date: $now")
                }
            }
        server.use {
            assertEquals("""{"posts":[]}""", threadBody(freshRun(it)))
            assertEquals("""{"posts":[]}""", threadBody(freshRun(it)))
            assertEquals(2, it.requests.size)
            assertNull(it.requests[0]["if-modified-since"])
            assertEquals(modified, it.requests[1]["if-modified-since"])
        }
    }

    @Test fun changedThreadIsDownloadedAgainOnTheNextRun() {
        val server =
            LocalHttpServer { _, number ->
                answer("""{"posts":[$number]}""", "Last-Modified: ${httpDate(number * 1000L)}")
            }
        server.use {
            assertEquals("""{"posts":[1]}""", threadBody(freshRun(it)))
            assertEquals("""{"posts":[2]}""", threadBody(freshRun(it)))
        }
    }
}

private const val CACHE_BYTES = 1024L * 1024L
private const val ONE_HOUR_MILLIS = 60L * 60L * 1000L
