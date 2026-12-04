package com.solthariel.pawchan

import com.solthariel.pawchan.domain.statistics.UsageDay
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import com.solthariel.pawchan.navigation.threadAddress
import com.solthariel.pawchan.workspace.recordWorkspaceChanges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceUsageTest {
    private val address = requireNotNull(threadAddress("dvach", "b", 42))

    @Test fun hidingAndRestoringAThreadIsNotCounted() =
        runTest {
            val stats = WorkspaceUsageEvents()
            val before = WorkspaceState()
            val hidden = before.copy(marks = before.marks.copy(hidden = setOf(address)))
            recordWorkspaceChanges(stats, before, hidden)
            recordWorkspaceChanges(stats, hidden, before)
            assertTrue(stats.events.isEmpty())
        }
}

private class WorkspaceUsageEvents : UsageStatisticsRepository {
    override val days = MutableStateFlow(emptyList<UsageDay>())
    override val available = MutableStateFlow(true)
    val events = mutableListOf<Pair<UsageMetric, String?>>()

    override suspend fun record(
        metric: UsageMetric,
        amount: Long,
        identity: String?,
    ) {
        if (amount > 0) events += metric to identity
    }

    override suspend fun reset() = events.clear()
}
