package com.solthariel.pawchan.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CompactNotifierRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun handlerEventsShowAOneLinePillInsteadOfASystemToast() {
        compose.setContent { Host { notify -> notify("Сохранено") } }
        compose.onNodeWithText("Сохранено").assertIsDisplayed()
    }

    @Test
    fun theLatestMessageReplacesThePreviousOne() {
        compose.setContent {
            Host { notify ->
                notify("Первое")
                notify("Второе")
            }
        }
        compose.onNodeWithText("Второе").assertIsDisplayed()
        compose.onNodeWithText("Первое").assertDoesNotExist()
    }

    @Test
    fun aLongMessageWrapsToMoreLinesInsteadOfBeingCutOff() {
        val long =
            "Очень длинное сообщение, которое никак не помещается в одну строку и переносится целиком, " +
                "а не обрезается многоточием"
        var message by mutableStateOf("Готово")
        compose.setContent {
            MaterialTheme {
                AppNoticeHost {
                    val notify = rememberCompactNotifier()
                    LaunchedEffect(notify, message) { notify(message) }
                }
            }
        }
        val oneLine = noticeHeight()
        message = long
        compose.waitForIdle()
        val wrapped = noticeHeight()
        assertTrue("the wrapped notice is taller than a one-line pill", wrapped > oneLine)
        compose.onNodeWithText(long).assertIsDisplayed()
    }

    @Test
    fun theActionRunsOnTapAndOnlyTheActionIsClickable() {
        var turnedOn = 0
        compose.setContent {
            Host { notify -> notify("Автоперекат выключен", NoticeAction("Включить") { turnedOn++ }) }
        }
        compose.onNodeWithText("Автоперекат выключен").performClick()
        compose.runOnIdle { assertEquals(0, turnedOn) }
        compose.onNodeWithText("Включить").performClick()
        compose.runOnIdle { assertEquals(1, turnedOn) }
    }

    private fun noticeHeight(): Int {
        val node = compose.onNodeWithTag("app-notice").fetchSemanticsNode()
        return node.size.height
    }

    @Composable
    private fun Host(show: (CompactNotifier) -> Unit) {
        MaterialTheme {
            AppNoticeHost {
                val notify = rememberCompactNotifier()
                LaunchedEffect(notify) { show(notify) }
            }
        }
    }
}
