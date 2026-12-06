package com.solthariel.pawchan

import android.widget.FrameLayout
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.video.VideoEngineBackend
import com.solthariel.pawchan.media.video.VideoEvent
import com.solthariel.pawchan.media.video.VideoPipHandoff
import com.solthariel.pawchan.media.video.VideoPipRequest
import com.solthariel.pawchan.media.video.VideoPipWindow
import com.solthariel.pawchan.media.video.VideoPlaybackSession
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import com.solthariel.pawchan.media.video.replacePipVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPipReplaceTest {
    private val handoff = VideoPipHandoff()

    @After fun forgetWindow() {
        handoff.window = null
        handoff.pending = null
    }

    @Test fun openWindowTakesTheNextVideoAndNoSecondWindowIsRequested() =
        runTest {
            val next = pipReplaceRequest(backgroundScope, "next", mutableListOf())
            val taken = mutableListOf<VideoPipRequest>()
            handoff.window = VideoPipWindow { request -> taken.add(request) }
            try {
                assertTrue(handoff.offer(next))
                assertSame(next, taken.single())
                assertNull(handoff.pending)
            } finally {
                next.session.close()
            }
        }

    @Test fun absentOrClosingWindowLeavesTheRequestForAFreshOne() =
        runTest {
            val next = pipReplaceRequest(backgroundScope, "next", mutableListOf())
            try {
                assertFalse(handoff.offer(next))
                assertSame(next, handoff.pending)
                handoff.pending = null
                handoff.window = VideoPipWindow { false }
                assertFalse(handoff.offer(next))
                assertSame(next, handoff.pending)
            } finally {
                next.session.close()
            }
        }

    @Test fun pendingRequestsAreIsolatedAndClosedWithTheirOwner() =
        runTest {
            val first = VideoPipHandoff()
            val second = VideoPipHandoff()
            val request = pipReplaceRequest(backgroundScope, "pending", mutableListOf())
            request.session.inPip = true
            try {
                assertFalse(first.offer(request))
                assertNull(second.pending)
                first.close()
                assertNull(first.pending)
                assertFalse(request.session.inPip)
            } finally {
                first.close()
                second.close()
                request.session.close()
            }
        }

    @Test fun nextVideoTakesTheWindowOnlyAfterTheOldOneStoppedAndLeftIt() =
        runTest {
            val log = mutableListOf<String>()
            val old = VideoPlaybackSession(PipReplaceEngine("old", log), backgroundScope, "file:///old.mp4")
            val next = pipReplaceRequest(backgroundScope, "new", log)
            try {
                replacePipVideo(old, next, release = { log += "window left" }, show = { log += "window taken" })
                val expected = listOf("old paused", "window left", "old closed", "window taken", "viewer closed")
                assertEquals(expected, log)
            } finally {
                next.session.close()
            }
        }
}

private fun pipReplaceRequest(
    scope: CoroutineScope,
    name: String,
    log: MutableList<String>,
): VideoPipRequest {
    val video =
        MediaAttachmentUi(
            MediaAttachmentSource(name, "$name.mp4", "https://example.org/$name.mp4", null),
            null,
            AttachmentViewer.VIDEO,
            MediaKind.VIDEO,
        )
    val session = VideoPlaybackSession(PipReplaceEngine(name, log), scope, "file:///$name.mp4")
    return VideoPipRequest(video, session, null, { log += "viewer closed" })
}

private class PipReplaceEngine(
    private val name: String,
    private val log: MutableList<String>,
) : VideoEngineBackend {
    override fun open(
        source: String,
        software: Boolean,
        onEvent: (VideoEvent, VideoPlaybackStatus) -> Unit,
    ) = Unit

    override fun attach(view: FrameLayout) = Unit

    override fun detach(view: FrameLayout) = Unit

    override fun play() = Unit

    override fun pause() {
        log += "$name paused"
    }

    override fun seekTo(position: Long) = Unit

    override fun volume(percent: Int) = Unit

    override fun muted(value: Boolean) = Unit

    override fun speed(milli: Int) = milli

    override fun stop() = Unit

    override fun close() {
        log += "$name closed"
    }
}
