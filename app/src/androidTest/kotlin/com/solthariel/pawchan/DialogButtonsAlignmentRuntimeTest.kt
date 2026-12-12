package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.domain.boards.BoardDirectoryEntry
import com.solthariel.pawchan.domain.boards.BoardDirectoryRepository
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.settings.BottomBarButton
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource
import com.solthariel.pawchan.settings.BottomBarOrderDialog
import com.solthariel.pawchan.settings.ForumsDialog
import com.solthariel.pawchan.settings.ThreadsTabsDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** «Сбросить» стоит на левом краю содержимого, заголовок по центру, «Готово» справа, обе кнопки в одной строке. */
class DialogButtonsAlignmentRuntimeTest {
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

    private fun assertResetOnTheContentEdgeAndDoneAtTheRight(title: String) {
        val heading = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        val reset = compose.onNodeWithText("Сбросить").fetchSemanticsNode().boundsInRoot
        val done = compose.onNodeWithText("Готово").fetchSemanticsNode().boundsInRoot
        val actions = compose.onNodeWithTag("dialog-actions").fetchSemanticsNode().boundsInRoot
        assertEquals(actions.left, reset.left, 1f)
        assertEquals(actions.center.x, heading.center.x, 1.5f)
        assertTrue(reset.right < done.left)
        assertEquals(reset.center.y, done.center.y, 0.5f)
    }

    @Test fun buttonOrderDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight() {
        compose.setContent { MaterialTheme { BottomBarOrderDialog(BottomBarButton.entries, {}, {}) } }
        assertResetOnTheContentEdgeAndDoneAtTheRight("Порядок кнопок")
    }

    @Test fun threadsTabsDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight() {
        compose.setContent { MaterialTheme { ThreadsTabsDialog(NavigationLayout(), {}, {}) } }
        assertResetOnTheContentEdgeAndDoneAtTheRight("Отображение списков")
    }

    @Test fun forumsDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight() {
        compose.setContent { MaterialTheme { ForumsDialog(forums, ForumLayout(), {}, {}) } }
        assertResetOnTheContentEdgeAndDoneAtTheRight("Настроить форумы")
    }
}
