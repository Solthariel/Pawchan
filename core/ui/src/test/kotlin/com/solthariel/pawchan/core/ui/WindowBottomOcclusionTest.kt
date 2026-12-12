package com.solthariel.pawchan.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowBottomOcclusionTest {
    @Test fun keyboardAndNavigationNeverDoubleCountTheCoveredArea() {
        assertEquals(300, windowBottomOcclusion(48, 300))
        assertEquals(300, windowBottomOcclusion(0, 300))
        assertEquals(48, windowBottomOcclusion(48, 0))
        assertEquals(0, windowBottomOcclusion(0, 0))
    }

    @Test
    fun aNewWindowStartsFromTheHostInsetUntilItsOwnArrive() {
        assertEquals(144, firstFrameBottomInset(own = 0, host = 144))
        assertEquals(144, firstFrameBottomInset(own = 144, host = 144))
        assertEquals(900, firstFrameBottomInset(own = 900, host = 144))
        assertEquals(0, firstFrameBottomInset(own = 0, host = 0))
    }

    @Test
    fun onlyTheKeyboardPartAboveTheNavigationBarCountsAsKeyboard() {
        assertEquals(252, keyboardAboveNavigation(48, 300))
        assertEquals(0, keyboardAboveNavigation(48, 0))
        assertEquals(0, keyboardAboveNavigation(48, 48))
        assertEquals(0, keyboardAboveNavigation(0, 0))
    }

    @Test
    fun aKeyboardAlreadyOnScreenWhenTheWindowOpensCountsAsNothing() {
        val first = keyboardBaseline(inherited = null, extra = 600)
        assertEquals(0, 600 - first)
        val folding = keyboardBaseline(inherited = first, extra = 300)
        assertEquals(0, 300 - folding)
        assertEquals(0, 0 - keyboardBaseline(inherited = folding, extra = 0))
    }

    @Test
    fun aKeyboardThatAppearsAfterwardsCountsInFull() {
        val lowest = keyboardBaseline(inherited = 0, extra = 0)
        assertEquals(560, 560 - keyboardBaseline(inherited = lowest, extra = 560))
        assertEquals(280, 280 - keyboardBaseline(inherited = lowest, extra = 280))
    }
}
