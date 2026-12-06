package com.solthariel.pawchan

import com.solthariel.pawchan.composer.captchaRows
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptchaRowsTest {
    @Test fun aChallengeIsAlwaysAtLeastTwoRowsTall() {
        assertEquals(2, captchaRows(0))
        assertEquals(2, captchaRows(1))
        assertEquals(2, captchaRows(4))
    }

    @Test fun usualEightChoicesAreTwoRowsAndMoreChoicesGrowTheGrid() {
        assertEquals(2, captchaRows(8))
        assertEquals(3, captchaRows(9))
        assertEquals(3, captchaRows(12))
        assertEquals(4, captchaRows(13))
    }
}
