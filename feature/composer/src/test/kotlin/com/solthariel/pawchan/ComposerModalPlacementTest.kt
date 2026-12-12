package com.solthariel.pawchan

import com.solthariel.pawchan.composer.modalTop
import org.junit.Assert.assertEquals
import org.junit.Test

class ComposerModalPlacementTest {
    @Test fun withoutKeyboardTheWindowIsCentered() {
        assertEquals(700, modalTop(area = 1800, height = 400, keyboard = 0))
    }

    @Test fun aKeyboardThatDoesNotReachTheWindowLeavesItWhereItWas() {
        assertEquals(700, modalTop(area = 1800, height = 400, keyboard = 600))
        assertEquals(700, modalTop(area = 1800, height = 400, keyboard = 700))
    }

    @Test fun aKeyboardThatWouldCoverTheWindowPushesItUpByTheOverlapOnly() {
        assertEquals(500, modalTop(area = 1800, height = 400, keyboard = 900))
        assertEquals(0, modalTop(area = 1800, height = 1800, keyboard = 900))
    }

    @Test fun theSamePlaceWhetherTheKeyboardIsOpeningOrClosing() {
        val closed = modalTop(area = 1800, height = 400, keyboard = 0)
        val opening = (0..600 step 100).map { modalTop(area = 1800, height = 400, keyboard = it) }
        assertEquals(listOf(closed), opening.distinct())
    }
}
