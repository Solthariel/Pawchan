package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.solthariel.pawchan.core.ui.APP_COMPACT_TOOLBAR_BUTTON_WIDTH
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_BUTTON_SIZE
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_HORIZONTAL_INSET
import com.solthariel.pawchan.thread.SEARCH_COUNTER_TAG
import com.solthariel.pawchan.thread.ThreadSearchBar
import com.solthariel.pawchan.thread.ThreadToolsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ThreadSearchBarLayoutRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var tools: ThreadToolsState
    private val moves = mutableListOf<Int>()

    @Test fun resultArrowsAreCompactAndSitRightAfterTheCounter() {
        show()
        val counter = bounds(SEARCH_COUNTER_TAG)
        val previous = arrow(PREVIOUS)
        val next = arrow(NEXT)
        assertEquals(APP_COMPACT_TOOLBAR_BUTTON_WIDTH.value, previous.width.value, TOLERANCE)
        assertEquals(APP_COMPACT_TOOLBAR_BUTTON_WIDTH.value, next.width.value, TOLERANCE)
        assertEquals(counter.right.value, previous.left.value, TOLERANCE)
        assertEquals(previous.right.value, next.left.value, TOLERANCE)
        assertEquals(APP_TOOLBAR_BUTTON_SIZE.value, previous.height.value, TOLERANCE)
    }

    @Test fun lastArrowSitsOverTheCentreColumnOfTheOtherToolbarButtons() {
        show()
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val next = arrow(NEXT)
        val centre = (next.left.value + next.right.value) / 2
        val standardCentre = root.right.value - APP_TOOLBAR_HORIZONTAL_INSET.value - APP_TOOLBAR_BUTTON_SIZE.value / 2
        assertEquals(standardCentre, centre, TOLERANCE)
    }

    @Test fun counterKeepsItsWidthWhenTheNumbersGrow() {
        show()
        val empty = bounds(SEARCH_COUNTER_TAG)
        assertTrue(empty.width.value >= MIN_COUNTER_WIDTH)
        compose.runOnIdle {
            tools.results = (1L..118L).toList()
            tools.resultIndex = 99
        }
        compose.waitForIdle()
        val full = bounds(SEARCH_COUNTER_TAG)
        assertTrue(full.width.value >= empty.width.value)
        assertEquals(full.right.value, arrow(PREVIOUS).left.value, TOLERANCE)
    }

    @Test fun arrowsAreDisabledUntilThereAreResultsAndReportTheirDirection() {
        show()
        compose.onNodeWithContentDescription(PREVIOUS).assertIsNotEnabled()
        compose.onNodeWithContentDescription(NEXT).assertIsNotEnabled()
        compose.runOnIdle { tools.results = listOf(3L, 7L) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(PREVIOUS).assertIsEnabled().performClick()
        compose.onNodeWithContentDescription(NEXT).assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf(-1, 1), moves) }
    }

    private fun show() {
        compose.setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                tools = remember { ThreadToolsState(scope) }
                ThreadSearchBar(tools, null) { moves += it }
            }
        }
    }

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun arrow(description: String): DpRect {
        val node = compose.onNodeWithContentDescription(description)
        return node.getUnclippedBoundsInRoot()
    }

    private companion object {
        const val PREVIOUS = "Предыдущее совпадение"
        const val NEXT = "Следующее совпадение"
        const val TOLERANCE = 0.5f
        const val MIN_COUNTER_WIDTH = 36f
    }
}
