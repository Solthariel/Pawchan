package com.solthariel.pawchan

import com.solthariel.pawchan.threads.tabScrollPlan
import org.junit.Assert.assertEquals
import org.junit.Test

class TabScrollPlanTest {
    @Test fun neighbourTabSlidesOnePageWithoutJump() {
        val forward = tabScrollPlan(from = 1, target = 2)
        assertEquals(0, forward.jump)
        assertEquals(1, forward.slide)
        val back = tabScrollPlan(from = 2, target = 1)
        assertEquals(0, back.jump)
        assertEquals(-1, back.slide)
    }

    @Test fun farTabSkipsThePagesBetweenAndSlidesTheLastOne() {
        val forward = tabScrollPlan(from = 1, target = 3)
        assertEquals(1, forward.jump)
        assertEquals(1, forward.slide)
        val back = tabScrollPlan(from = 3, target = 0)
        assertEquals(-2, back.jump)
        assertEquals(-1, back.slide)
    }

    @Test fun sameTabDoesNothing() {
        val plan = tabScrollPlan(from = 2, target = 2)
        assertEquals(0, plan.jump)
        assertEquals(0, plan.slide)
    }
}
