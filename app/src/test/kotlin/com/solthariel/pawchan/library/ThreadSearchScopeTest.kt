package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.navigation.threadAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadSearchScopeTest {
    private val dumplings = entry(1L, "Пельмени")
    private val other = entry(2L, "Другое")

    private fun address(id: Long): ThreadAddress = requireNotNull(threadAddress("dvach", "b", id))

    private fun entry(
        id: Long,
        subject: String,
    ) = LibraryEntryUi(address(id), subject, id, false)

    private fun found(
        query: String,
        text: TextSearch,
    ) = historyEntries(LibraryUiState.Content(listOf(dumplings, other)), query, text).orEmpty().map { it.address }

    @Test fun eachScopeReadsExactlyWhatItsNameSays() {
        assertTrue(ThreadSearchScope.ALL.usesTitles && ThreadSearchScope.ALL.usesText)
        assertTrue(ThreadSearchScope.TITLES.usesTitles)
        assertFalse(ThreadSearchScope.TITLES.usesText)
        assertFalse(ThreadSearchScope.TEXT.usesTitles)
        assertTrue(ThreadSearchScope.TEXT.usesText)
    }

    @Test fun everywhereKeepsTheTitleMatchesAndTheTextHits() {
        val text = TextSearch(setOf(address(2)), titles = true)
        assertEquals(listOf(address(2), address(1)), found("пельм", text))
    }

    @Test fun titlesOnlyIgnoresWhatTheTextIndexFound() {
        assertEquals(listOf(address(1)), found("пельм", TextSearch(emptySet(), titles = true)))
    }

    @Test fun textOnlyKeepsTheHitsAndDropsTheTitleMatches() {
        assertEquals(listOf(address(2)), found("пельм", TextSearch(setOf(address(2)), titles = false)))
    }

    @Test fun anEmptyTermShowsEverythingInEveryScope() {
        for (text in listOf(TextSearch(), TextSearch(titles = false), TextSearch(setOf(address(2)), titles = false))) {
            assertEquals(listOf(address(2), address(1)), found("", text))
        }
    }
}
