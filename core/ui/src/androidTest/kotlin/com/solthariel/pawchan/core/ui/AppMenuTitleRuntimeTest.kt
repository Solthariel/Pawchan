package com.solthariel.pawchan.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppMenuTitleRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun titleIsCenteredBetweenEqualFields() {
        show("ММА #1942")
        val layout = layout()
        assertEquals(1, layout.lineCount)
        assertCentered(layout, 0)
        val button = compose.onNode(hasClickAction()).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag(APP_MENU_TITLE_TAG).fetchSemanticsNode().boundsInRoot
        val expected = with(compose.density) { APP_MENU_TITLE_START.toPx() }
        assertEquals(expected, title.left - button.left, TOLERANCE)
        assertEquals(expected, button.right - title.right, TOLERANCE)
    }

    @Test fun longTitleWrapsToTwoCenteredLinesAndThenEllipsizes() {
        show(LONG_TITLE)
        val layout = layout()
        assertEquals(2, layout.lineCount)
        assertTrue("Last line must be shortened", layout.isLineEllipsized(1))
        repeat(layout.lineCount) { assertCentered(layout, it) }
    }

    @Test fun fileNameKeepsToOneLineWhenAskedTo() {
        show(LONG_TITLE, maxLines = 1)
        val layout = layout()
        assertEquals(1, layout.lineCount)
        assertTrue(layout.isLineEllipsized(0))
    }

    private fun show(
        text: String,
        maxLines: Int = 2,
    ) {
        compose.setContent {
            MaterialTheme {
                AppMenuDialog({}) {
                    AppMenuTitle(text, maxLines = maxLines)
                    ActionMenuItem("Закрыть", {})
                }
            }
        }
    }

    private fun assertCentered(
        layout: TextLayoutResult,
        line: Int,
    ) {
        val middle = (layout.getLineLeft(line) + layout.getLineRight(line)) / 2f
        assertEquals("Title line $line must be centered", layout.size.width / 2f, middle, TOLERANCE)
    }

    private fun layout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(APP_MENU_TITLE_TAG).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("Text layout must be available", it(layouts))
        }
        return layouts.single()
    }
}

private const val TOLERANCE = 2f
private val LONG_TITLE = "Тред о юниорском фигурном катании ".repeat(8).trim()
