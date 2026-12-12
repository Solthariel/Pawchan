package com.solthariel.pawchan.autoattach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoAttachOffersTest {
    private val pick = AutoPick(AutoFile("a.png", 1L), AutoCursor("a.png", 1L))

    private fun offer(name: String) = AutoOffer("Коты", pick, name)

    @Test
    fun removedFileDoesNotMoveTheCursor() {
        val offers = AutoAttachOffers()
        offers.put("2ch/b/1", offer("a.png"))
        assertEquals("a.png", offers.attached("2ch/b/1", setOf("mine.png"))?.name)
        assertNull(offers.take("2ch/b/1"))
    }

    @Test
    fun keptFileIsSentOnce() {
        val offers = AutoAttachOffers()
        offers.put("2ch/b/1", offer("a.png"))
        assertNull(offers.attached("2ch/b/1", setOf("a.png", "mine.png")))
        assertEquals("a.png", offers.take("2ch/b/1")?.name)
        assertNull(offers.take("2ch/b/1"))
    }

    @Test
    fun aFileFromARestoredDraftStillMovesTheCursor() {
        // Форму закрыли и открыли снова: черновик вернул ту же картинку из своей копии, адрес другой, имя то же.
        val offers = AutoAttachOffers()
        offers.put("2ch/b/1", offer("02-cry.png"))
        assertNull(offers.attached("2ch/b/1", setOf("02-cry.png")))
        assertEquals("02-cry.png", offers.take("2ch/b/1")?.name)
    }

    @Test
    fun aFileWithoutExtensionMatchesTheNameTheFormGaveIt() {
        val offers = AutoAttachOffers()
        offers.put("2ch/b/1", offer("sticker"))
        assertNull(offers.attached("2ch/b/1", setOf("sticker.png")))
        assertEquals("sticker", offers.take("2ch/b/1")?.name)
    }

    @Test
    fun anotherThreadKeepsItsOwnOffer() {
        val offers = AutoAttachOffers()
        offers.put("2ch/b/1", offer("a.png"))
        offers.put("2ch/b/2", offer("b.png"))
        assertEquals("a.png", offers.take("2ch/b/1")?.name)
    }

    @Test
    fun aRemovedFileIsNotOfferedAgainUntilThePostIsSent() {
        // «Удалить все» или крестик на авто-картинке: форма пустая, но курсор не сдвинулся, файл был бы тот же.
        val offers = AutoAttachOffers()
        assertEquals("a.png", offers.offer("2ch/b/1", "Коты", pick)?.name)
        assertEquals("a.png", offers.attached("2ch/b/1", emptySet())?.name)
        assertNull(offers.offer("2ch/b/1", "Коты", pick))
        assertNull(offers.take("2ch/b/1"))
        assertEquals("a.png", offers.offer("2ch/b/1", "Коты", pick)?.name)
    }

    @Test
    fun theMarkSurvivesTheFormBeingClosedAndRestored() {
        // Форма закрылась и открылась, черновик восстановился без отметки «предлагали»: служба помнит сама.
        val offers = AutoAttachOffers()
        offers.offer("2ch/b/1", "Коты", pick)
        assertNull(offers.attached("2ch/b/1", setOf("a.png")))
        assertEquals("a.png", offers.attached("2ch/b/1", emptySet())?.name)
        assertNull(offers.offer("2ch/b/1", "Коты", pick))
    }

    @Test
    fun aKeptFileDoesNotMarkTheThreadAsSpent() {
        val offers = AutoAttachOffers()
        offers.offer("2ch/b/1", "Коты", pick)
        assertNull(offers.attached("2ch/b/1", setOf("a.png")))
        assertEquals("a.png", offers.take("2ch/b/1")?.name)
        assertEquals("a.png", offers.offer("2ch/b/1", "Коты", pick)?.name)
    }

    @Test
    fun aRemovedFileInOneThreadDoesNotBlockAnother() {
        val offers = AutoAttachOffers()
        offers.offer("2ch/b/1", "Коты", pick)
        offers.attached("2ch/b/1", emptySet())
        assertEquals("a.png", offers.offer("2ch/b/2", "Коты", pick)?.name)
    }
}
