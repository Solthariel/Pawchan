package com.solthariel.pawchan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.solthariel.pawchan.core.ui.INTERFACE_SCALE_STEPS
import com.solthariel.pawchan.core.ui.InterfaceScaleChoice
import com.solthariel.pawchan.core.ui.LocalInterfaceScale
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.PostMenuDialog
import com.solthariel.pawchan.thread.PostMenuOptions
import com.solthariel.pawchan.thread.ThreadAppearance
import com.solthariel.pawchan.thread.ThreadAppearanceDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class Fix12VisualUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun appearanceDefaultsCanBeChangedAndRestored() {
        val appearance = mutableStateOf(ThreadAppearance())
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                ThreadAppearanceDialog(appearance.value, { appearance.value = it }, {})
            }
        }
        compose.onNodeWithText("Текст поста: 12 sp").assertIsDisplayed()
        // Порог сворачивания не настраивается: в окне один ползунок, размер текста.
        val sliders = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        sliders.assertCountEquals(1)
        compose.onNodeWithText("Сворачивать", substring = true).assertDoesNotExist()
        sliders[0].performSemanticsAction(SemanticsActions.SetProgress) { it(14f) }
        compose.onNodeWithText("Текст поста: 14 sp").assertIsDisplayed()
        compose.onNodeWithText("По умолчанию").performClick()
        compose.onNodeWithText("Текст поста: 12 sp").assertIsDisplayed()
        saveThreadChromeScreenshot("fix12-appearance")
    }

    @Test
    fun appearanceDialogOffersTheInterfaceScaleBesideTheTextSize() {
        val changes = mutableListOf<Int>()
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                CompositionLocalProvider(LocalInterfaceScale provides InterfaceScaleChoice(100) { changes += it }) {
                    ThreadAppearanceDialog(ThreadAppearance(), {}, {})
                }
            }
        }
        compose.onNodeWithText("Масштаб интерфейса: 100%").assertIsDisplayed()
        val sliders = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        sliders.assertCountEquals(2)
        // Ползунок масштаба движется по номерам шагов, а не по процентам: номер берём из списка шагов.
        val step = INTERFACE_SCALE_STEPS.indexOf(120).toFloat()
        sliders[1].performSemanticsAction(SemanticsActions.SetProgress) { it(step) }
        compose.runOnIdle { assertEquals(listOf(120), changes) }
    }

    @Test
    fun fullPostMenuScreenshot() {
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                PostMenuDialog(PostMenuOptions(true, false, true, true, false, hasLink = true), {}, {})
            }
        }
        compose.onNodeWithText("Скрыть").assertIsDisplayed()
        saveThreadChromeScreenshot("fix12-post-menu")
    }
}
