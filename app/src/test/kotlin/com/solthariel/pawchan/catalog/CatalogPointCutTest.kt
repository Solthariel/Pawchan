package com.solthariel.pawchan.catalog

import com.solthariel.pawchan.domain.filter.ContentFilterEngine
import com.solthariel.pawchan.domain.filter.ContentFilterPlace
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.navigation.boardAddress
import com.solthariel.pawchan.settings.newContentFilterRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CatalogPointCutTest {
    private val board = requireNotNull(boardAddress("dvach", "b"))
    private val address = ThreadAddress(board, requireNotNull(ThreadId.parse(42L)))

    private fun engine(word: String): ContentFilterEngine {
        val base = newContentFilterRule(board, word)
        return ContentFilterEngine(
            listOf(base.copy(options = base.options.copy(pointHiding = true))),
            ContentFilterPlace.CATALOG,
        )
    }

    private fun card(
        subject: String?,
        text: String,
    ): CatalogThreadUi =
        CatalogThreadUi(
            address = address,
            content = CatalogThreadContentUi(subject, CatalogThreadTextUi(text), null, null, false),
            attachments = emptyList(),
            flags = CatalogThreadFlagsUi(pinned = false, closed = false, endless = false),
            statistics = CatalogThreadStatisticsUi(0, 0, 0L, mediaBytesComplete = true),
        )

    @Test fun thePointRuleCutsTheSubjectAndTheTextOfTheCardButKeepsTheSource() {
        val shown = card("саша тред", "шла саша по шоссе").withPointCut(engine("саша"))
        assertEquals("шла по шоссе", shown.content.commentPreview)
        assertEquals("тред", shown.displaySubject)
        assertEquals("шла саша по шоссе", shown.content.filterText)
    }

    @Test fun aCardWithNothingLeftStaysWithoutTextInsteadOfBeingHidden() {
        val shown = card(null, "саша").withPointCut(engine("саша"))
        assertEquals("", shown.content.commentPreview)
        assertNull(shown.displaySubject)
        assertEquals(false, shown.hidden)
    }

    @Test fun aCardWithoutMatchesIsLeftAsItIs() {
        val original = card("тема", "привет")
        assertSame(original, original.withPointCut(engine("саша")))
    }
}
