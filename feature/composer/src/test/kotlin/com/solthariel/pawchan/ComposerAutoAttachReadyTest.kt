package com.solthariel.pawchan

import com.solthariel.pawchan.composer.ComposerDraftState
import com.solthariel.pawchan.composer.autoAttachReady
import com.solthariel.pawchan.domain.posting.PostingRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerAutoAttachReadyTest {
    @Test
    fun aBoardWithoutFilesGetsNoAutoAttachAndNoLimitError() {
        assertFalse(autoAttachReady(ComposerDraftState(), PostingRules(maxFiles = 0), enabled = true))
    }

    @Test
    fun aFreeEmptyFormOnAnImageBoardIsReady() {
        assertTrue(autoAttachReady(ComposerDraftState(), PostingRules(), enabled = true))
        assertFalse(autoAttachReady(ComposerDraftState(), null, enabled = true))
        assertFalse(autoAttachReady(ComposerDraftState(), PostingRules(), enabled = false))
    }
}
