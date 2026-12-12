package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository
import com.solthariel.pawchan.domain.thread.ReportingThreadRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository

/** Counts a report only after the server accepted it; a rejected or failed one is not counted. */
internal class UsageReportingThreadRepository(
    private val delegate: ReportingThreadRepository,
    private val stats: UsageStatisticsRepository,
) : ReportingThreadRepository by delegate {
    override suspend fun reportPost(
        address: ThreadAddress,
        post: PostId,
        comment: String,
    ): PostingOutcome<Unit> {
        val outcome = delegate.reportPost(address, post, comment)
        if (outcome is PostingOutcome.Success) {
            stats.record(UsageMetric.REPORTS_SENT, identity = "$address/${post.value}")
        }
        return outcome
    }
}

/** A source that cannot report is returned as it is, so nothing is counted for it. */
internal fun ThreadRepository.countingReports(stats: UsageStatisticsRepository): ThreadRepository =
    (this as? ReportingThreadRepository)?.let { UsageReportingThreadRepository(it, stats) } ?: this
