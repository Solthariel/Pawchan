package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.library.LibraryEntryUi
import com.solthariel.pawchan.library.LibraryUiState
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.threads.LocalThreadsPanel
import com.solthariel.pawchan.threads.ThreadRowUi
import com.solthariel.pawchan.threads.ThreadsHistoryInput
import com.solthariel.pawchan.threads.ThreadsLinkActions
import com.solthariel.pawchan.threads.ThreadsPageActions
import com.solthariel.pawchan.threads.ThreadsPanel
import com.solthariel.pawchan.threads.ThreadsScreen
import com.solthariel.pawchan.threads.ThreadsScreenActions
import com.solthariel.pawchan.threads.ThreadsScreenInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ThreadsSelectionRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectedPagesAreClosedTogetherAfterConfirmation() {
        val closed = mutableListOf<ThreadAddress>()
        val pages = listOf(row(1, "Первый тред"), row(2, "Второй тред"), row(3, "Третий тред"))
        val input = ThreadsScreenInput(pages, emptyList(), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(onClose = { closed += it }), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        compose.onNodeWithContentDescription("Закрыть страницу").assertDoesNotExist()
        startSelection()
        compose.onNodeWithText("Выбрано: 0").assertIsDisplayed()
        compose.onNodeWithContentDescription("Отменить выделение").performClick()
        compose.onNodeWithTag("selection-toolbar").assertDoesNotExist()
        startSelection()
        compose.onNodeWithText("Первый тред").performClick()
        compose.onNodeWithText("Третий тред").performClick()
        compose.onNodeWithText("Выбрано: 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Удалить").performClick()
        compose.onNodeWithText("Удалить выбранное?").assertIsDisplayed()
        compose.onNodeWithText("Удалить").performClick()
        compose.runOnIdle { assertEquals(listOf(pages[0].address, pages[2].address), closed.sortedBy { it.thread.value }) }
        compose.onNodeWithTag("selection-toolbar").assertDoesNotExist()
    }

    @Test fun selectedHistoryRowsAreRemovedFromHistory() {
        var removed = emptySet<ThreadAddress>()
        val entries = listOf(entry(1, "Старый тред", 100L), entry(2, "Новый тред", 200L))
        val history = ThreadsHistoryInput(LibraryUiState.Content(entries))
        val input = ThreadsScreenInput(emptyList(), emptyList(), emptyList(), null, emptySet(), history)
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(onHistory = { removed = it }), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        compose.onNodeWithText("История").performClick()
        startSelection()
        compose.onNodeWithContentDescription("Выделить все").performClick()
        compose.onNodeWithText("Выбрано: 2").assertIsDisplayed()
        compose.onNodeWithText("Старый тред").performClick()
        compose.onNodeWithText("Выбрано: 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Удалить").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.runOnIdle { assertEquals(setOf(entries[1].address), removed) }
    }

    @Test fun favoriteAndReplySelectionUseTheirOwnActions() {
        val removedFavorites = mutableListOf<ThreadAddress>()
        val dismissedReplies = mutableListOf<ThreadAddress>()
        val favorite = row(4, "Любимый тред")
        val reply = row(5, "Тред с ответом")
        val input = ThreadsScreenInput(emptyList(), listOf(favorite), listOf(reply), null, setOf(favorite.address))
        val handlers =
            actions().copy(
                setFavorite = { item, enabled -> if (!enabled) removedFavorites += item.address },
                dismissReplies = { dismissedReplies += it },
            )
        compose.setContent {
            MaterialTheme { ThreadsScreen(input, handlers, AppBottomActions({}, {}, {}, {}), onBack = {}) }
        }
        compose.onNodeWithText("Избранное").performClick()
        startSelection()
        compose.onNodeWithText("Любимый тред").performClick()
        compose.onNodeWithContentDescription("Удалить").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.runOnIdle { assertEquals(listOf(favorite.address), removedFavorites) }
        compose.onNodeWithText("Ответы").performClick()
        startSelection()
        compose.onNodeWithText("Тред с ответом").performClick()
        compose.onNodeWithContentDescription("Удалить").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.runOnIdle { assertEquals(listOf(reply.address), dismissedReplies) }
    }

    @Test fun panelUsesSameTabsAndCanOpenFullScreen() {
        var openedFullScreen = false
        val favorite = row(4, "Избранный в панели")
        val input =
            ThreadsScreenInput(
                emptyList(),
                listOf(favorite),
                emptyList(),
                null,
                setOf(favorite.address),
            )
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalThreadsPanel provides ThreadsPanel { openedFullScreen = true }) {
                    ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
                }
            }
        }
        compose.onNodeWithText("Избранное").performClick()
        compose.onNodeWithText("Избранный в панели").assertIsDisplayed()
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("Открыть полный экран тредов").performClick()
        compose.runOnIdle { assertEquals(true, openedFullScreen) }
    }

    private fun startSelection() {
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("Выделить").performClick()
    }

    private fun actions(
        onClose: (ThreadAddress) -> Unit = {},
        onHistory: (Set<ThreadAddress>) -> Unit = {},
    ): ThreadsScreenActions =
        ThreadsScreenActions(
            open = { _, _ -> },
            pages = ThreadsPageActions(onClose) {},
            setFavorite = { _, _ -> },
            dismissReplies = {},
            copyLink = {},
            refresh = {},
            links = ThreadsLinkActions({}, {}, removeHistory = onHistory),
        )

    private fun row(
        id: Long,
        title: String,
    ) = ThreadRowUi(address(id), title)

    private fun entry(
        id: Long,
        title: String,
        visited: Long,
    ) = LibraryEntryUi(address(id), title, visited, favorite = false)

    private fun address(id: Long): ThreadAddress {
        val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
        return ThreadAddress(board, requireNotNull(ThreadId.parse(id)))
    }
}
