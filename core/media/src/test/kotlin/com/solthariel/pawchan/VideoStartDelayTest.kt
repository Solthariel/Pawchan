package com.solthariel.pawchan

import android.widget.FrameLayout
import com.solthariel.pawchan.media.video.VideoEngineBackend
import com.solthariel.pawchan.media.video.VideoEvent
import com.solthariel.pawchan.media.video.VideoPlaybackSession
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Пауза быстрого листания: видео открывается, только если на странице задержались. */
class VideoStartDelayTest {
    @Test
    fun delayedStartOpensTheSourceOnlyAfterThePause() =
        runTest {
            val engine = StartDelayEngine()
            val session = VideoPlaybackSession(engine, backgroundScope, START_DELAY_URL)
            try {
                session.startAt(0L, playing = true, delayMillis = 500L)
                delay(499L)
                assertEquals(0, engine.opens)
                assertFalse(session.opened)
                delay(2L)
                assertEquals(1, engine.opens)
                assertTrue(session.opened)
            } finally {
                session.close()
            }
        }

    @Test
    fun leavingDuringThePauseNeverOpensTheSource() =
        runTest {
            val engine = StartDelayEngine()
            val session = VideoPlaybackSession(engine, backgroundScope, START_DELAY_URL)
            session.startAt(0L, playing = true, delayMillis = 500L)
            delay(200L)
            session.close()
            delay(1_000L)
            assertEquals(0, engine.opens)
            assertFalse(session.opened)
        }

    @Test
    fun retryDuringThePauseOpensAtOnceAndOnlyOnce() =
        runTest {
            val engine = StartDelayEngine()
            val session = VideoPlaybackSession(engine, backgroundScope, START_DELAY_URL)
            try {
                session.startAt(0L, playing = true, delayMillis = 500L)
                delay(100L)
                session.retry()
                delay(1L)
                assertEquals(1, engine.opens)
                delay(1_000L)
                assertEquals(1, engine.opens)
            } finally {
                session.close()
            }
        }

    @Test
    fun startWithoutAPauseOpensAsBefore() =
        runTest {
            val engine = StartDelayEngine()
            val session = VideoPlaybackSession(engine, backgroundScope, START_DELAY_URL)
            try {
                session.startAt(0L)
                delay(1L)
                assertEquals(1, engine.opens)
                assertTrue(session.opened)
            } finally {
                session.close()
            }
        }
}

private class StartDelayEngine : VideoEngineBackend {
    var opens = 0
        private set

    override fun open(
        source: String,
        software: Boolean,
        onEvent: (VideoEvent, VideoPlaybackStatus) -> Unit,
    ) {
        opens++
    }

    override fun attach(view: FrameLayout) = Unit

    override fun detach(view: FrameLayout) = Unit

    override fun play() = Unit

    override fun pause() = Unit

    override fun seekTo(position: Long) = Unit

    override fun volume(percent: Int) = Unit

    override fun muted(value: Boolean) = Unit

    override fun speed(milli: Int): Int = milli

    override fun stop() = Unit

    override fun close() = Unit
}

private const val START_DELAY_URL = "file:///movie.mp4"
