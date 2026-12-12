package com.solthariel.pawchan

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.ThreadAppearance
import com.solthariel.pawchan.thread.ThreadAppearanceDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ThreadAppearanceDialogAlignmentTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theDefaultButtonTextStartsOnTheSameLeftEdgeAsTheTitle() {
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) { ThreadAppearanceDialog(ThreadAppearance(), {}, {}) }
        }
        val title = compose.onNodeWithText("Внешний вид").fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithText("По умолчанию").fetchSemanticsNode().boundsInRoot
        assertEquals(title.left, button.left, 0.5f)
    }
}
