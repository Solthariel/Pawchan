package com.solthariel.pawchan.composer

import com.solthariel.pawchan.domain.posting.ReplyAttachment
import org.junit.Assert.assertEquals
import org.junit.Test

class ComposerAttachedNamesTest {
    private val png = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

    private val file = ComposerAttachment(ReplyAttachment("02-cry.png", "image/png", png))

    private fun draft() = ComposerDraftState(attachments = listOf(file))

    @Test
    fun namesAreTheFileNamesOfTheDraft() {
        assertEquals(setOf("02-cry.png"), draft().attachedFileNames)
    }

    @Test
    fun aRestoredDraftReportsTheSameNames() {
        // Форму закрыли и открыли снова: картинка вернулась из черновика, и автоприкреплению нужно узнать её по имени.
        val restored = draft().toStoredDraft().toComposerDraft()
        assertEquals(draft().attachedFileNames, restored.attachedFileNames)
    }

    @Test
    fun anEmptyDraftHasNoNames() {
        assertEquals(emptySet<String>(), ComposerDraftState().attachedFileNames)
    }
}
