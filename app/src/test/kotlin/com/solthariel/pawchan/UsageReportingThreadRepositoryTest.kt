package com.solthariel.pawchan

import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.posting.PostingFailure
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.statistics.UsageDay
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository
import com.solthariel.pawchan.domain.thread.ReportingThreadRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.infrastructure.UsageReportingThreadRepository
import com.solthariel.pawchan.infrastructure.countingReports
import com.solthariel.pawchan.navigation.boardAddress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageReportingThreadRepositoryTest {
    private val address = ThreadAddress(requireNotNull(boardAddress("dvach", "b")), requireNotNull(ThreadId.parse(42)))
    private val post = requireNotNull(PostId.parse(45))

    @Test fun acceptedReportCountsOnceAndKeepsTheResult() =
        runBlocking {
            val stats = RecordingUsage()
            val repository = UsageReportingThreadRepository(Reporter(PostingOutcome.Success(Unit)), stats)
            val outcome = repository.reportPost(address, post, "спам")
            assertEquals(PostingOutcome.Success(Unit), outcome)
            assertEquals(listOf(Triple(UsageMetric.REPORTS_SENT, 1L, "$address/45")), stats.events)
        }

    @Test fun rejectedOrFailedReportIsNotCounted() =
        runBlocking {
            val stats = RecordingUsage()
            listOf(PostingFailure.Rejected("нельзя"), PostingFailure.NetworkTimeout).forEach { failure ->
                val result = PostingOutcome.Failure(failure)
                val repository = UsageReportingThreadRepository(Reporter(result), stats)
                assertSame(result, repository.reportPost(address, post, "спам"))
            }
            assertTrue(stats.events.isEmpty())
        }

    @Test fun aSourceWithoutReportingIsLeftAsItIs() {
        val plain =
            object : ThreadRepository {
                override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
                    DomainOutcome.Failure(DomainFailure.UnsupportedSite)
            }
        assertSame(plain, plain.countingReports(RecordingUsage()))
    }

    @Test fun aReportingSourceIsWrappedAndStillReports() {
        val wrapped = Reporter(PostingOutcome.Success(Unit)).countingReports(RecordingUsage())
        assertTrue(wrapped is UsageReportingThreadRepository)
    }

    private class Reporter(
        private val result: PostingOutcome<Unit>,
    ) : ReportingThreadRepository {
        override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
            DomainOutcome.Failure(DomainFailure.UnsupportedSite)

        override suspend fun reportPost(
            address: ThreadAddress,
            post: PostId,
            comment: String,
        ): PostingOutcome<Unit> = result
    }

    private class RecordingUsage : UsageStatisticsRepository {
        override val days = MutableStateFlow(emptyList<UsageDay>())
        override val available = MutableStateFlow(true)
        val events = mutableListOf<Triple<UsageMetric, Long, String?>>()

        override suspend fun record(
            metric: UsageMetric,
            amount: Long,
            identity: String?,
        ) {
            events.add(Triple(metric, amount, identity))
        }

        override suspend fun reset() = events.clear()
    }
}
