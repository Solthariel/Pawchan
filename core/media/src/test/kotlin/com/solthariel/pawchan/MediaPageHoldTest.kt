package com.solthariel.pawchan

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.ImageRelease
import com.solthariel.pawchan.media.ImageViewerMotion
import com.solthariel.pawchan.media.ImageViewport
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaViewerNavigation
import com.solthariel.pawchan.media.MediaViewerSelection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Касание во время перелистывания ловит страницу там, где она есть: без скачка к соседнему файлу и без
 * отскока назад. Решённый переход остаётся за страницей и выполняется только в конце доводки.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MediaPageHoldTest {
    @Test
    fun touchDuringTheTurnHoldsThePageInPlaceAndATapLetsTheTurnFinish() =
        runTest {
            val motion = motion()
            motion.frame(shift = Offset(-150f, 0f))
            var next = 0
            val navigation = MediaViewerNavigation(next = { next++ })
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(40)
            runCurrent()
            assertTrue(motion.hold())
            val caught = motion.displacement.x
            assertTrue(caught < -150f && caught > -motion.pageExtent)
            advanceTimeBy(500)
            runCurrent()
            // Палец на экране: страница стоит, где поймана, а переход под пальцем не выполняется.
            assertEquals(caught, motion.displacement.x, 0f)
            assertEquals(0, next)
            motion.finish(ImageRelease.RESTORE, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(1, next)
            assertEquals(-motion.pageExtent, motion.displacement.x, 0f)
        }

    @Test
    fun touchBeforeTheFirstFrameOfTheTurnKeepsTheDecidedFile() =
        runTest {
            val motion = motion()
            motion.frame(shift = Offset(-150f, 0f))
            var next = 0
            val navigation = MediaViewerNavigation(next = { next++ })
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            assertTrue(motion.hold())
            motion.finish(ImageRelease.RESTORE, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(1, next)
        }

    @Test
    fun secondSwipeDuringTheTurnAddsOneMoreFile() =
        runTest {
            val motion = motion()
            val items = listOf(attachment("a"), attachment("b"), attachment("c"), attachment("d"))
            var selected = ""
            val navigation = MediaViewerSelection(items[0], items) { selected = it.id }.navigation()
            motion.frame(shift = Offset(-150f, 0f))
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(40)
            runCurrent()
            assertTrue(motion.hold())
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals("c", selected)
            assertEquals(-2f * motion.pageExtent, motion.displacement.x, 0f)
        }

    @Test
    fun swipesDuringTheTurnStopAtTheLastFile() =
        runTest {
            val motion = motion()
            val items = listOf(attachment("a"), attachment("b"), attachment("c"))
            var selected = ""
            val navigation = MediaViewerSelection(items[1], items) { selected = it.id }.navigation()
            motion.frame(shift = Offset(-150f, 0f))
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(40)
            runCurrent()
            assertTrue(motion.hold())
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals("c", selected)
            assertEquals(-motion.pageExtent, motion.displacement.x, 0f)
        }

    @Test
    fun oppositeFlingDuringTheTurnReturnsToTheSameFile() =
        runTest {
            val motion = motion()
            motion.frame(shift = Offset(-150f, 0f))
            var pages = 0
            val navigation = MediaViewerNavigation(next = { pages++ }, previous = { pages++ })
            motion.finish(ImageRelease.NEXT, Offset.Zero, navigation, {})
            advanceTimeBy(40)
            runCurrent()
            assertTrue(motion.hold())
            motion.finish(ImageRelease.PREVIOUS, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(0, pages)
            assertEquals(Offset.Zero, motion.displacement)
        }

    @Test
    fun touchDuringRestoreCatchesThePageAndKeepsTheCurrentFile() =
        runTest {
            val motion = motion()
            motion.frame(shift = Offset(-40f, 0f))
            var pages = 0
            val navigation = MediaViewerNavigation(next = { pages++ }, previous = { pages++ })
            motion.finish(ImageRelease.RESTORE, Offset.Zero, navigation, {})
            advanceTimeBy(40)
            runCurrent()
            assertTrue(motion.hold())
            val caught = motion.displacement.x
            // Раньше касание сбрасывало страницу в центр рывком.
            assertTrue(caught < 0f && caught > -40f)
            motion.finish(ImageRelease.RESTORE, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(0, pages)
            assertEquals(Offset.Zero, motion.displacement)
        }

    @Test
    fun finishedTurnLeavesNothingToCarry() =
        runTest {
            val motion = motion()
            motion.frame(shift = Offset(150f, 0f))
            var previous = 0
            val navigation = MediaViewerNavigation(previous = { previous++ })
            motion.finish(ImageRelease.PREVIOUS, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(1, previous)
            assertTrue(motion.hold())
            motion.finish(ImageRelease.RESTORE, Offset.Zero, navigation, {})
            advanceTimeBy(1_000)
            runCurrent()
            // Переход уже выполнен: новое касание не повторяет его.
            assertEquals(1, previous)
        }

    private fun TestScope.motion(): ImageViewerMotion {
        val motion = ImageViewerMotion(backgroundScope + Clock(testScheduler))
        motion.resize(ImageViewport(400f, 800f, 400f, 800f))
        return motion
    }

    private fun attachment(id: String): MediaAttachmentUi =
        MediaAttachmentUi(
            MediaAttachmentSource(id, "$id.png", "https://example.com/$id.png", null),
            null,
            AttachmentViewer.IMAGE,
        )

    private class Clock(
        private val scheduler: TestCoroutineScheduler,
    ) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(16)
            return onFrame(scheduler.currentTime * 1_000_000)
        }
    }
}
