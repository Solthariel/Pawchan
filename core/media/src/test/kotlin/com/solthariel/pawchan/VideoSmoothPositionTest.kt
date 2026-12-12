package com.solthariel.pawchan

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.solthariel.pawchan.media.video.VIDEO_CONTROLS_TIMEOUT_MS
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import com.solthariel.pawchan.media.video.VideoStage
import com.solthariel.pawchan.media.video.VideoTimeline
import com.solthariel.pawchan.media.video.followVideoPosition
import com.solthariel.pawchan.media.video.seekSettled
import com.solthariel.pawchan.media.video.settledVideoPosition
import com.solthariel.pawchan.media.video.smoothVideoPosition
import com.solthariel.pawchan.media.video.videoEdgeProgressRect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSmoothPositionTest {
    @Test
    fun timeMovesBetweenPlayerPollsInsteadOfJumping() {
        assertEquals(1_100L, smoothVideoPosition(1_000, 100, 1f, 10_000))
        assertEquals(1_400L, smoothVideoPosition(1_000, 200, 2f, 10_000))
        assertEquals(1_050L, smoothVideoPosition(1_000, 100, 0.5f, 10_000))
        assertEquals(1_025L, smoothVideoPosition(1_000, 100, 0.25f, 10_000))
        assertEquals(1_175L, smoothVideoPosition(1_000, 100, 1.75f, 10_000))
    }

    @Test
    fun estimateNeverRunsFarAheadOrPastTheEnd() {
        assertEquals(1_400L, smoothVideoPosition(1_000, 5_000, 1f, 10_000))
        assertEquals(10_000L, smoothVideoPosition(9_900, 300, 1f, 10_000))
        assertEquals(1_000L, smoothVideoPosition(1_000, -50, 1f, 10_000))
    }

    @Test
    fun releasedThumbWaitsUntilThePlayerReachesTheChosenSpot() {
        assertFalse(seekSettled(position = 1_000, target = 5_000))
        assertTrue(seekSettled(position = 4_400, target = 5_000))
    }

    @Test
    fun finishedVideoIsShownAtItsFullLength() {
        val ended = status(2_800L, duration = 3_000L, ended = true)
        assertEquals(3_000L, settledVideoPosition(ended, shown = 2_800L, running = false))
        val unknown = status(2_800L, duration = 0L, ended = true)
        assertEquals(2_800L, settledVideoPosition(unknown, shown = 2_800L, running = false))
    }

    @Test
    fun aLatePollDoesNotPullTheShownTimeBackWhileTheVideoKeepsPlaying() {
        assertEquals(5_150L, settledVideoPosition(status(5_100L, playing = true), shown = 5_150L, running = true))
        assertEquals(5_500L, settledVideoPosition(status(5_001L, playing = true), shown = 5_500L, running = true))
        assertEquals(5_200L, settledVideoPosition(status(5_200L, playing = true), shown = 5_150L, running = true))
    }

    @Test
    fun realSeeksAndLoopsStillMoveTheTimeBack() {
        assertEquals(4_000L, settledVideoPosition(status(4_000L, playing = true), shown = 5_150L, running = true))
        assertEquals(5_000L, settledVideoPosition(status(5_000L, playing = true), shown = 5_500L, running = true))
        assertEquals(0L, settledVideoPosition(status(0L, playing = true), shown = 9_900L, running = true))
        assertEquals(5_100L, settledVideoPosition(status(5_100L), shown = 5_150L, running = false))
    }

    @Test
    fun aShortSeekBackIsAcceptedWhileTheSeekIsPending() {
        val playing = status(4_900L, playing = true)
        assertEquals(5_200L, settledVideoPosition(playing, shown = 5_200L, running = true))
        assertEquals(4_900L, settledVideoPosition(playing, shown = 5_200L, running = true, seeking = true))
        assertEquals(4_900L, settledVideoPosition(playing, shown = 5_001L, running = true, seeking = true))
    }

    @Test
    fun estimateNeverDropsBelowTheHeldTime() {
        val clock = StepFrameClock(stepMillis = 16L, limit = 1_000)
        val shown = mutableListOf<Long>()
        val status = VideoPlaybackStatus(VideoStage.READY, VideoTimeline(position = 1_000L), playing = true)
        runBlocking(clock) { followVideoPosition(status, 1f, floor = 1_300L) { shown += it } }
        assertTrue(shown.all { it >= 1_300L })
        assertEquals(1_400L, shown.last())
    }

    @Test
    fun controlsStayFiveSeconds() {
        assertEquals(5_000L, VIDEO_CONTROLS_TIMEOUT_MS)
    }

    @Test
    fun thinLineSitsOnTheBottomEdgeOfTheFrame() {
        val screen = IntSize(1080, 2400)
        val safe = IntRect(0, 0, 1080, 2400 - 126)
        assertEquals(IntRect(0, 1498, 1080, 1504), videoEdgeProgressRect(screen, 16.0 / 9.0, safe, 6))
        assertEquals(IntRect(60, 2268, 1020, 2274), videoEdgeProgressRect(screen, 0.4, safe, 6))
        assertEquals(IntRect(0, 2268, 1080, 2274), videoEdgeProgressRect(screen, null, safe, 6))
    }

    @Test
    fun thinLineStaysOnTheFrameEdgeWhenTheLeftoverSpaceIsOdd() {
        // Кадр 1080×608 в окне высотой 2401 стоит на 897: остаток 1793 делится с округлением вверх.
        val tall = IntSize(1080, 2401)
        assertEquals(
            IntRect(0, 1499, 1080, 1505),
            videoEdgeProgressRect(tall, 16.0 / 9.0, IntRect(0, 0, 1080, 2401), 6),
        )
        val wide = IntSize(1081, 2400)
        assertEquals(IntRect(61, 2394, 1021, 2400), videoEdgeProgressRect(wide, 0.4, IntRect(0, 0, 1081, 2400), 6))
    }

    @Test
    fun smoothingStopsAskingForFramesSoonAfterThePoll() {
        val clock = StepFrameClock(stepMillis = 16L, limit = 1_000)
        val shown = mutableListOf<Long>()
        val status = VideoPlaybackStatus(VideoStage.READY, VideoTimeline(position = 1_000L), playing = true)
        runBlocking(clock) { followVideoPosition(status, 1f) { shown += it } }
        assertTrue(clock.frames < 40)
        assertEquals(1_400L, shown.last())
    }
}

private fun status(
    position: Long,
    duration: Long = 10_000L,
    playing: Boolean = false,
    ended: Boolean = false,
) = VideoPlaybackStatus(VideoStage.READY, VideoTimeline(position, duration), playing = playing, ended = ended)

private class StepFrameClock(
    private val stepMillis: Long,
    private val limit: Int,
) : MonotonicFrameClock {
    var frames = 0
        private set

    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
        frames += 1
        check(frames <= limit) { "smoothing never stops asking for frames" }
        return onFrame(frames * stepMillis * NANOS_PER_MILLI)
    }
}

private const val NANOS_PER_MILLI = 1_000_000L
