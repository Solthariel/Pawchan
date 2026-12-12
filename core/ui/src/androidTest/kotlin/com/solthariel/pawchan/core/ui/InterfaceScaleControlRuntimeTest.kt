package com.solthariel.pawchan.core.ui

import android.content.res.Resources
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InterfaceScaleControlRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    private val changes = mutableListOf<Int>()

    @Test
    fun theControlShowsTheCurrentPercent() {
        compose.setContent { Host(100) }
        compose.onNodeWithText("Масштаб интерфейса: 100%").assertIsDisplayed()
    }

    @Test
    fun theControlHasNoPlusAndMinusButtons() {
        compose.setContent { Host(100) }
        compose.onNodeWithContentDescription("Увеличить масштаб").assertDoesNotExist()
        compose.onNodeWithContentDescription("Уменьшить масштаб").assertDoesNotExist()
    }

    @Test
    fun theSliderStopsOnSteps() {
        compose.setContent { Host(100) }
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
        compose.runOnIdle { assertEquals(listOf(90), changes) }
    }

    @Test
    fun thePreviewIsOnlyThereOnRequest() {
        compose.setContent { Host(100) }
        compose.onNodeWithTag(INTERFACE_SCALE_PREVIEW_TAG).assertDoesNotExist()
    }

    @Test
    fun thePreviewKeepsItsHeightWhateverStepTheSliderStopsOn() {
        compose.setContent { Host(100, preview = true) }
        val slider = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        val frame = compose.onNodeWithTag(INTERFACE_SCALE_PREVIEW_TAG)
        frame.assertHeightIsEqualTo(interfaceScalePreviewHeight(100))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        frame.assertHeightIsEqualTo(interfaceScalePreviewHeight(100))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(INTERFACE_SCALE_STEPS.lastIndex.toFloat()) }
        frame.assertHeightIsEqualTo(interfaceScalePreviewHeight(100))
        frame.assertIsDisplayed()
    }

    @Test
    fun withoutAnOwnerTheControlShowsNothing() {
        compose.setContent { MaterialTheme { InterfaceScaleControl() } }
        compose.onNodeWithText("Масштаб интерфейса", substring = true).assertDoesNotExist()
    }

    @Test
    fun unscaledContentUsesTheSystemDensityEvenInsideAScaledOne() {
        var seen = 0f
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(5f)) {
                UnscaledInterface { seen = LocalDensity.current.density }
            }
        }
        compose.runOnIdle { assertEquals(Resources.getSystem().displayMetrics.density, seen, 0.001f) }
    }

    @Composable
    private fun Host(
        percent: Int,
        preview: Boolean = false,
    ) {
        MaterialTheme {
            CompositionLocalProvider(LocalInterfaceScale provides InterfaceScaleChoice(percent) { changes += it }) {
                InterfaceScaleControl(preview = preview)
            }
        }
    }
}
