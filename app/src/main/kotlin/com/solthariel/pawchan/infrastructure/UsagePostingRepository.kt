package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.posting.NewThreadDraft
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.posting.PostingProgressObserver
import com.solthariel.pawchan.domain.posting.PostingRepository
import com.solthariel.pawchan.domain.posting.ReplyDraft
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository

/** Counts a post only after the server accepted it; a new thread is also a created thread. */
internal class UsagePostingRepository(
    private val delegate: PostingRepository,
    private val stats: UsageStatisticsRepository,
) : PostingRepository by delegate {
    override suspend fun submitReply(
        address: ThreadAddress,
        draft: ReplyDraft,
        observer: PostingProgressObserver,
    ): PostingOutcome<PostId> {
        val outcome = delegate.submitReply(address, draft, observer)
        if (outcome is PostingOutcome.Success) {
            stats.record(UsageMetric.POSTS_SENT, identity = "$address/${outcome.value.value}")
        }
        return outcome
    }

    override suspend fun createThread(
        board: BoardAddress,
        draft: NewThreadDraft,
        observer: PostingProgressObserver,
    ): PostingOutcome<ThreadAddress> {
        val outcome = delegate.createThread(board, draft, observer)
        if (outcome is PostingOutcome.Success) {
            val identity = "${outcome.value}/${outcome.value.thread.value}"
            stats.record(UsageMetric.POSTS_SENT, identity = identity)
            stats.record(UsageMetric.THREADS_CREATED, identity = identity)
        }
        return outcome
    }
}
