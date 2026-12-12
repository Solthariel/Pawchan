package com.solthariel.pawchan.archive

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopiesCheckScheduleTest {
    private val hour = 60
    private val hourMillis = 60 * 60_000L

    @Test
    fun everyCheckIsAlwaysDue() {
        assertTrue(copiesDue(now = 1_000L, last = 1_000L, everyMinutes = 0))
    }

    @Test
    fun neverCheckedIsDue() {
        assertTrue(copiesDue(now = 1_000L, last = null, everyMinutes = hour))
    }

    @Test
    fun beforeTheIntervalCopiesWaitAndAfterItTheyAreDue() {
        val last = 10 * hourMillis
        assertFalse(copiesDue(last + hourMillis - 1, last, hour))
        assertTrue(copiesDue(last + hourMillis, last, hour))
    }

    @Test
    fun aClockThatWentBackDoesNotBlockCopiesForever() {
        assertTrue(copiesDue(now = 1_000L, last = 5 * hourMillis, everyMinutes = 24 * hour))
    }
}
