package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Строки окна по общему стандарту: всё видимое стоит на краях содержимого окна (патч 60). */
class DialogRowsRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theChoiceRowStartsOnTheContentEdgeAndItsLabelFollowsTheVisibleRing() {
        val picked = mutableStateOf(false)
        compose.setContent {
            Window { DialogChoiceRow("Вариант", picked.value, { picked.value = true }) }
        }
        val window = compose.onNodeWithTag(WINDOW).fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithTag(DIALOG_CHOICE_ROW_TAG).fetchSemanticsNode().boundsInRoot
        val label = compose.onNodeWithText("Вариант", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val density = compose.density
        assertEquals(with(density) { AppDialogStyle.contentPadding.toPx() }, row.left - window.left, density.density)
        assertEquals(with(density) { DIALOG_CONTROL_TEXT_START.toPx() }, label.left - row.left, density.density)
        compose.onNodeWithTag(DIALOG_CHOICE_ROW_TAG).performClick().assertIsSelected()
        assertTrue(picked.value)
    }

    @Test
    fun theVisibleEdgeOfTheLastIconSitsOnTheRightEdgeOfTheContent() {
        compose.setContent {
            Window {
                Row(Modifier.fillMaxWidth().testTag(ROW)) {
                    Text("Строка", Modifier.weight(1f))
                    DialogTrailingIcons {
                        IconButton({}) { Box(Modifier.size(24.dp).testTag(ICON)) }
                    }
                }
            }
        }
        val row = compose.onNodeWithTag(ROW).fetchSemanticsNode().boundsInRoot
        val icon = compose.onNodeWithTag(ICON, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // Меряем видимый значок 24 dp, а не клетку нажатия 48 dp: его правый край стоит на краю содержимого.
        assertEquals(row.right, icon.right, compose.density.density)
    }

    @Test
    fun theSwitchRowTogglesByTheWholeRow() {
        val checked = mutableStateOf(false)
        compose.setContent {
            Window { DialogSwitchRow("Поиск", checked.value, { checked.value = it }) }
        }
        compose.onNodeWithTag(DIALOG_SWITCH_ROW_TAG).performClick().assertIsOn()
        assertTrue(checked.value)
    }

    @androidx.compose.runtime.Composable
    private fun Window(content: @androidx.compose.runtime.Composable () -> Unit) {
        MaterialTheme {
            Box(Modifier.width(320.dp).testTag(WINDOW)) {
                Column(Modifier.padding(AppDialogStyle.contentPadding)) { content() }
            }
        }
    }
}

private const val WINDOW = "window"
private const val ROW = "row"
private const val ICON = "icon"
