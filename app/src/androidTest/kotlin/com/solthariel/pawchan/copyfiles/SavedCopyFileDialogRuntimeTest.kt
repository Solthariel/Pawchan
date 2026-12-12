package com.solthariel.pawchan.copyfiles

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.width
import com.solthariel.pawchan.core.ui.AppNoticeHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SavedCopyFileDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val document = CopyDocument("content://test/1", "thread.zip", "application/zip", 0, -1)
    private var closed = 0
    private var browsed = 0

    @Test fun menuItemsStartAtTheSameEdgeAsTheFileNameAndTheTitleIsCentered() {
        openDialog()
        val edge = bounds("thread.zip").left.value
        assertEquals(edge, bounds("Открыть").left.value, TOLERANCE)
        assertEquals(edge, bounds("Поделиться").left.value, TOLERANCE)
        assertEquals(edge, bounds("Показать копии").left.value, TOLERANCE)
        val window = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        val title = bounds("Копия сохранена")
        assertEquals(window.width.value / 2, (title.left.value + title.right.value) / 2, CENTER_TOLERANCE)
    }

    @Test fun showCopiesClosesTheDialogAndOpensTheList() {
        openDialog()
        compose.onNodeWithText("Показать копии").performClick()
        compose.runOnIdle {
            assertEquals(1, closed)
            assertEquals(1, browsed)
        }
    }

    @Test fun nothingIsShownUntilTheNoticeActionIsPressed() {
        show()
        compose.onNodeWithText("Копия сохранена").assertDoesNotExist()
        compose.onNodeWithText("Действия").performClick()
        compose.onNodeWithText("Копия сохранена").assertExists()
    }

    private fun show() {
        compose.setContent {
            MaterialTheme {
                AppNoticeHost { SavedCopyFileDialog(document, { closed++ }, { browsed++ }) }
            }
        }
    }

    private fun openDialog() {
        show()
        compose.onNodeWithText("Действия").performClick()
        compose.waitForIdle()
    }

    private fun bounds(text: String): DpRect = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private companion object {
        const val TOLERANCE = 0.5f
        const val CENTER_TOLERANCE = 2f
    }
}
