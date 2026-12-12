package com.solthariel.pawchan.data.network

import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RevalidatingCacheTest {
    private lateinit var directory: File
    private lateinit var cache: Cache
    private lateinit var client: OkHttpClient

    @Before fun open() {
        directory = Files.createTempDirectory("revalidating-cache").toFile()
        cache = Cache(directory, CACHE_BYTES)
        client = OkHttpClient.Builder().build().withRevalidatingCache(cache)
    }

    @After fun close() {
        cache.close()
        directory.deleteRecursively()
    }

    @Test fun unchangedThreadCostsOneNotModifiedAnswerAndStillReturnsTheFullBody() {
        val server =
            LocalHttpServer { headers, _ ->
                if (headers["if-none-match"] == "\"v1\"") {
                    "HTTP/1.1 304 Not Modified\r\nETag: \"v1\"\r\nConnection: close\r\n\r\n"
                } else {
                    answer("thread-json", "ETag: \"v1\"")
                }
            }
        server.use {
            assertEquals("thread-json", get(it.url))
            assertEquals("thread-json", get(it.url))
            assertEquals(2, it.requests.size)
            assertNull(it.requests[0]["if-none-match"])
            assertEquals("\"v1\"", it.requests[1]["if-none-match"])
        }
    }

    @Test fun changedThreadIsDownloadedAgainInsteadOfServedFromCache() {
        val server =
            LocalHttpServer { _, number ->
                answer("version-$number", "ETag: \"v$number\"")
            }
        server.use {
            assertEquals("version-1", get(it.url))
            assertEquals("version-2", get(it.url))
            assertEquals(2, it.requests.size)
        }
    }

    @Test fun recentLastModifiedIsNotTreatedAsFreshSoTheServerIsAskedEveryTime() {
        val modified = httpDate(System.currentTimeMillis() - FIVE_HOURS_MILLIS)
        val server =
            LocalHttpServer { headers, _ ->
                if (headers["if-modified-since"] == modified) {
                    "HTTP/1.1 304 Not Modified\r\nLast-Modified: $modified\r\nConnection: close\r\n\r\n"
                } else {
                    answer("body", "Last-Modified: $modified", "Date: ${httpDate(System.currentTimeMillis())}")
                }
            }
        server.use {
            assertEquals("body", get(it.url))
            assertEquals("body", get(it.url))
            assertEquals(2, it.requests.size)
            assertEquals(modified, it.requests[1]["if-modified-since"])
        }
    }

    @Test fun requestsThatChooseTheirOwnCachePolicyAreNotChanged() {
        val server = LocalHttpServer { _, _ -> answer("x", "ETag: \"v\"") }
        server.use {
            val request =
                Request
                    .Builder()
                    .url(it.url)
                    .header("Cache-Control", "no-cache")
                    .build()
            client.newCall(request).execute().use { response -> assertTrue(response.isSuccessful) }
            assertEquals("no-cache", it.requests.single()["cache-control"])
        }
    }

    private fun get(url: String): String {
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { it.body.string() }
    }
}

private const val CACHE_BYTES = 1024L * 1024L
private const val FIVE_HOURS_MILLIS = 5L * 60L * 60L * 1000L
