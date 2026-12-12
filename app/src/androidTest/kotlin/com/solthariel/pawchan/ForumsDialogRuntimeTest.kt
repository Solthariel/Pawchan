package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.domain.boards.BoardDirectoryEntry
import com.solthariel.pawchan.domain.boards.BoardDirectoryRepository
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource
import com.solthariel.pawchan.settings.ForumsDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ForumsDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()

    private val directory =
        object : BoardDirectoryRepository {
            override suspend fun loadBoards(forceRefresh: Boolean): DomainOutcome<List<BoardDirectoryEntry>> =
                DomainOutcome.Success(emptyList())
        }
    private val forums =
        listOf("dvach" to "2ch", "4chan" to "4chan").map { (id, title) ->
            ForumBoardSource(checkNotNull(SiteId.parse(id)), title, directory)
        }
    private var confirmed: ForumLayout? = null

    private fun show(layout: ForumLayout = ForumLayout()) {
        compose.setContent { MaterialTheme { ForumsDialog(forums, layout, { confirmed = it }, {}) } }
    }

    private fun done() = compose.onNodeWithText("Готово").performClick()

    @Test fun forumsAreListedInTheSavedOrder() {
        show(ForumLayout(order = listOf("4chan", "dvach")))
        val first = compose.onNodeWithText("4chan").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithText("2ch").fetchSemanticsNode().boundsInRoot
        assertTrue(first.top < second.top)
    }

    @Test fun movingDownAndDoneSavesTheNewOrder() {
        show()
        compose.onNodeWithContentDescription("Ниже: 2ch").performClick()
        done()
        compose.runOnIdle { assertEquals(listOf("4chan", "dvach"), confirmed?.order) }
    }

    @Test fun hidingAForumIsSavedAndTheLastVisibleOneCannotBeHidden() {
        show()
        compose.onNodeWithContentDescription("Показывать на экране: 4chan").performClick()
        compose.onNodeWithContentDescription("Показывать на экране: 2ch").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Показывать на экране: 4chan").assertIsEnabled()
        done()
        compose.runOnIdle { assertEquals(setOf("4chan"), confirmed?.hidden) }
    }

    @Test fun resetBringsBackTheDefaultOrderAndShowsEveryForum() {
        show(ForumLayout(order = listOf("4chan", "dvach"), hidden = setOf("4chan")))
        compose.onNodeWithText("Сбросить").performClick()
        done()
        compose.runOnIdle {
            assertEquals(listOf("dvach", "4chan"), confirmed?.order)
            assertEquals(emptySet<String>(), confirmed?.hidden)
        }
    }

    @Test fun rowsStartOnTheContentEdgeAndTheTitleIsCentered() {
        show()
        val title = compose.onNodeWithText("Настроить форумы").fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithText("2ch").fetchSemanticsNode().boundsInRoot
        val actions = compose.onNodeWithTag("dialog-actions").fetchSemanticsNode().boundsInRoot
        assertEquals(actions.left, row.left, 1f)
        assertEquals(actions.center.x, title.center.x, 1.5f)
    }
}
