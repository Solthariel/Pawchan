package com.solthariel.pawchan.ffmpeg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ResponseRangeHeaderTest {
    @Test fun anExactRangeIsAcceptedAndTheEndBecomesExclusive() {
        val range = ResponseRange.parse("bytes 100-199/1000", 100, -1)
        assertEquals(100L, range.start)
        assertEquals(200L, range.endExclusive)
        assertEquals(1000L, range.total)
    }

    @Test fun aMissingOrMalformedHeaderIsRejected() {
        listOf(null, "", "bytes 1-2", "items 0-1/5", "bytes 0-1/*", "bytes -1-2/5").forEach { header ->
            assertThrows(header, IOException::class.java) { ResponseRange.parse(header, 0, -1) }
        }
    }

    @Test fun aRangeThatStartsElsewhereThanRequestedIsRejected() {
        assertThrows(IOException::class.java) { ResponseRange.parse("bytes 5-9/10", 0, -1) }
    }

    @Test fun theLastByteMustFitInsideTheEntity() {
        assertEquals(10L, ResponseRange.parse("bytes 0-9/10", 0, -1).endExclusive)
        assertThrows(IOException::class.java) { ResponseRange.parse("bytes 0-10/10", 0, -1) }
        assertThrows(IOException::class.java) { ResponseRange.parse("bytes 9-3/10", 9, -1) }
    }

    @Test fun anEntityThatChangedSizeIsRejectedOnlyWhenTheSizeWasKnown() {
        assertEquals(1000L, ResponseRange.parse("bytes 0-9/1000", 0, -1).total)
        assertEquals(1000L, ResponseRange.parse("bytes 0-9/1000", 0, 1000).total)
        assertThrows(IOException::class.java) { ResponseRange.parse("bytes 0-9/1000", 0, 500) }
    }

    @Test fun numbersBeyondLongAreAnIoErrorNotACrash() {
        val huge = "99999999999999999999"
        assertThrows(IOException::class.java) { ResponseRange.parse("bytes 0-$huge/$huge", 0, -1) }
    }
}
