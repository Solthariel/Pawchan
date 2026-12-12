package com.solthariel.pawchan

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.library.LibraryEntryUi
import com.solthariel.pawchan.navigation.threadAddress
import com.solthariel.pawchan.threads.ThreadRowUi
import com.solthariel.pawchan.threads.ThreadsLinkActions
import com.solthariel.pawchan.threads.ThreadsPageActions
import com.solthariel.pawchan.threads.ThreadsScreenActions
import com.solthariel.pawchan.threads.historyRows
import org.junit.Assert.assertEquals
import org.junit.Test

/** Меню строки вкладки «История» берёт действия «Тредов»: убрать из истории, избранное, ссылка. */
class ThreadsHistoryRowsTest {
    private val address = requireNotNull(threadAddress("dvach", "b", 100L))
    private val removed = mutableListOf<Set<ThreadAddress>>()
    private val favorites = mutableListOf<Pair<ThreadRowUi, Boolean>>()
    private val copied = mutableListOf<ThreadAddress>()
    private val rows =
        ThreadsScreenActions(
            open = { _, _ -> },
            pages = ThreadsPageActions({}) {},
            setFavorite = { row, favorite -> favorites += row to favorite },
            dismissReplies = {},
            copyLink = { copied += it },
            refresh = {},
            links = ThreadsLinkActions({}, {}, removeHistory = { removed += it }),
        ).historyRows()

    private fun entry(subject: String?) = LibraryEntryUi(address, subject, 1L, favorite = false)

    @Test fun removeTakesOnlyThatThreadOutOfTheHistory() {
        rows.remove(address)
        assertEquals(listOf(setOf(address)), removed)
    }

    @Test fun theFavoriteIsChangedUnderTheSubjectOfTheEntry() {
        rows.setFavorite(entry("Тема треда"), true)
        assertEquals(listOf(ThreadRowUi(address, "Тема треда") to true), favorites)
    }

    @Test fun anEntryWithoutASubjectIsTitledByItsNumber() {
        rows.setFavorite(entry(null), false)
        assertEquals(listOf(ThreadRowUi(address, "Тред №100") to false), favorites)
        rows.setFavorite(entry("  "), true)
        assertEquals("Тред №100", favorites.last().first.title)
    }

    @Test fun theLinkIsCopiedForThatThread() {
        rows.copyLink(address)
        assertEquals(listOf(address), copied)
    }
}
