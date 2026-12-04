package com.solthariel.pawchan

import com.solthariel.pawchan.data.network.DvachHttpClient
import com.solthariel.pawchan.data.network.ServerCoolingDownException
import com.solthariel.pawchan.data.network.serverBackoff
import com.solthariel.pawchan.ffmpeg.MediaHttpException
import com.solthariel.pawchan.media.video.RATE_LIMIT_WAIT_BUDGET_MILLIS
import com.solthariel.pawchan.media.video.rateLimitPauseMillis
import com.solthariel.pawchan.media.video.serverCooldownMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Видео пережидает паузу сервера после 429, а не показывает ошибку источника. */
class VideoRateLimitWaitTest {
    @Test fun coolingDownClientIsAwaitedForItsRemainingTime() {
        assertEquals(4_000L, rateLimitPauseMillis(ServerCoolingDownException(4_000L), 0L) { 0L })
    }

    @Test fun rateLimitStatusWaitsForTheSharedCooldownOrAFallback() {
        assertEquals(7_000L, rateLimitPauseMillis(MediaHttpException(429), 0L) { 7_000L })
        assertEquals(5_000L, rateLimitPauseMillis(MediaHttpException(429), 0L) { 0L })
    }

    @Test fun otherFailuresAreReportedAtOnce() {
        assertNull(rateLimitPauseMillis(MediaHttpException(404), 0L) { 9_000L })
        assertNull(rateLimitPauseMillis(IOException("reset"), 0L) { 9_000L })
    }

    @Test fun totalWaitingStaysWithinTheBudget() {
        val left = 10_000L
        val waited = RATE_LIMIT_WAIT_BUDGET_MILLIS - left
        assertEquals(left, rateLimitPauseMillis(ServerCoolingDownException(left), waited) { 0L })
        assertNull(rateLimitPauseMillis(ServerCoolingDownException(left + 1L), waited) { 0L })
        assertNull(rateLimitPauseMillis(ServerCoolingDownException(60_000L), 0L) { 0L })
    }

    @Test fun cooldownIsReadFromTheClientSharedWithTheRestOfTheApp() {
        val client = DvachHttpClient.create()
        checkNotNull(client.serverBackoff()).rateLimited("example.test", "7", null)
        val remaining = serverCooldownMillis(client, "https://example.test/video.mp4")
        assertTrue(remaining in 1L..7_000L)
        assertEquals(0L, serverCooldownMillis(client, "https://other.test/video.mp4"))
        assertEquals(0L, serverCooldownMillis(null, "https://example.test/video.mp4"))
        assertEquals(0L, serverCooldownMillis(client, "file:///movie.mp4"))
    }
}
