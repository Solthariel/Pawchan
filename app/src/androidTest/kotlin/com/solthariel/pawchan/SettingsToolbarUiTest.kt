package com.solthariel.pawchan

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.settings.SettingsActions
import com.solthariel.pawchan.settings.SettingsScreen
import com.solthariel.pawchan.settings.SettingsSection
import com.solthariel.pawchan.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsToolbarUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun searchOpensInlineFindsSettingsAndBackClosesIt() {
        showSettings()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNodeWithContentDescription("Поиск настроек").performClick()
        compose.onNodeWithContentDescription("Поиск настроек").performTextInput("зеркало")
        compose.onNodeWithContentDescription("Поиск настроек").assertTextEquals("зеркало")
        compose.onNodeWithText("Зеркало сайта").assertIsDisplayed()
        compose.onNodeWithText("Медиа").assertDoesNotExist()
        compose.onNodeWithContentDescription("Закрыть поиск").performClick()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onNodeWithText("Медиа").assertIsDisplayed()
    }

    @Test
    fun overflowNavigatesToSectionsAndBackReturnsToTheList() {
        showSettings()
        compose.onNodeWithText("Интерфейс").performClick()
        compose.onNodeWithText("Режим темы").assertIsDisplayed()
        compose.onNodeWithContentDescription("Меню настроек").performClick()
        compose.onNodeWithText("Сеть").performClick()
        compose.onNodeWithText("Зеркало сайта").assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Медиа").assertIsDisplayed()
    }

    @Test
    fun everySectionSummaryTakesOneLine() {
        showSettings()
        SettingsSection.entries.forEach { section ->
            val layouts = mutableListOf<TextLayoutResult>()
            val summary = compose.onNodeWithText(section.summary, useUnmergedTree = true)
            summary.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(1, layouts.single().lineCount)
        }
    }

    @Test
    fun headerRemainsFixedWhenSettingsContentScrolls() {
        showSettings(compact = true)
        val before = compose.onNodeWithContentDescription("Меню настроек").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("О программе").performScrollTo().assertIsDisplayed()
        val after = compose.onNodeWithContentDescription("Меню настроек").fetchSemanticsNode().boundsInRoot
        assertEquals(before, after)
    }

    @Test
    fun lastSettingsRowCanScrollAboveTheFloatingNavigation() {
        showSettings(compact = true)
        compose.onNodeWithTag("settings-body-scroll").performSemanticsAction(SemanticsActions.ScrollBy) { action ->
            action(0f, 10000f)
        }
        compose.waitForIdle()
        val last = compose.onNodeWithText("О программе").fetchSemanticsNode().boundsInRoot
        val nav = compose.onNodeWithContentDescription("Настройки").fetchSemanticsNode().boundsInRoot
        assertTrue("Last settings item must not be covered by navigation", last.bottom <= nav.top)
    }

    @Test
    fun tappingSelectedSettingsTabReturnsFromAutohideToTheRoot() {
        showSettings()
        compose.onNodeWithText("Автоскрытие").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Добавить правило").assertIsDisplayed()
        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.onNodeWithText("Медиа").assertIsDisplayed()
        compose.onNodeWithContentDescription("Добавить правило").assertDoesNotExist()
        compose.onNodeWithContentDescription("Поиск настроек").assertIsDisplayed()
    }

    @Test
    fun tappingSelectedSettingsTabClosesSearchAndClearsItsQuery() {
        searchStep("set-content") { showSettings() }
        searchStep("open-appearance") { compose.onNodeWithText("Интерфейс").performClick() }
        searchStep("open-search") { compose.onNodeWithContentDescription("Поиск настроек").performClick() }
        searchStep("type-query") { compose.onNodeWithContentDescription("Поиск настроек").performTextInput("зеркало") }
        searchStep("check-results") {
            compose.onNodeWithContentDescription("Поиск настроек").assertTextEquals("зеркало")
            compose.onNodeWithText("Зеркало сайта").assertIsDisplayed()
        }
        // While the keyboard is open the bar is gone and cannot be tapped; it fades back once the keyboard closes.
        searchStep("close-keyboard") {
            Espresso.closeSoftKeyboard()
            compose.waitUntil(BAR_RETURN_TIMEOUT_MS) {
                compose.onAllNodesWithContentDescription("Настройки").fetchSemanticsNodes().isNotEmpty()
            }
        }
        searchStep("return-to-settings") { compose.onNodeWithContentDescription("Настройки").performClick() }
        searchStep("check-search-closed") {
            compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            compose.onNodeWithText("Медиа").assertIsDisplayed()
        }
        searchStep("reopen-appearance") {
            compose.onNodeWithText("Интерфейс").performClick()
            compose.onNodeWithText("Режим темы").assertIsDisplayed()
        }
    }

    @Test
    fun sectionOpensAtOnceWithoutATransition() {
        showSettings()
        compose.waitForIdle()
        compose.onNodeWithText("Сеть").assertExists()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Интерфейс").performClick()
            repeat(2) { compose.mainClock.advanceTimeByFrame() }
            compose.waitForIdle()
            // С анимацией перехода список разделов оставался бы на экране ещё 200 мс.
            compose.onNodeWithText("Сеть").assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test
    fun settingsRowsCarryNoForwardIndicator() {
        showSettings()
        compose.onAllNodesWithTag("forward-indicator", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Интерфейс").performClick()
        compose.onNodeWithText("Режим темы").assertIsDisplayed()
        compose.onAllNodesWithTag("forward-indicator", useUnmergedTree = true).assertCountEquals(0)
    }

    private fun searchStep(
        name: String,
        action: () -> Unit,
    ) {
        Log.i("PawchanUiTest", "START $name")
        action()
        Log.i("PawchanUiTest", "DONE $name")
    }

    private fun showSettings(compact: Boolean = false) {
        compose.setContent {
            MaterialTheme {
                PreviewTestWorkspace {
                    Box(if (compact) Modifier.height(280.dp) else Modifier.fillMaxSize()) {
                        SettingsScreen(
                            SettingsUiState(),
                            SettingsActions({}, {}, {}),
                            AppBottomActions({}, {}, {}, {}),
                        )
                    }
                }
            }
        }
    }
}

private const val BAR_RETURN_TIMEOUT_MS = 5_000L
