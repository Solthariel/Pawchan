package com.solthariel.pawchan.composer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerAutoAttachDraftTest {
    @Test
    fun offerMarkSurvivesImportAndBelongsToTheDraft() {
        val offered = ComposerDraftState(resetId = 0).withAutoAttachOffered()
        assertTrue(offered.withImportId(7L, ComposerDraftActivity.LOADING_FILES).autoAttachOffered)
        assertTrue(offered.withImportId(7L, ComposerDraftActivity.IDLE).autoAttachOffered)
    }

    @Test
    fun aNewDraftWithTheSameNumberIsOfferedAgain() {
        // Сессия треда пересоздана: номер черновика снова 0, но отметка у нового черновика пустая.
        assertFalse(ComposerDraftState(resetId = 0).autoAttachOffered)
        assertFalse(ComposerDraftState(resetId = 1).autoAttachOffered)
    }
}
