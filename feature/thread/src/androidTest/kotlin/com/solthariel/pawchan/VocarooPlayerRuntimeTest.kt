package com.solthariel.pawchan

import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.thread.vocaroo.VocarooDownloads
import com.solthariel.pawchan.thread.vocaroo.VocarooHttpException
import com.solthariel.pawchan.thread.vocaroo.VocarooPlayer
import com.solthariel.pawchan.thread.vocaroo.VocarooRequest
import com.solthariel.pawchan.thread.vocaroo.VocarooState
import com.solthariel.pawchan.thread.vocaroo.VocarooTransport
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Настоящий MediaPlayer: нужен звук, поэтому запись подменяется короткой тишиной в WAV. */
class VocarooPlayerRuntimeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val directory = File(instrumentation.targetContext.cacheDir, "vocaroo-player-test")
    private val downloadsStarted = AtomicInteger()
    private val broken = AtomicBoolean(false)
    private val player = VocarooPlayer(VocarooDownloads(transport(), directory, log = {}))

    @After fun cleanUp() {
        onMain { player.release() }
        directory.deleteRecursively()
    }

    @Test fun firstTapDownloadsPlaysAndRemembersTheDuration() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        assertEquals("rec1", player.state.id)
        assertFalse(player.state.failed)
        assertTrue(player.state.duration > 0)
        assertEquals(player.state.duration, player.duration("rec1"))
        assertEquals(1, downloadsStarted.get())
    }

    @Test fun tappingTheSameRecordingPausesAndResumesIt() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        onMain { player.toggle("rec1") }
        assertFalse(player.state.playing)
        onMain { player.toggle("rec1") }
        assertTrue(player.state.playing)
    }

    @Test fun anotherRecordingReplacesThePreviousOne() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        onMain { player.toggle("rec2") }
        waitUntil { player.state.playing && player.state.id == "rec2" }
        assertEquals("rec2", player.state.id)
    }

    @Test fun cachedRecordingIsPlayedWithoutDownloadingItAgain() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        onMain { player.release() }
        assertNull(player.state.id)
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        assertEquals(1, downloadsStarted.get())
    }

    @Test fun missingRecordingFailsOnceAndCanBeRetried() {
        broken.set(true)
        onMain { player.toggle("rec1") }
        waitUntil { player.state.failed }
        assertEquals("rec1", player.state.id)
        assertFalse(player.state.playing)
        broken.set(false)
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        assertFalse(player.state.failed)
    }

    @Test fun releaseResetsEverythingAndSeekPauseAreHarmlessAfterwards() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        onMain { player.release() }
        assertEquals(VocarooState(), player.state)
        onMain {
            player.seek("rec1", 0.5f)
            player.pause()
        }
        assertFalse(player.state.playing)
        assertEquals(0, player.state.position)
    }

    @Test fun seekMovesThePlaybackPositionWithinTheRecording() {
        onMain { player.toggle("rec1") }
        waitUntil { player.state.playing }
        onMain {
            player.pause()
            player.seek("rec1", 0.5f)
        }
        assertEquals(player.state.duration / 2, player.state.position)
        onMain { player.seek("other", 0.9f) }
        assertEquals(player.state.duration / 2, player.state.position)
    }

    private fun transport() =
        VocarooTransport { request: VocarooRequest, target: File, onProgress ->
            downloadsStarted.incrementAndGet()
            if (broken.get()) throw VocarooHttpException(NOT_FOUND)
            target.writeBytes(silentWav())
            onProgress(1f)
        }

    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MILLIS)
        assertTrue("condition not reached in time", condition())
    }

    /** Три секунды тишины: 8 кГц, моно, 16 бит; хватает, чтобы запись не закончилась посреди теста. */
    private fun silentWav(): ByteArray {
        val data = SAMPLE_RATE * 2 * DURATION_SECONDS
        val header = ByteBuffer.allocate(WAV_HEADER).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(WAV_HEADER - 8 + data)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(data)
        return header.array() + ByteArray(data)
    }

    private companion object {
        const val NOT_FOUND = 404
        const val TIMEOUT_MILLIS = 15_000L
        const val POLL_MILLIS = 50L
        const val SAMPLE_RATE = 8_000
        const val WAV_HEADER = 44
        const val DURATION_SECONDS = 3
    }
}
