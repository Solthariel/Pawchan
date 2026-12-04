package com.solthariel.pawchan

import com.solthariel.pawchan.media.FAST_FLIP_SETTLE_MILLIS
import com.solthariel.pawchan.media.FAST_FLIP_WINDOW_MILLIS
import com.solthariel.pawchan.media.ViewerFlipPace
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerFlipPaceTest {
    @Test fun unhurriedPageChangesOpenVideoAtOnce() {
        val pace = ViewerFlipPace()
        assertEquals(0L, pace.pageChanged(10_000L))
        assertEquals(0L, pace.pageChanged(10_000L + FAST_FLIP_WINDOW_MILLIS))
        assertEquals(0L, pace.pageChanged(60_000L))
    }

    @Test fun pagesReachedInQuickSuccessionWaitBeforeOpening() {
        val pace = ViewerFlipPace()
        pace.pageChanged(10_000L)
        assertEquals(FAST_FLIP_SETTLE_MILLIS, pace.pageChanged(10_999L))
        assertEquals(FAST_FLIP_SETTLE_MILLIS, pace.pageChanged(11_300L))
        assertEquals(0L, pace.pageChanged(12_300L))
    }

    @Test fun closingTheViewerForgetsThePace() {
        val pace = ViewerFlipPace()
        pace.pageChanged(10_000L)
        pace.reset()
        assertEquals(0L, pace.pageChanged(10_100L))
    }
}
