package com.solthariel.pawchan

import androidx.compose.foundation.lazy.LazyListState
import com.solthariel.pawchan.thread.scrollToThreadPost
import com.solthariel.pawchan.thread.threadPostIsNear
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadPostScrollTest {
    @Test
    fun unmeasuredListDoesNotStartAnAnimation() =
        runTest {
            val list = LazyListState()
            list.scrollToThreadPost(500)
            assertEquals(0, list.firstVisibleItemIndex)
            assertEquals(false, list.isScrollInProgress)
        }

    @Test
    fun negativeTargetIsIgnoredWithoutAFrameClock() =
        runTest {
            val list = LazyListState()
            list.scrollToThreadPost(-1)
            assertEquals(0, list.firstVisibleItemScrollOffset)
            assertEquals(false, list.isScrollInProgress)
        }

    @Test
    fun postsWithinAScreenOfTheVisibleOnesAreNearAndFartherOnesAreAJump() {
        // Posts 10..13 are on screen: four posts fit, so 6..17 scroll smoothly.
        assertTrue(threadPostIsNear(12, 10, 13))
        assertTrue(threadPostIsNear(17, 10, 13))
        assertTrue(threadPostIsNear(6, 10, 13))
        assertFalse(threadPostIsNear(18, 10, 13))
        assertFalse(threadPostIsNear(5, 10, 13))
        assertFalse(threadPostIsNear(94, 0, 6))
    }
}
