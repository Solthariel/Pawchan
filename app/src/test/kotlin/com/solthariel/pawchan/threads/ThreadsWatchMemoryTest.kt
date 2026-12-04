package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.navigation.threadAddress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThreadsWatchMemoryTest {
    private val address = requireNotNull(threadAddress("dvach", "b", 42L))

    @Test
    fun returningToThreadsKeepsTheCountersAndDoesNotRecheckBeforeTheInterval() =
        runTest {
            val memory = ThreadsWatchMemory()
            val remote = CountingThreads()
            var clock = 1_000L
            val first = FavoriteThreadsWatch(backgroundScope, NoHistory, remote, null, memory) { clock }
            assertEquals(0L, first.untilNextCheck(INTERVAL))
            first.refresh(listOf(address))
            runCurrent()
            assertEquals(1, remote.calls)
            assertTrue(first.counters.getValue(address).error)

            clock += 10_000L
            val second = FavoriteThreadsWatch(backgroundScope, NoHistory, remote, null, memory) { clock }
            assertEquals(first.counters, second.counters)
            assertEquals(20_000L, second.untilNextCheck(INTERVAL))
            clock += 20_000L
            assertEquals(0L, second.untilNextCheck(INTERVAL))
        }

    @Test
    fun aCheckStartedBeforeLeavingFinishesAndIsNotStartedTwice() =
        runTest {
            val memory = ThreadsWatchMemory()
            val gate = CompletableDeferred<Unit>()
            val remote = CountingThreads(gate)
            val first = FavoriteThreadsWatch(backgroundScope, NoHistory, remote, null, memory) { 0L }
            first.refresh(listOf(address))
            runCurrent()
            val second = FavoriteThreadsWatch(backgroundScope, NoHistory, remote, null, memory) { 0L }
            assertTrue(second.refreshing)
            second.refresh(listOf(address))
            gate.complete(Unit)
            runCurrent()
            assertEquals(1, remote.calls)
            assertFalse(second.refreshing)
            assertFalse(second.counters.getValue(address).running)
        }

    @Test
    fun aClockSetBackNeverWaitsLongerThanOneInterval() =
        runTest {
            val memory = ThreadsWatchMemory()
            memory.checkedAt = 50_000L
            val watch = FavoriteThreadsWatch(backgroundScope, NoHistory, CountingThreads(), null, memory) { 1_000L }
            assertEquals(INTERVAL, watch.untilNextCheck(INTERVAL))
        }
}

private const val INTERVAL = 30_000L

private class CountingThreads(
    private val gate: CompletableDeferred<Unit>? = null,
) : ThreadRepository {
    var calls = 0

    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
        calls++
        gate?.await()
        return DomainOutcome.Failure(DomainFailure.NetworkUnavailable)
    }
}

private object NoHistory : ThreadHistoryRepository {
    override suspend fun load(address: ThreadAddress): ThreadSnapshot? = null

    override suspend fun save(snapshot: ThreadSnapshot) = error("No successful refresh")

    override suspend fun erase(address: ThreadAddress) = error("Must keep existing history")
}
