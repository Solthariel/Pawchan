package com.solthariel.pawchan

import com.solthariel.pawchan.domain.security.AppLockDelay
import com.solthariel.pawchan.domain.security.appLockDelayChoices
import com.solthariel.pawchan.security.labelRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockDelayLabelsTest {
    @Test fun everyDelayHasItsOwnStringResource() {
        val ids = AppLockDelay.entries.map { it.labelRes }
        assertEquals(AppLockDelay.entries.size, ids.toSet().size)
        assertTrue(ids.all { it != 0 })
    }

    @Test fun everyOfferedChoiceHasALabel() {
        for (current in AppLockDelay.entries) {
            val offered = appLockDelayChoices(current)
            assertTrue(current in offered)
            assertEquals(offered.size, offered.map { it.labelRes }.toSet().size)
        }
    }

    @Test fun defaultChoicesGoFromShortestToLongest() {
        val millis = appLockDelayChoices(AppLockDelay.IMMEDIATE).map { it.millis }
        assertEquals(millis.sorted(), millis)
    }
}
