package com.solthariel.pawchan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.posting.PostingFailure
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.domain.thread.ReportingThreadRepository
import com.solthariel.pawchan.thread.ThreadReportController
import com.solthariel.pawchan.thread.ThreadReportDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ThreadReportDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private var sentCount = -1
    private var closed = 0

    @Test fun everyAcceptedReportHandsOverToTheHostInsteadOfStayingOpen() {
        show(setOf(1, 2, 3), rejectOnce = null)
        reportWith("спам")
        compose.waitUntil(WAIT_MILLIS) { sentCount == 3 }
        assertEquals(0, closed)
    }

    @Test fun halfwayRejectionShowsTheCountAndTheReasonAndKeepsWhatWasTyped() {
        show(setOf(1, 2, 3), rejectOnce = 2)
        reportWith("спам")
        compose.waitUntil(WAIT_MILLIS) { shown("Отправлено 1 из 3") }
        compose.onNodeWithText("Слишком часто", substring = true).assertExists()
        compose.onNode(hasSetTextAction()).assertTextContains("спам")
        compose.onNodeWithText("Отправить").assertIsEnabled()
        assertEquals(-1, sentCount)
    }

    @Test fun retryAfterHalfwayRejectionSendsTheRestAndHandsOverWithTheFullCount() {
        show(setOf(1, 2, 3), rejectOnce = 2)
        reportWith("спам")
        compose.waitUntil(WAIT_MILLIS) { shown("Отправлено 1 из 3") }
        compose.onNodeWithText("Отправить").performClick()
        compose.waitUntil(WAIT_MILLIS) { sentCount == 3 }
    }

    @Test fun sendStaysDisabledWithoutAReason() {
        show(setOf(1), rejectOnce = null)
        compose.onNodeWithText("Отправить").assertIsNotEnabled()
    }

    private fun reportWith(reason: String) {
        compose.onNode(hasSetTextAction()).performTextInput(reason)
        compose.onNodeWithText("Отправить").performClick()
    }

    private fun show(
        ids: Set<Long>,
        rejectOnce: Long?,
    ) {
        compose.setContent { Host(ids, rejectOnce) }
    }

    @Composable
    private fun Host(
        ids: Set<Long>,
        rejectOnce: Long?,
    ) {
        val scope = rememberCoroutineScope()
        val controller = remember { ThreadReportController(scope, address(), OnceRejecting(rejectOnce)) }
        ThreadTestTheme(ThemePreference.DARK) {
            ThreadReportDialog(controller, ids, onSent = { sentCount = it }) { closed++ }
        }
    }

    private fun address(): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("2ch")), requireNotNull(BoardId.parse("b"))),
            requireNotNull(ThreadId.parse(1)),
        )

    private fun shown(text: String): Boolean = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private class OnceRejecting(
        private var rejectOnce: Long?,
    ) : ReportingThreadRepository {
        override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
            DomainOutcome.Failure(DomainFailure.NetworkUnavailable)

        override suspend fun reportPost(
            address: ThreadAddress,
            post: PostId,
            comment: String,
        ): PostingOutcome<Unit> {
            if (post.value == rejectOnce) {
                rejectOnce = null
                return PostingOutcome.Failure(PostingFailure.Rejected("Слишком часто"))
            }
            return PostingOutcome.Success(Unit)
        }
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
    }
}
