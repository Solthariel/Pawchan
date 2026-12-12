package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.thread.ThreadRolloverAction
import com.solthariel.pawchan.thread.ThreadRolloverMenuItem
import com.solthariel.pawchan.thread.ThreadToolsState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Подпись «Включить/Выключить автоперекат» не меняется на глазах, пока меню закрывается после нажатия. */
class ThreadRolloverMenuItemRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private var enabled by mutableStateOf(false)
    private var open by mutableStateOf(true)
    private var toggles = 0

    private fun show() {
        compose.setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                val tools = remember { ThreadToolsState(scope) }
                if (open) {
                    ThreadRolloverMenuItem(
                        ThreadRolloverAction(enabled, true) {
                            toggles++
                            enabled = !enabled
                        },
                        tools,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun theLabelStaysWhileTheMenuClosesAfterTheTap() {
        show()
        compose.onNodeWithText("Включить автоперекат").performClick()
        compose.runOnIdle { assertEquals(1, toggles) }
        compose.onNodeWithText("Включить автоперекат").assertExists()
        compose.onNodeWithText("Выключить автоперекат").assertDoesNotExist()
    }

    @Test fun theNextOpeningShowsTheNewLabelAndTheTapTurnsItBack() {
        show()
        compose.onNodeWithText("Включить автоперекат").performClick()
        compose.runOnIdle { open = false }
        compose.runOnIdle { open = true }
        compose.onNodeWithText("Выключить автоперекат").assertExists()
        compose.onNodeWithText("Выключить автоперекат").performClick()
        compose.runOnIdle {
            assertEquals(2, toggles)
            open = false
        }
        compose.runOnIdle { open = true }
        compose.onNodeWithText("Включить автоперекат").assertExists()
    }
}
