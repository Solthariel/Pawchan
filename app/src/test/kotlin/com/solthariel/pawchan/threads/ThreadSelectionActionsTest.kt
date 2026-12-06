package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadSelectionActionsTest {
    @Test fun selectedItemsInvokeOnlyTheActionOfTheirOwnTab() {
        val address =
            ThreadAddress(
                BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
                requireNotNull(ThreadId.parse(42L)),
            )
        val row = ThreadRowUi(address, "Thread")
        val input = ThreadsScreenInput(listOf(row), listOf(row), listOf(row), null, setOf(address))
        val calls = mutableListOf<String>()
        val actions =
            ThreadsScreenActions(
                { _, _ -> calls.add("open") },
                ThreadsPageActions({ calls.add("close") }, { calls.add("closeAll") }),
                { _, favorite -> calls.add(if (favorite) "favorite" else "unfavorite") },
                { calls.add("dismiss") },
                { calls.add("copy") },
                {},
                ThreadsLinkActions({}, {}, removeHistory = { calls.add("history") }),
            )
        val expected =
            mapOf(
                ThreadsHubItem.PAGES to "close",
                ThreadsHubItem.FAVORITES to "unfavorite",
                ThreadsHubItem.REPLIES to "dismiss",
                ThreadsHubItem.HISTORY to "history",
            )
        expected.forEach { (tab, action) ->
            calls.clear()
            deleteSelected(tab, setOf(address), input, actions)
            assertEquals(listOf(action), calls)
        }
    }
}
