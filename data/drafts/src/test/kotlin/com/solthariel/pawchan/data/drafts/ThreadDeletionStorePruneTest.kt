package com.solthariel.pawchan.data.drafts

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Patch 64: deletion markers can be cleared, and old ones nobody refers to are pruned. */
class ThreadDeletionStorePruneTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun clearRemovesOnlyThatMarkerAndIsRepeatable() =
        runBlocking {
            val store = FileThreadDeletionStore(temporary.newFolder())
            store.markDeleted(journalThread(1))
            store.markDeleted(journalThread(2))
            store.clear(journalThread(1))
            store.clear(journalThread(1))
            assertFalse(store.contains(journalThread(1)))
            assertTrue(store.contains(journalThread(2)))
        }

    @Test fun pruneRemovesOldUnreferencedMarkersAndKeepsFreshAndReferencedOnes() =
        runBlocking {
            val directory = temporary.newFolder()
            val store = FileThreadDeletionStore(directory)
            listOf(1L, 2L, 3L).forEach { store.markDeleted(journalThread(it)) }
            directory.listFiles().orEmpty().forEach { it.setLastModified(1_000L) }
            store.markDeleted(journalThread(4))
            store.prune(setOf(journalThread(1)), olderThanMillis = 2_000L)
            assertTrue(store.contains(journalThread(1)))
            assertFalse(store.contains(journalThread(2)))
            assertFalse(store.contains(journalThread(3)))
            assertTrue(store.contains(journalThread(4)))
        }

    @Test fun pruneLeavesForeignFilesAlone() =
        runBlocking {
            val directory = temporary.newFolder()
            val foreign = File(directory, "notes.txt")
            foreign.writeText("x")
            foreign.setLastModified(1_000L)
            FileThreadDeletionStore(directory).prune(emptySet(), olderThanMillis = 2_000L)
            assertTrue(foreign.exists())
        }
}
