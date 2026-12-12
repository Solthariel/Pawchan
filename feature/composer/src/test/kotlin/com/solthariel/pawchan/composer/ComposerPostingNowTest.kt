package com.solthariel.pawchan.composer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerPostingNowTest {
    @Test
    fun theSideColumnsLeaveWhileThePostIsGoingOutAndJustSent() {
        assertTrue(postingNow(ComposerProgressState(submitting = true)))
        assertTrue(postingNow(ComposerProgressState(sent = true)))
    }

    @Test
    fun otherWaitingDoesNotHideTheColumns() {
        assertFalse(postingNow(ComposerProgressState()))
        assertFalse(postingNow(ComposerProgressState(captchaLoading = true)))
        assertFalse(postingNow(ComposerProgressState(captchaSelecting = true)))
    }
}
