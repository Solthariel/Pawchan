package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.search.ThreadTextIndex
import com.solthariel.pawchan.domain.thread.ReportingThreadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Every thread that was loaded from the network also lands in the offline text index. It keeps the reporting
 * interface of the repository it wraps: the thread screen asks for it by type.
 */
internal class IndexingThreadRepository(
    private val delegate: ReportingThreadRepository,
    private val index: ThreadTextIndex,
    private val scope: CoroutineScope,
) : ReportingThreadRepository by delegate {
    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
        delegate.loadThread(address).also { outcome ->
            if (outcome is DomainOutcome.Success) scope.launch { index.index(outcome.value) }
        }
}
