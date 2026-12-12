package com.solthariel.pawchan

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
import com.solthariel.pawchan.domain.thread.ReportingThreadRepository
import com.solthariel.pawchan.thread.ThreadReportController
import com.solthariel.pawchan.thread.reportTargets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThreadReportRetryTest {
    @Test fun deletedAndAlreadyAcceptedPostsAreNotReported() {
        assertEquals(setOf(2L, 5L), reportTargets(setOf(2, 3, 4, 5), deleted = setOf(3), sent = setOf(4)))
        assertEquals(emptySet<Long>(), reportTargets(setOf(3), deleted = setOf(3)))
        assertEquals(setOf(7L), reportTargets(setOf(7), deleted = emptySet()))
    }

    @Test fun halfwayRejectionKeepsAcceptedPostsAndTheReasonForRetry() =
        runTest {
            val repository = FlakyReportRepository(rejectOnce = 3)
            val controller = ThreadReportController(this, address(), repository)
            controller.submit(listOf(2, 3, 4), "спам")
            advanceUntilIdle()
            assertEquals(setOf(2L), controller.state.value.sentIds)
            assertEquals(1, controller.state.value.sent)
            assertEquals("Слишком часто", controller.state.value.failure)
            assertEquals(listOf(2L), repository.accepted)
        }

    @Test fun retryReportsOnlyWhatIsLeftAndClearsTheOldFailure() =
        runTest {
            val repository = FlakyReportRepository(rejectOnce = 3)
            val controller = ThreadReportController(this, address(), repository)
            controller.submit(listOf(2, 3, 4), "спам")
            advanceUntilIdle()
            val left = listOf(2L, 3L, 4L) - controller.state.value.sentIds
            controller.submit(left, "спам")
            advanceUntilIdle()
            assertEquals(listOf(2L, 3L, 4L), repository.accepted)
            assertEquals(3, controller.state.value.sent)
            assertNull(controller.state.value.failure)
        }

    @Test fun resetForgetsWhatWasAcceptedInThePreviousWindow() =
        runTest {
            val controller = ThreadReportController(this, address(), FlakyReportRepository(rejectOnce = null))
            controller.submit(listOf(2), "спам")
            advanceUntilIdle()
            controller.reset()
            assertEquals(emptySet<Long>(), controller.state.value.sentIds)
        }

    private fun address(): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
            requireNotNull(ThreadId.parse(1)),
        )
}

/** Rejects the post [rejectOnce] on its first attempt and accepts everything else. */
private class FlakyReportRepository(
    private var rejectOnce: Long?,
) : ReportingThreadRepository {
    val accepted = mutableListOf<Long>()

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
        accepted += post.value
        return PostingOutcome.Success(Unit)
    }
}
