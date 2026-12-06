package com.solthariel.pawchan

import com.solthariel.pawchan.thread.keptSearchIndex
import com.solthariel.pawchan.thread.threadSearchAnchor
import com.solthariel.pawchan.thread.threadSearchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThreadSearchTargetTest {
    private val ids = listOf(10L, 30L, 50L, 90L)
    private val positions = ids.associateWith { it.toInt() }

    @Test fun nextAndPreviousStartFromTheVisiblePostInTheMiddle() {
        assertEquals(50L, threadSearchTarget(ids, positions, 40, 1))
        assertEquals(30L, threadSearchTarget(ids, positions, 40, -1))
    }

    @Test fun currentMatchingPostIsSkippedInEitherDirection() {
        assertEquals(50L, threadSearchTarget(ids, positions, 30, 1))
        assertEquals(10L, threadSearchTarget(ids, positions, 30, -1))
    }

    @Test fun navigationWrapsAtBothEnds() {
        assertEquals(10L, threadSearchTarget(ids, positions, 90, 1))
        assertEquals(90L, threadSearchTarget(ids, positions, 10, -1))
    }

    @Test fun missingPostsAreIgnoredAndViewportOrderWinsOverTheResultIndex() {
        assertEquals(50L, threadSearchTarget(ids.reversed() + 999L, positions, 40, 1))
        assertNull(threadSearchTarget(listOf(999L), positions, 40, 1))
    }

    @Test fun anchorIsTheRunningScrollThenTheCurrentMatchOnScreenThenTheFirstVisiblePost() {
        assertEquals(7, threadSearchAnchor(pending = 7, current = 5, currentShown = true, firstVisible = 3))
        assertEquals(5, threadSearchAnchor(pending = null, current = 5, currentShown = true, firstVisible = 3))
        assertEquals(3, threadSearchAnchor(pending = null, current = 5, currentShown = false, firstVisible = 3))
        assertEquals(3, threadSearchAnchor(pending = null, current = null, currentShown = false, firstVisible = 3))
    }

    @Test fun aListAtItsEndNeitherRepeatsTheMatchNorSkipsOne() {
        val all = (0L..93L).toList()
        val places = all.associateWith { it.toInt() }
        // The match is post 90 (index 89); the list cannot scroll further, so post 89 (index 88) stays on top.
        val stalled = threadSearchTarget(all, places, anchor = 88, delta = 1)
        val skipped = threadSearchTarget(all, places, anchor = 88, delta = -1)
        assertEquals(89L, stalled)
        assertEquals(87L, skipped)
        val anchor = threadSearchAnchor(pending = null, current = 89, currentShown = true, firstVisible = 88)
        assertEquals(90L, threadSearchTarget(all, places, anchor, 1))
        assertEquals(88L, threadSearchTarget(all, places, anchor, -1))
    }

    @Test fun aFreshRunOfTheSameSearchFindsTheCurrentMatchAgainOrForgetsIt() {
        assertEquals(2, keptSearchIndex(listOf(10L, 30L), 1, listOf(5L, 10L, 30L)))
        assertEquals(-1, keptSearchIndex(listOf(10L, 30L), 1, listOf(10L, 50L)))
        assertEquals(-1, keptSearchIndex(listOf(10L, 30L), -1, listOf(10L, 30L)))
        assertEquals(-1, keptSearchIndex(emptyList(), 0, listOf(10L)))
    }
}
