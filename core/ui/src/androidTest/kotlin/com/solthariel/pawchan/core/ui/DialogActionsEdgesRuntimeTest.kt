package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Текст левой кнопки начинается на левом краю содержимого, текст правых кончается на правом (патч 50). */
class DialogActionsEdgesRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTextOfTheOuterButtonsSitsOnTheEdgesOfTheContent() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    Column(Modifier.padding(AppDialogStyle.contentPadding)) {
                        DialogActions(
                            confirm = { TextButton({}) { Text("Готово") } },
                            dismiss = { TextButton({}) { Text("Отмена") } },
                            neutral = { DialogNeutralButton({}) { Text("Сбросить") } },
                        )
                    }
                }
            }
        }
        val row = compose.onNodeWithTag("dialog-actions").fetchSemanticsNode().boundsInRoot
        val reset = compose.onNodeWithText("Сбросить", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val done = compose.onNodeWithText("Готово", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("left edge: row=$row reset=$reset", row.left, reset.left, EDGE_TOLERANCE_PX)
        assertEquals("right edge: row=$row done=$done", row.right, done.right, EDGE_TOLERANCE_PX)
    }

    @Test
    fun aLoneCancelButtonAlsoEndsOnTheRightEdge() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.width(320.dp)) {
                    Column(Modifier.padding(AppDialogStyle.contentPadding)) {
                        DialogActions(confirm = null, dismiss = { TextButton({}) { Text("Отмена") } })
                    }
                }
            }
        }
        val row = compose.onNodeWithTag("dialog-actions").fetchSemanticsNode().boundsInRoot
        val cancel = compose.onNodeWithText("Отмена", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("right edge: row=$row cancel=$cancel", row.right, cancel.right, EDGE_TOLERANCE_PX)
    }
}

private const val EDGE_TOLERANCE_PX = 2f
