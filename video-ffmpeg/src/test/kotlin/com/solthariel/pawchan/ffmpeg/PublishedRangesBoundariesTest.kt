package com.solthariel.pawchan.ffmpeg

import org.junit.Assert.assertEquals
import org.junit.Test

class PublishedRangesBoundariesTest {
    @Test fun aNegativePositionIsAnError() {
        assertEquals(PublishedRanges.INVALID_POSITION, PublishedRanges.available(-1, 100, 900, 1000, 1000))
    }

    @Test fun readingAtOrPastTheKnownEndIsTheEndOfInput() {
        assertEquals(PublishedRanges.END_OF_INPUT, PublishedRanges.available(1000, 100, 900, 1000, 1000))
        assertEquals(PublishedRanges.END_OF_INPUT, PublishedRanges.available(5000, 100, 900, 1000, 1000))
    }

    @Test fun insideThePrefixOnlyTheRestOfThePrefixIsReadable() {
        assertEquals(90L, PublishedRanges.available(10, 100, 900, 1000, 1000))
        assertEquals(100L, PublishedRanges.available(0, 100, 900, 1000, 1000))
    }

    @Test fun theGapBetweenPrefixAndTailHasNothingToRead() {
        assertEquals(0L, PublishedRanges.available(500, 100, 900, 1000, 1000))
        assertEquals(0L, PublishedRanges.available(100, 100, 900, 1000, 1000))
    }

    @Test fun insideTheTailTheRestOfTheTailIsReadable() {
        assertEquals(50L, PublishedRanges.available(950, 100, 900, 1000, 1000))
        assertEquals(100L, PublishedRanges.available(900, 100, 900, 1000, 1000))
    }

    @Test fun nothingIsReadablePastTheTotal() {
        assertEquals(30L, PublishedRanges.available(950, 100, 900, 1000, 980))
    }

    @Test fun anUnknownTotalNeverReportsTheEnd() {
        assertEquals(90L, PublishedRanges.available(10, 100, 900, 1000, -1))
        assertEquals(0L, PublishedRanges.available(5000, 100, 900, 1000, -1))
    }
}
