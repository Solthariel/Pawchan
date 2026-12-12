package com.solthariel.pawchan.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemScrollAnchorsTest {
    @Test fun shortTailDoesNotAllocatePositionsForUnreachablePostStarts() {
        val anchors = ItemScrollAnchors(FastScrollTarget(17, 42))
        assertEquals(18, anchors.lastStep)
        assertEquals(FastScrollTarget(17, 0), anchors.target(17f / 18))
        assertEquals(FastScrollTarget(17, 42), anchors.target(1f))
        assertEquals(FastScrollTarget(16, 0), anchors.target(16f / 18))
    }

    @Test fun everyStepHasADistinctReachableTargetAndUsesTheSameInverse() {
        for (end in listOf(FastScrollTarget(0, 500), FastScrollTarget(17, 42), FastScrollTarget(17, 0))) {
            val anchors = ItemScrollAnchors(end)
            val targets = (0..anchors.lastStep).map { step -> anchors.target(step.toFloat() / anchors.lastStep) }
            assertEquals(targets.size, targets.distinct().size)
            targets.forEach { assertEquals(it, anchors.target(anchors.progress(it.index, it.offset))) }
        }
    }

    @Test fun slowMovementCannotReverseEvenWhenEndIsInsideATallPost() {
        val anchors = ItemScrollAnchors(FastScrollTarget(99, 1600))
        var previous = FastScrollTarget(0, 0)
        repeat(10_001) { step ->
            val target = anchors.target(step / 10_000f)
            assertTrue(
                target.index > previous.index || (target.index == previous.index && target.offset >= previous.offset),
            )
            previous = target
        }
        assertEquals(FastScrollTarget(99, 0), anchors.target(99f / 100))
        assertEquals(FastScrollTarget(99, 1600), anchors.target(1f))
    }

    @Test fun thumbMovesInsideATallPostAndMeetsTheNextPostStart() {
        val anchors = ItemScrollAnchors(FastScrollTarget(99, 1600))
        var previous = -1f
        for (offset in 0..1200 step 100) {
            val progress = anchors.progress(40, offset, 1200)
            assertTrue("offset $offset", progress > previous)
            previous = progress
        }
        assertEquals(anchors.progress(41, 0, 300), anchors.progress(40, 1200, 1200), 1e-6f)
        assertEquals(anchors.progress(40, 0), anchors.progress(40, 0, 1200), 0f)
        assertEquals(anchors.progress(40, 0), anchors.progress(40, 500, 0), 0f)
    }

    @Test fun thumbIsContinuousWhereTheLastPostStartsTheTail() {
        val anchors = ItemScrollAnchors(FastScrollTarget(99, 1600))
        assertEquals(anchors.progress(99, 0, 2000), anchors.progress(98, 500, 500), 1e-6f)
        assertEquals(1f, anchors.progress(99, 1600, 2000), 0f)
    }

    @Test fun postStartsKeepTheExactInverseWithTheFraction() {
        val anchors = ItemScrollAnchors(FastScrollTarget(17, 42))
        for (index in 0 until 17) {
            assertEquals(FastScrollTarget(index, 0), anchors.target(anchors.progress(index, 0, 300)))
        }
    }

    @Test fun emptyNonScrollableAndInvalidInputsAreSafe() {
        val anchors = ItemScrollAnchors(FastScrollTarget(0, 0))
        for (progress in listOf(0f, 0.5f, 1f, Float.NaN)) assertEquals(FastScrollTarget(0, 0), anchors.target(progress))
        assertEquals(0f, anchors.progress(0, 0))
    }
}
