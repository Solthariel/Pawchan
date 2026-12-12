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
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.thread.ThreadActions
import com.solthariel.pawchan.thread.ThreadMenuActions
import com.solthariel.pawchan.thread.ThreadOverflowMenu
import com.solthariel.pawchan.thread.ThreadRolloverAction
import com.solthariel.pawchan.thread.ThreadToolsState
import com.solthariel.pawchan.thread.ThreadUiState
import com.solthariel.pawchan.thread.toThreadUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Меню треда после «Включить/Выключить автоперекат» пропадает сразу, без затухания и смены подписи. */
class ThreadRolloverMenuCloseRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private var enabled by mutableStateOf(true)
    private var toggles = 0
    private lateinit var tools: ThreadToolsState

    private fun actions() =
        ThreadActions(
            {},
            {},
            {},
            {},
            menu =
                ThreadMenuActions(
                    rollover =
                        ThreadRolloverAction(enabled, true) {
                            toggles++
                            enabled = !enabled
                        },
                ),
        )

    private fun show() {
        val content = content()
        compose.setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                tools = remember { ThreadToolsState(scope).also { it.menu = true } }
                ThreadOverflowMenu(tools, content, actions())
            }
        }
        compose.waitForIdle()
    }

    @Test fun theTapRemovesTheMenuAtOnceEvenWhileAnimationsStand() {
        show()
        compose.onNodeWithText("Выключить автоперекат").assertExists()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Выключить автоперекат").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Выключить автоперекат").assertDoesNotExist()
        compose.onNodeWithText("Включить автоперекат").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, toggles) }
    }

    @Test fun theMenuOpensAgainWithTheNewLabel() {
        show()
        compose.onNodeWithText("Выключить автоперекат").performClick()
        compose.runOnIdle { tools.menu = true }
        compose.onNodeWithText("Включить автоперекат").assertExists()
        compose.onNodeWithText("Выключить автоперекат").assertDoesNotExist()
    }

    private fun content(): ThreadUiState.Content {
        val address = requireNotNull(threadAddress("dvach", "po", 1L))
        val post =
            BoardPost(
                PostAddress(address, requireNotNull(PostId.parse(1L))),
                PostContent(PostDocument.plain("Пост"), PostMetadata(null, null, false)),
                emptyList(),
            )
        return DomainOutcome
            .Success(ThreadSnapshot(address, "Тема", ThreadFlags(false, false, false), listOf(post)))
            .toThreadUiState() as ThreadUiState.Content
    }
}
