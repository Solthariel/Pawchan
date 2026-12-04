package com.solthariel.pawchan.domain.statistics

import org.junit.Assert.assertEquals
import org.junit.Test

/** «Время в приложении» копится за запуск и день одной записью с растущим весом. */
class UsageTimeTrackerTest {
    private var clock = 0L
    private var day = 10L
    private val records = mutableListOf<Pair<Long, String>>()
    private val tracker =
        UsageTimeTracker("run", { clock }, { day }) { seconds, identity -> records += seconds to identity }

    @Test fun timeOnScreenGrowsUnderOneIdentityAndPausesWhileHidden() {
        tracker.started()
        clock = 90_000L
        tracker.stopped()
        clock = 500_000L
        tracker.started()
        clock = 530_500L
        tracker.stopped()
        assertEquals(listOf(90L to "time|run|10", 120L to "time|run|10"), records)
    }

    @Test fun savingInTheMiddleNeitherStopsNorDoublesTheCount() {
        tracker.started()
        clock = 60_000L
        tracker.flush()
        tracker.flush()
        clock = 61_000L
        tracker.stopped()
        assertEquals(listOf(60L to "time|run|10", 61L to "time|run|10"), records)
    }

    @Test fun nothingIsSavedWhileHiddenOrBeforeAFullSecond() {
        tracker.flush()
        tracker.stopped()
        tracker.started()
        clock = 999L
        tracker.stopped()
        assertEquals(emptyList<Pair<Long, String>>(), records)
    }

    @Test fun aSecondStartWithoutAStopKeepsTheFirstMoment() {
        tracker.started()
        clock = 5_000L
        tracker.started()
        clock = 8_000L
        tracker.stopped()
        assertEquals(listOf(8L to "time|run|10"), records)
    }

    @Test fun aNewDayStartsItsOwnRecord() {
        tracker.started()
        clock = 30_000L
        tracker.flush()
        day = 11L
        clock = 75_000L
        tracker.stopped()
        assertEquals(listOf(30L to "time|run|10", 45L to "time|run|11"), records)
    }
}
