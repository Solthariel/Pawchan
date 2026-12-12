package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.settings.CenteredDialogTitle
import com.solthariel.pawchan.settings.DIALOG_TITLE_TAG
import com.solthariel.pawchan.settings.SettingsItem
import com.solthariel.pawchan.settings.SettingsItemRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Заголовок диалога выбора и любого другого окна стоит по центру. */
class SettingsChoiceDialogRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTitleOfAChoiceDialogIsCentered() {
        compose.setContent {
            MaterialTheme {
                SettingsItemRow(SettingsItem.Choice("Скорость", listOf("1x", "1.25x"), 0) {})
            }
        }
        compose.onNodeWithText("Скорость").performClick()
        assertTheTitleIsCentered()
    }

    @Test
    fun aTitleOverListRowsIsCentered() {
        compose.setContent {
            MaterialTheme {
                AppAlertDialog(
                    onDismissRequest = {},
                    title = { CenteredDialogTitle("Заголовок") },
                    text = { Text("Строка") },
                )
            }
        }
        assertTheTitleIsCentered()
    }

    private fun assertTheTitleIsCentered() {
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithTag(DIALOG_TITLE_TAG)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals(layout.size.width / 2f, (layout.getLineLeft(0) + layout.getLineRight(0)) / 2f, 2f)
    }
}
