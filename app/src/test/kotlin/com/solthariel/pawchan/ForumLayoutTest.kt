package com.solthariel.pawchan

import com.solthariel.pawchan.boards.BoardSwipeDirection
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.boards.adjacentBoardSourceTab
import com.solthariel.pawchan.boards.completeFor
import com.solthariel.pawchan.boards.inForumOrder
import com.solthariel.pawchan.boards.visibleCount
import com.solthariel.pawchan.boards.visibleForums
import com.solthariel.pawchan.boards.withForumShown
import com.solthariel.pawchan.boards.withMovedForum
import com.solthariel.pawchan.domain.boards.BoardDirectoryEntry
import com.solthariel.pawchan.domain.boards.BoardDirectoryRepository
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ForumLayoutTest {
    private val directory =
        object : BoardDirectoryRepository {
            override suspend fun loadBoards(forceRefresh: Boolean): DomainOutcome<List<BoardDirectoryEntry>> =
                DomainOutcome.Success(emptyList())
        }
    private val sources =
        listOf("dvach" to "2ch", "4chan" to "4chan", "2ch" to "Other").map { (id, title) ->
            ForumBoardSource(requireNotNull(SiteId.parse(id)), title, directory)
        }

    private fun ids(list: List<ForumBoardSource>) = list.map { it.site.value }

    @Test fun emptyLayoutKeepsTheRegisteredOrderAndShowsEverything() {
        assertEquals(listOf("dvach", "4chan", "2ch"), ids(sources.visibleForums(ForumLayout())))
    }

    @Test fun savedOrderMovesForumsAndUnknownOnesStayLastInTheirOldOrder() {
        val layout = ForumLayout(order = listOf("2ch", "dvach"))
        assertEquals(listOf("2ch", "dvach", "4chan"), ids(sources.inForumOrder(layout)))
    }

    @Test fun hiddenForumsLeaveThePickerButNotTheRegistry() {
        val layout = ForumLayout(hidden = setOf("4chan"))
        assertEquals(listOf("dvach", "2ch"), ids(sources.visibleForums(layout)))
        assertEquals(3, sources.size)
    }

    @Test fun ifEveryForumIsHiddenTheyAreAllShownAnyway() {
        val layout = ForumLayout(hidden = setOf("dvach", "4chan", "2ch"))
        assertEquals(listOf("dvach", "4chan", "2ch"), ids(sources.visibleForums(layout)))
    }

    @Test fun theSwipeFollowsTheSavedOrderAndSkipsHiddenForums() {
        val layout = ForumLayout(order = listOf("4chan", "dvach", "2ch"), hidden = setOf("dvach"))
        val visible = sources.visibleForums(layout)
        assertEquals("2ch", adjacentBoardSourceTab("4chan", visible, BoardSwipeDirection.NEXT))
        assertNull(adjacentBoardSourceTab("4chan", visible, BoardSwipeDirection.PREVIOUS))
        assertNull(adjacentBoardSourceTab("dvach", visible, BoardSwipeDirection.NEXT))
    }

    @Test fun completingAddsEveryForumAndDropsUnknownHiddenIds() {
        val layout = ForumLayout(order = listOf("2ch"), hidden = setOf("gone", "4chan")).completeFor(sources)
        assertEquals(listOf("2ch", "dvach", "4chan"), layout.order)
        assertEquals(setOf("4chan"), layout.hidden)
    }

    @Test fun movingStaysInsideTheList() {
        val layout = ForumLayout().completeFor(sources)
        assertEquals(listOf("4chan", "dvach", "2ch"), layout.withMovedForum(0, 1).order)
        assertSame(layout, layout.withMovedForum(0, -1))
        assertSame(layout, layout.withMovedForum(2, 1))
    }

    @Test fun theLastVisibleForumCannotBeHiddenButAnyHiddenOneCanBeShown() {
        var layout = ForumLayout().completeFor(sources)
        layout = layout.withForumShown("dvach", false).withForumShown("4chan", false)
        assertEquals(1, layout.visibleCount())
        assertSame(layout, layout.withForumShown("2ch", false))
        assertEquals(2, layout.withForumShown("dvach", true).visibleCount())
    }
}
