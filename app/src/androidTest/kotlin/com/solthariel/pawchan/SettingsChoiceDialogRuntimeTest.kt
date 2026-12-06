package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.settings.INSET_DIALOG_TITLE_TAG
import com.solthariel.pawchan.settings.InsetDialogTitle
import com.solthariel.pawchan.settings.LIST_ITEM_INSET
import com.solthariel.pawchan.settings.RADIO_RING_INSET
import com.solthariel.pawchan.settings.SettingsItem
import com.solthariel.pawchan.settings.SettingsItemRow
import com.solthariel.pawchan.settings.SettingsRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Заголовок диалога выбора начинается над левым краем кружков, а не левее них. */
class SettingsChoiceDialogRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTitleStartsOverTheLeftEdgeOfTheRadioRing() {
        compose.setContent {
            MaterialTheme {
                SettingsItemRow(SettingsItem.Choice("Скорость", listOf("1x", "1.25x"), 0) {})
            }
        }
        compose.onNodeWithText("Скорость").performClick()
        val title = compose.onNodeWithTag(INSET_DIALOG_TITLE_TAG).fetchSemanticsNode().boundsInRoot
        val row = compose.onAllNodes(isSelectable())[0].fetchSemanticsNode().boundsInRoot
        val inset = with(compose.density) { RADIO_RING_INSET.toPx() }
        assertEquals(row.left + inset, title.left, 2f)
    }

    @Test
    fun aTitleOverListRowsStartsWhereTheRowTextStarts() {
        compose.setContent {
            MaterialTheme {
                AppAlertDialog(
                    onDismissRequest = {},
                    title = { InsetDialogTitle("Заголовок", LIST_ITEM_INSET) },
                    text = { SettingsRow("Строка", null, onClick = {}) },
                )
            }
        }
        val title = compose.onNodeWithTag(INSET_DIALOG_TITLE_TAG).fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithText("Строка", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(row.left, title.left, 2f)
    }
}
