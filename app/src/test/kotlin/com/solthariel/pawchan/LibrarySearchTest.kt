package com.solthariel.pawchan

import com.solthariel.pawchan.catalog.CatalogThreadContentUi
import com.solthariel.pawchan.catalog.CatalogThreadFlagsUi
import com.solthariel.pawchan.catalog.CatalogThreadStatisticsUi
import com.solthariel.pawchan.catalog.CatalogThreadTextUi
import com.solthariel.pawchan.catalog.CatalogThreadUi
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.library.LibraryEntryUi
import com.solthariel.pawchan.library.matches
import com.solthariel.pawchan.navigation.boardAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    private val address =
        ThreadAddress(requireNotNull(boardAddress("dvach", "vg")), requireNotNull(ThreadId.parse(12345L)))

    @Test fun emptyQueryMatchesEveryCopyAndEveryHistoryEntry() {
        assertTrue(savedCopy(subject = null, text = "").matches(""))
        assertTrue(historyEntry(subject = null).matches(""))
    }

    @Test fun copyIsFoundBySubjectTextBoardAndNumberWithoutRegardToCase() {
        val thread = savedCopy(subject = "Видеоигры", text = "Обсуждаем Skyrim")
        for (query in listOf("видеоигры", "SKYRIM", "/vg/", "vg", "12345", "234")) {
            assertTrue(query, thread.matches(query))
        }
    }

    @Test fun copyWithoutSubjectIsStillFoundByItsTextAndNumber() {
        val thread = savedCopy(subject = null, text = "Обсуждаем Skyrim")
        assertTrue(thread.matches("skyrim"))
        assertTrue(thread.matches("12345"))
    }

    @Test fun copyIsNotFoundByUnrelatedTextOrAnotherBoard() {
        val thread = savedCopy(subject = "Видеоигры", text = "Обсуждаем Skyrim")
        assertFalse(thread.matches("Fallout"))
        assertFalse(thread.matches("/b/"))
        assertFalse(thread.matches("99999"))
    }

    @Test fun historyEntryIsFoundBySubjectBoardAndNumber() {
        val entry = historyEntry(subject = "Видеоигры")
        for (query in listOf("ВИДЕОИГРЫ", "/vg/", "vg", "12345")) {
            assertTrue(query, entry.matches(query))
        }
    }

    @Test fun historyEntryWithoutSubjectIsFoundOnlyByBoardAndNumber() {
        val entry = historyEntry(subject = null)
        assertTrue(entry.matches("/vg/"))
        assertTrue(entry.matches("12345"))
        assertFalse(entry.matches("Видеоигры"))
    }

    private fun savedCopy(
        subject: String?,
        text: String,
    ): CatalogThreadUi =
        CatalogThreadUi(
            address = address,
            content =
                CatalogThreadContentUi(
                    subject = subject,
                    text = CatalogThreadTextUi(text),
                    author = null,
                    date = null,
                    sage = false,
                ),
            attachments = emptyList(),
            flags = CatalogThreadFlagsUi(pinned = false, closed = false, endless = false),
            statistics = CatalogThreadStatisticsUi(0, 0, 0L, mediaBytesComplete = true),
        )

    private fun historyEntry(subject: String?): LibraryEntryUi =
        LibraryEntryUi(address, subject, lastVisitedAtEpochMillis = 1L, favorite = false)
}
