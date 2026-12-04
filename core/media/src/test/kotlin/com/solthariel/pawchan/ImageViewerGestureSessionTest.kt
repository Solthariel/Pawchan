package com.solthariel.pawchan

import com.solthariel.pawchan.media.ImageGestureMode
import com.solthariel.pawchan.media.ImageGestureSample
import com.solthariel.pawchan.media.ImageRelease
import com.solthariel.pawchan.media.ImageTransform
import com.solthariel.pawchan.media.ImageViewerGestureSession
import com.solthariel.pawchan.media.ImageViewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageViewerGestureSessionTest {
    private val viewport = ImageViewport(300f, 400f, 300f, 400f)

    @Test
    fun smallMovementDoesNotStealTaps() {
        val session = ImageViewerGestureSession(ImageTransform())
        assertFalse(session.move(sample(3f, 2f), viewport, 10f))
        assertEquals(ImageGestureMode.WAITING, session.mode)
    }

    @Test
    fun slowSwipePagesInBothDirections() {
        val forward = ImageViewerGestureSession(ImageTransform())
        forward.move(sample(-180f, 2f), viewport, 10f)
        assertEquals(ImageRelease.NEXT, forward.release(viewport, 0f, 0f, 800f))
        val backward = ImageViewerGestureSession(ImageTransform())
        backward.move(sample(180f, 2f), viewport, 10f)
        assertEquals(ImageRelease.PREVIOUS, backward.release(viewport, 0f, 0f, 800f))
    }

    @Test
    fun shortSlowSwipeRestoresButCommittedFlingPages() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(-40f, 0f), viewport, 10f)
        assertEquals(ImageRelease.RESTORE, session.release(viewport, -10f, 0f, 800f))
        assertEquals(ImageRelease.NEXT, session.release(viewport, -1000f, 0f, 800f))
        assertEquals(ImageRelease.RESTORE, session.release(viewport, 1000f, 0f, 800f))
    }

    @Test
    fun zoomedImagePansAndHandsOffToPagingAtTheEdge() {
        val session = ImageViewerGestureSession(ImageTransform(2f))
        session.move(sample(-60f, 1f), viewport, 10f)
        assertEquals(ImageGestureMode.PAN, session.mode)
        assertEquals(-60f, session.transform.x, 0f)
        session.move(sample(-140f, 1f), viewport, 10f)
        assertEquals(ImageGestureMode.PAGE, session.mode)
        assertEquals(-150f, session.transform.x, 0f)
        assertEquals(-50f, session.travelX, 0f)
    }

    @Test
    fun claimedVerticalCloseCannotTurnIntoPinch() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(1f, 220f), viewport, 10f)
        assertEquals(ImageRelease.CLOSE, session.release(viewport, 0f, 0f, 800f))
        assertTrue(session.move(sample(0f, 0f, 2), viewport, 10f))
        assertEquals(ImageGestureMode.CLOSE, session.mode)
        assertEquals(220f, session.travelY, 0f)
        assertEquals(ImageRelease.CLOSE, session.release(viewport, 0f, 0f, 800f))
    }

    @Test
    fun verticalDriftClosesFromTheSlopAndSidewaysSwipeCannotPage() {
        val session = ImageViewerGestureSession(ImageTransform())
        assertTrue(session.move(sample(1f, 12f), viewport, 10f))
        // Закрытие идёт за пальцем с порога касания, без мёртвой зоны.
        assertEquals(ImageGestureMode.CLOSE, session.mode)
        assertEquals(12f, session.travelY, 0f)
        // Как в эталоне: начав тянуть файл по вертикали, страницу уже не листнуть.
        session.move(sample(-180f, 1f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, session.mode)
        assertEquals(ImageRelease.RESTORE, session.release(viewport, -1000f, 0f, 800f))
    }

    @Test
    fun horizontalSwipePagesButPageCannotBecomeClose() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(-180f, 1f), viewport, 10f)
        assertEquals(ImageGestureMode.PAGE, session.mode)
        assertEquals(ImageRelease.NEXT, session.release(viewport, 0f, 0f, 800f))
        session.move(sample(0f, 300f), viewport, 10f)
        assertEquals(ImageGestureMode.PAGE, session.mode)
    }

    /** Thumb arc: starts downward, then sweeps right. Like the reference, it stays a close. */
    @Test
    fun thumbArcToTheRightStillClosesAndNeverPages() {
        val early = ImageViewerGestureSession(ImageTransform())
        early.move(sample(8f, 20f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, early.mode)
        early.move(sample(60f, 15f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, early.mode)
        assertEquals(ImageRelease.RESTORE, early.release(viewport, 1200f, 300f, 400f))
        val claimed = ImageViewerGestureSession(ImageTransform())
        claimed.move(sample(2f, 40f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, claimed.mode)
        claimed.move(sample(90f, 5f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, claimed.mode)
        assertEquals(ImageRelease.RESTORE, claimed.release(viewport, 1200f, 0f, 400f))
    }

    @Test
    fun diagonalBetweenThirtyAndSixtyDegreesIsANeutralPanThatNeverPagesByItself() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(-40f, 60f), viewport, 10f)
        assertEquals(ImageGestureMode.PAN, session.mode)
        assertEquals(0f, session.transform.x, 0f)
        assertEquals(ImageRelease.FLING, session.release(viewport, -1000f, 0f, 800f))
    }

    /** Like the reference, a fast flick closes with barely any travel: the threshold has no floor. */
    @Test
    fun fastFlickClosesWithBarelyAnyTravel() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(2f, 14f), viewport, 10f)
        session.move(sample(-1f, 12f), viewport, 10f)
        assertEquals(ImageGestureMode.CLOSE, session.mode)
        assertEquals(ImageRelease.CLOSE, session.release(viewport, 0f, 8000f, 400f))
    }

    @Test
    fun honestSwipeDownStillCloses() {
        val slow = ImageViewerGestureSession(ImageTransform())
        slow.move(sample(3f, 210f), viewport, 10f)
        assertEquals(ImageRelease.CLOSE, slow.release(viewport, 0f, 0f, 400f))
        val fast = ImageViewerGestureSession(ImageTransform())
        fast.move(sample(4f, 60f), viewport, 10f)
        assertEquals(ImageRelease.CLOSE, fast.release(viewport, 0f, 3000f, 400f))
    }

    /** A diagonal start is a neutral pan; a sharp sideways move pages, starting under the finger. */
    @Test
    fun diagonalDriftClaimedByASharpSidewaysMoveStartsUnderTheFinger() {
        val session = ImageViewerGestureSession(ImageTransform())
        assertTrue(session.move(sample(-8f, 10f), viewport, 10f))
        assertEquals(ImageGestureMode.PAN, session.mode)
        // Пологий ход в той же нейтральной дуге листание не начинает, как и в эталоне.
        session.move(sample(-12f, 9f), viewport, 10f)
        assertEquals(ImageGestureMode.PAN, session.mode)
        session.move(sample(-30f, 5f), viewport, 10f)
        assertEquals(ImageGestureMode.PAGE, session.mode)
        assertEquals(-30f, session.travelX, 0f)
    }

    @Test
    fun pageCaughtInMotionContinuesFromItsOffsetAndCountsOnlyTheFingersOwnTravel() {
        val tap = ImageViewerGestureSession(ImageTransform())
        tap.grab(-200f, null)
        assertEquals(ImageGestureMode.PAGE, tap.mode)
        assertEquals(-200f, tap.travelX, 0f)
        // Палец не двигался: сдвиг пойманной страницы сам ничего не решает.
        assertEquals(ImageRelease.RESTORE, tap.release(viewport, 0f, 0f, 400f))
        val onward = ImageViewerGestureSession(ImageTransform())
        onward.grab(-200f, null)
        onward.move(sample(-30f, 0f), viewport, 10f)
        assertEquals(-230f, onward.travelX, 0f)
        assertEquals(ImageRelease.NEXT, onward.release(viewport, -900f, 0f, 400f))
        val back = ImageViewerGestureSession(ImageTransform())
        back.grab(-200f, null)
        back.move(sample(40f, 0f), viewport, 10f)
        assertEquals(ImageRelease.PREVIOUS, back.release(viewport, 900f, 0f, 400f))
    }

    @Test
    fun closeCaughtWhileReturningContinuesFromTheSamePlace() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.grab(0f, 120f)
        assertEquals(ImageGestureMode.CLOSE, session.mode)
        session.move(sample(0f, 100f), viewport, 10f)
        assertEquals(220f, session.travelY, 0f)
        assertEquals(ImageRelease.CLOSE, session.release(viewport, 0f, 0f, 400f))
    }

    @Test
    fun secondFingerCannotTurnAMovingPageIntoPinch() {
        val moving = ImageViewerGestureSession(ImageTransform())
        moving.move(sample(-60f, 0f), viewport, 10f)
        assertTrue(moving.pinchLocked)
        assertTrue(moving.move(sample(0f, 0f, 2), viewport, 10f))
        assertEquals(ImageGestureMode.PAGE, moving.mode)
        assertEquals(-60f, moving.travelX, 0f)
        val fresh = ImageViewerGestureSession(ImageTransform())
        fresh.move(sample(-12f, 0f), viewport, 10f)
        assertFalse(fresh.pinchLocked)
        fresh.move(sample(0f, 0f, 2), viewport, 10f)
        assertEquals(ImageGestureMode.TRANSFORM, fresh.mode)
        val caught = ImageViewerGestureSession(ImageTransform())
        caught.grab(-5f, null)
        assertTrue(caught.pinchLocked)
    }

    @Test
    fun pageTravelStopsAtTheLastFileSoAReversedDragAnswersAtOnce() {
        val session = ImageViewerGestureSession(ImageTransform())
        session.move(sample(-80f, 0f), viewport, 10f)
        assertEquals(0f, session.confine(0f, 316f), 0f)
        session.move(sample(30f, 0f), viewport, 10f)
        assertEquals(30f, session.travelX, 0f)
        assertEquals(ImageRelease.PREVIOUS, session.release(viewport, 900f, 0f, 400f))
    }

    private fun sample(
        dx: Float,
        dy: Float,
        pointers: Int = 1,
    ): ImageGestureSample = ImageGestureSample(dx, dy, 1f, 150f, 200f, pointers)
}
