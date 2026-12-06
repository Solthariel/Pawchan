package com.solthariel.pawchan.copyfiles

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import com.solthariel.pawchan.core.ui.AppNoticeHost
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SavedCopyFileDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val document = CopyDocument("content://test/1", "thread.zip", "application/zip", 0, -1)
    private var closed = 0
    private var browsed = 0

    @Test fun menuItemsStartAtTheSameEdgeAsTheTitleAndTheFileName() {
        openDialog()
        val title = bounds("Копия сохранена")
        assertEquals(title.left.value, bounds("thread.zip").left.value, TOLERANCE)
        assertEquals(title.left.value, bounds("Открыть").left.value, TOLERANCE)
        assertEquals(title.left.value, bounds("Поделиться").left.value, TOLERANCE)
        assertEquals(title.left.value, bounds("Показать копии").left.value, TOLERANCE)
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
    }
}
