package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.ThreadEnding
import com.solthariel.pawchan.domain.workspace.ThreadEndingKind
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Patch 64: a tab remembers when it was opened and how its thread ended; old files and unknown kinds stay readable. */
class WorkspaceTabEndingCodecTest {
    @get:Rule val temporary = TemporaryFolder()

    private val ending = ThreadEnding(ThreadEndingKind.ARCHIVED, 99L, true)
    private val marked = OpenThread(journalThread(1), "t", 5L, 7, visitedAt = 123L, ending = ending)

    @Test fun marksSurviveTheJournalAndTheSnapshot() =
        runBlocking {
            val directory = temporary.newFolder()
            FileWorkspaceRepository(directory).update { it.copy(tabs = listOf(marked)) }
            assertEquals(marked, FileWorkspaceRepository(directory).load().tabs.single())
        }

    @Test fun aTabWithoutMarksIsWrittenWithoutThemAndReadsAsAlive() {
        val plain = OpenThread(journalThread(2), "plain")
        val text = encodeWorkspace(WorkspaceState(tabs = listOf(plain)))
        assertEquals(false, text.contains("\"ending\"") || text.contains("\"visitedAt\""))
        val tab = decodeWorkspace(text).tabs.single()
        assertNull(tab.ending)
        assertEquals(0L, tab.visitedAt)
    }

    @Test fun anUnknownEndingKindReadsAsNoEnding() {
        val written = encodeWorkspace(WorkspaceState(tabs = listOf(marked)))
        val text = written.replace("\"ARCHIVED\"", "\"FROM_THE_FUTURE\"")
        val tab = decodeWorkspace(text).tabs.single()
        assertNull(tab.ending)
        assertEquals(123L, tab.visitedAt)
    }
}
