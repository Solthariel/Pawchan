package com.solthariel.pawchan.data.database

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexPruneScheduleTest {
    @Test
    fun theFirstWriteAfterStartPrunesWhateverTheClockSays() {
        assertTrue(pruneDue(0L, null))
        assertTrue(pruneDue(System.currentTimeMillis(), null))
    }

    @Test
    fun laterWritesPruneOnlyOnceADay() {
        assertFalse(pruneDue(PRUNE_INTERVAL_MILLIS - 1, 0L))
        assertTrue(pruneDue(PRUNE_INTERVAL_MILLIS, 0L))
    }
}
