package com.solthariel.pawchan

import com.solthariel.pawchan.composer.ShownSize
import com.solthariel.pawchan.composer.shownReencodingSize
import com.solthariel.pawchan.core.ui.formatByteSizeForUi
import org.junit.Assert.assertEquals
import org.junit.Test

class ShownReencodingSizeTest {
    @Test
    fun whileMeasuringTheLastKnownSizeStaysInPlaceAsAStandIn() {
        assertEquals(ShownSize("260 КБ", false), shownReencodingSize(true, null, "260 КБ"))
        assertEquals(ShownSize("260 КБ", false), shownReencodingSize(true, 1_000_000L, "260 КБ"))
    }

    @Test
    fun withoutAnyKnownSizeTheStandInIsTheEllipsis() {
        assertEquals(ShownSize("…", false), shownReencodingSize(true, null, null))
    }

    @Test
    fun theSettledResultReplacesTheStandInAndMayChangeTheWidth() {
        assertEquals(ShownSize(formatByteSizeForUi(2_048L), true), shownReencodingSize(false, 2_048L, "260 КБ"))
    }

    @Test
    fun anUnknownResultIsAQuestionMarkNotTheStandIn() {
        assertEquals(ShownSize("?", true), shownReencodingSize(false, null, "260 КБ"))
    }
}
