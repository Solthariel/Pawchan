package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.library.ArchiveActions
import com.solthariel.pawchan.library.ArchiveScreen
import com.solthariel.pawchan.library.ArchiveThreadPresentation
import com.solthariel.pawchan.library.ArchiveUiState
import com.solthariel.pawchan.navigation.defaultBoardAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ArchivePresentationRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun archiveShowsRealSubjectNumberAndDateWithoutFakeCounters() {
        val board = defaultBoardAddress()
        val row = ArchiveThreadPresentation(ThreadAddress(board, ThreadId.parse(42)!!), "Архивная тема", "№42", "01.01.26 10:30")
        compose.setContent {
            MaterialTheme {
                ArchiveScreen(
                    board,
                    ArchiveUiState(loading = false, rows = listOf(row)),
                    ArchiveActions({}, {}, {}, {}, {}),
                )
            }
        }
        compose.onNodeWithText("Архивная тема").assertExists()
        compose.onNodeWithText("№42", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("01.01.26 10:30", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("0 ответов").assertDoesNotExist()
    }

    @Test fun numberStaysOnTheLeftAndDatesSitAtTheRightEdgeLikeInAPostHeader() {
        val board = defaultBoardAddress()
        val thread = ThreadAddress(board, ThreadId.parse(42)!!)
        val row = ArchiveThreadPresentation(thread, "Тема", "№42", "01.01.70 00:00", "Дата в архиве: 2020-05-09")
        compose.setContent {
            MaterialTheme {
                ArchiveScreen(board, ArchiveUiState(loading = false, rows = listOf(row)), ArchiveActions({}, {}, {}, {}, {}))
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        val dates = compose.onNodeWithTag("archive-thread-dates", useUnmergedTree = true)
        dates.assertTextEquals("01.01.70 00:00   Дата в архиве: 2020-05-09")
        dates.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val number = compose.onNodeWithText("№42", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(1, layout.lineCount)
        assertEquals(layout.size.width.toFloat(), layout.getLineRight(0), 1f)
        assertTrue(layout.getLineLeft(0) > 0f)
        assertTrue(number.right <= dates.fetchSemanticsNode().boundsInRoot.left)
    }
}
