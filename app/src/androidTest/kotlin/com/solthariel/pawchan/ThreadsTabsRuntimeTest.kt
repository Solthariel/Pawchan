package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.library.LibraryUiState
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.settings.ThreadsTabsDialog
import com.solthariel.pawchan.threads.ThreadCounter
import com.solthariel.pawchan.threads.ThreadRowUi
import com.solthariel.pawchan.threads.ThreadsHistoryInput
import com.solthariel.pawchan.threads.ThreadsLinkActions
import com.solthariel.pawchan.threads.ThreadsPageActions
import com.solthariel.pawchan.threads.ThreadsScreen
import com.solthariel.pawchan.threads.ThreadsScreenActions
import com.solthariel.pawchan.threads.ThreadsScreenInput
import com.solthariel.pawchan.threads.threadsTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ThreadsTabsRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tabsSwitchByButtonsAndSwipeWhileCopiesAndDownloadsLiveInTheMenu() {
        val input = ThreadsScreenInput(emptyList(), listOf(row(2, "Любимый тред")), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        compose.onNodeWithText("Открытых тредов нет").assertIsDisplayed()
        compose.onNodeWithText("Избранное").performClick()
        compose.onNodeWithText("Любимый тред").assertIsDisplayed()
        compose.onNodeWithTag("threads-pager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Здесь появятся треды, где вы писали").assertIsDisplayed()
        compose.onNodeWithTag("threads-pager").performTouchInput { swipeRight() }
        compose.onNodeWithText("Любимый тред").assertIsDisplayed()
        compose.onNodeWithText("Развернуть", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("Сохранённые копии").assertIsDisplayed()
        compose.onNodeWithText("Загрузки").assertIsDisplayed()
        compose.onNodeWithText("Отображение списков").assertIsDisplayed()
    }

    @Test fun hiddenTabsLeaveTheSwitcherAndHiddenHistoryOpensFromTheMenu() {
        var history = 0
        val layout =
            NavigationLayout(
                threads = listOf(ThreadsHubItem.REPLIES),
                threadsInMenu = setOf(ThreadsHubItem.HISTORY, ThreadsHubItem.PAGES),
            )
        val input = ThreadsScreenInput(emptyList(), emptyList(), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions { history++ }, AppBottomActions({}, {}, {}, {}), {}, layout)
            }
        }
        compose.onNodeWithText("Здесь появятся треды, где вы писали").assertIsDisplayed()
        compose.onNodeWithText("Страницы").assertDoesNotExist()
        compose.onNodeWithText("История").assertDoesNotExist()
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("История").performClick()
        compose.runOnIdle { assertEquals(1, history) }
    }

    @Test fun hiddenListFromTheMenuOpensAsATemporaryTabUntilItIsLeft() {
        val layout = NavigationLayout(threadsInMenu = setOf(ThreadsHubItem.FAVORITES, ThreadsHubItem.REPLIES))
        val input = ThreadsScreenInput(emptyList(), listOf(row(2, "Любимый тред")), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), {}, layout)
            }
        }
        compose.onNodeWithText("Избранное").assertDoesNotExist()
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("Ответы").assertIsDisplayed()
        compose.onNodeWithText("Избранное").performClick()
        compose.onNodeWithText("Любимый тред").assertIsDisplayed()
        compose.onNodeWithText("Избранное").assertIsDisplayed()
        compose.onNodeWithText("Страницы").performClick()
        compose.onNodeWithText("Открытых тредов нет").assertIsDisplayed()
        compose.onNodeWithText("Избранное").assertDoesNotExist()
    }

    @Test fun emptyHistoryLineStartsUnderTheTabsLikeTheOtherEmptyLists() {
        val history = ThreadsHistoryInput(LibraryUiState.Content(emptyList()))
        val input = ThreadsScreenInput(emptyList(), emptyList(), emptyList(), null, emptySet(), history)
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        val pages = compose.onNodeWithText("Открытых тредов нет").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("История").performClick()
        val emptyLine = compose.onNodeWithText("История пуста").assertIsDisplayed()
        val empty = emptyLine.fetchSemanticsNode().boundsInRoot
        assertEquals(pages.top, empty.top, 1f)
        assertEquals(pages.left, empty.left, 1f)
    }

    @Test fun firstThreadStartsBelowTabs() {
        val pages = listOf(row(1, "Первый тред"), row(2, "Второй тред"))
        val input = ThreadsScreenInput(pages, emptyList(), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        val tabs = compose.onNodeWithTag("threads-tabs").fetchSemanticsNode().boundsInRoot
        val first =
            compose
                .onNodeWithText("Первый тред")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(first.top >= tabs.bottom)
    }

    @Test fun rowsAreSeparatedByLinesAndTheOpenPageHasNoFill() {
        val pages = listOf(row(1, "Открытый тред"), row(2, "Второй тред"), row(3, "Третий тред"))
        val input = ThreadsScreenInput(pages, emptyList(), emptyList(), pages.first().address, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        compose.onAllNodesWithTag("post-list-divider").assertCountEquals(2)
        val list = compose.onNodeWithTag("threads-tab-pages")
        val origin = list.fetchSemanticsNode().boundsInRoot
        val pixels = list.captureToImage().toPixelMap()

        fun edge(title: String): Color {
            val row = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
            return pixels[2, (row.center.y - origin.top).toInt()]
        }
        assertEquals(edge("Второй тред"), edge("Открытый тред"))
    }

    @Test fun settingsDialogMovesHidesAndResetsTabsButKeepsOneVisible() {
        val value = mutableStateOf(NavigationLayout())
        compose.setContent { MaterialTheme { ThreadsTabsDialog(value.value, { value.value = it }, {}) } }
        compose.onNodeWithContentDescription("Выше: История").performClick()
        compose.onNodeWithContentDescription("Показывать на экране: Страницы").performClick()
        compose.onNodeWithText("Готово").performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(ThreadsHubItem.FAVORITES, ThreadsHubItem.HISTORY, ThreadsHubItem.REPLIES),
                threadsTabs(value.value),
            )
        }
        compose.onNodeWithContentDescription("Показывать на экране: Избранное").performClick()
        compose.onNodeWithContentDescription("Показывать на экране: История").performClick()
        compose.onNodeWithContentDescription("Показывать на экране: Ответы").assertIsNotEnabled()
        compose.onNodeWithText("Сбросить").performClick()
        compose.onNodeWithText("Готово").performClick()
        compose.runOnIdle { assertEquals(NavigationLayout().normalized(), value.value) }
    }

    @Test fun tabLabelsAreTitlesWithoutNumbers() {
        val pages = listOf(row(1, "Открытый тред", 4))
        val input = ThreadsScreenInput(pages, listOf(row(2, "Любимый тред", 7)), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
        listOf("Страницы", "Избранное", "Ответы", "История").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Страницы (1)").assertDoesNotExist()
        compose.onNodeWithText("Избранное (7)").assertDoesNotExist()
    }

    @Test fun menuOpensListDisplayAndSavesTheChosenTabs() {
        var saved: NavigationLayout? = null
        val input = ThreadsScreenInput(emptyList(), emptyList(), emptyList(), null, emptySet())
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), {}, NavigationLayout()) { saved = it }
            }
        }
        compose.onNodeWithContentDescription("Меню").performClick()
        compose.onNodeWithText("Отображение списков").performClick()
        compose.onNodeWithContentDescription("Показывать на экране: История").performClick()
        compose.onNodeWithText("Готово").performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(ThreadsHubItem.PAGES, ThreadsHubItem.FAVORITES, ThreadsHubItem.REPLIES),
                threadsTabs(checkNotNull(saved)),
            )
        }
        compose.onNodeWithText("Готово").assertDoesNotExist()
    }

    private fun actions(onHistory: () -> Unit = {}): ThreadsScreenActions =
        ThreadsScreenActions(
            open = { _, _ -> },
            pages = ThreadsPageActions({}, {}),
            setFavorite = { _, _ -> },
            dismissReplies = {},
            copyLink = {},
            refresh = {},
            links = ThreadsLinkActions(onHistory, {}),
        )

    private fun row(
        id: Long,
        title: String,
        count: Int = 0,
    ): ThreadRowUi {
        val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
        return ThreadRowUi(ThreadAddress(board, requireNotNull(ThreadId.parse(id))), title, ThreadCounter(count))
    }
}
