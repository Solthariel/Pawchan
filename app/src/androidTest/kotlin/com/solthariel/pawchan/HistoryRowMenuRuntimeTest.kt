package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.solthariel.pawchan.core.ui.APP_MENU_TITLE_TAG
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.library.HistoryContent
import com.solthariel.pawchan.library.HistoryRowActions
import com.solthariel.pawchan.library.LibraryEntryUi
import com.solthariel.pawchan.library.LibraryUiState
import com.solthariel.pawchan.library.RowPicker
import com.solthariel.pawchan.navigation.threadAddress
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Долгое нажатие на строку истории открывает меню; в режиме выделения оно выбирает строку, как на других вкладках. */
class HistoryRowMenuRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val first = entry(1L, "Первый тред", favorite = false)
    private val second = entry(2L, "Второй тред", favorite = true)
    private val opened = mutableListOf<ThreadAddress>()
    private val removed = mutableListOf<ThreadAddress>()
    private val favorites = mutableListOf<Pair<LibraryEntryUi, Boolean>>()
    private val copied = mutableListOf<ThreadAddress>()
    private val toggled = mutableListOf<ThreadAddress>()

    private fun entry(
        id: Long,
        subject: String,
        favorite: Boolean,
    ) = LibraryEntryUi(requireNotNull(threadAddress("dvach", "b", id)), subject, id, favorite)

    private fun show(
        withMenu: Boolean = true,
        selecting: Boolean = false,
    ) {
        val entries = listOf(first, second)
        val actions =
            HistoryRowActions(
                remove = { removed += it },
                setFavorite = { entry, favorite -> favorites += entry to favorite },
                copyLink = { copied += it },
            )
        val picker = if (selecting) RowPicker(emptySet<ThreadAddress>()) { toggled += it } else null
        compose.setContent {
            MaterialTheme {
                HistoryContent(
                    LibraryUiState.Content(entries),
                    entries,
                    { opened += it },
                    emptyMap(),
                    picker,
                    if (withMenu) actions else null,
                )
            }
        }
    }

    private fun longPress(title: String) {
        compose.onNodeWithText(title).performTouchInput { longClick() }
    }

    @Test fun longPressOpensTheMenuWithTheThreeActionsAndTheThreadTitle() {
        show()
        longPress("Первый тред")
        compose.onNodeWithTag(APP_MENU_TITLE_TAG).assertTextEquals("Первый тред")
        compose.onNodeWithText("Убрать из истории").assertIsDisplayed()
        compose.onNodeWithText("В избранное").assertIsDisplayed()
        compose.onNodeWithText("Копировать ссылку").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<ThreadAddress>(), opened) }
    }

    @Test fun removeClosesTheMenuAndRemovesThatThreadFromTheHistory() {
        show()
        longPress("Второй тред")
        compose.onNodeWithText("Убрать из истории").performClick()
        compose.runOnIdle { assertEquals(listOf(second.address), removed) }
        compose.onNodeWithText("Копировать ссылку").assertDoesNotExist()
    }

    @Test fun theFavoriteItemOffersTheOppositeOfTheCurrentState() {
        show()
        longPress("Первый тред")
        compose.onNodeWithText("В избранное").performClick()
        longPress("Второй тред")
        compose.onNodeWithText("Убрать из избранного").performClick()
        compose.runOnIdle { assertEquals(listOf(first to true, second to false), favorites) }
    }

    @Test fun copyLinkCopiesTheLinkOfThatThread() {
        show()
        longPress("Первый тред")
        compose.onNodeWithText("Копировать ссылку").performClick()
        compose.runOnIdle { assertEquals(listOf(first.address), copied) }
    }

    @Test fun aTapStillOpensTheThread() {
        show()
        compose.onNodeWithText("Второй тред").performClick()
        compose.runOnIdle { assertEquals(listOf(second.address), opened) }
        compose.onNodeWithText("Копировать ссылку").assertDoesNotExist()
    }

    @Test fun inSelectionModeLongPressSelectsTheRowInsteadOfOpeningTheMenu() {
        show(selecting = true)
        longPress("Первый тред")
        compose.runOnIdle { assertEquals(listOf(first.address), toggled) }
        compose.onNodeWithText("Копировать ссылку").assertDoesNotExist()
    }

    // Долгое нажатие без обработчика, как у любой кликабельной строки Compose, отпускается обычным нажатием:
    // тред открывается. Проверяется только то, что меню не появилось.
    @Test fun withoutRowActionsLongPressShowsNoMenu() {
        show(withMenu = false)
        longPress("Первый тред")
        compose.onNodeWithText("Копировать ссылку").assertDoesNotExist()
        compose.onNodeWithText("Убрать из истории").assertDoesNotExist()
        compose.onNodeWithTag(APP_MENU_TITLE_TAG).assertDoesNotExist()
    }
}
