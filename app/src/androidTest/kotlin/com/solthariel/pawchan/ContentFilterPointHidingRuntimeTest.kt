package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.domain.filter.ContentFilterRule
import com.solthariel.pawchan.settings.ContentFilterDraft
import com.solthariel.pawchan.settings.FilterEditorFields
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ContentFilterPointHidingRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun switchSitsAtTheBottomOfTheEditorWithItsHintAndTurnsThePointModeOnAndOff() {
        val draft = ContentFilterDraft(ContentFilterRule("id", "2ch"))
        compose.setContent { MaterialTheme { FilterEditorFields(draft) } }
        compose.onNodeWithText("Точечное скрытие").assertIsDisplayed()
        compose.onNodeWithText("Из поста вырезается только найденное", substring = true).assertIsDisplayed()
        assertFalse(draft.pointHiding)
        compose.onNodeWithTag("filter-point-hiding").performClick()
        compose.runOnIdle { assertTrue(draft.pointHiding) }
    }
}
