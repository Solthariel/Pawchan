package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.withRoutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/** Patch 63: workspace changes are appended to a journal instead of rewriting workspace.json every time. */
class WorkspaceJournalTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun unchangedStateWritesNothing() =
        runBlocking {
            val directory = temporary.newFolder()
            val repository = FileWorkspaceRepository(directory)
            repository.update { it.withRoutes(last = "boards") }
            val journal = File(directory, "workspace.log")
            val length = journal.length()
            repository.update { it }
            repository.update { it.copy() }
            repository.update { it.withRoutes(last = "boards") }
            repository.update { it.copy(tabs = it.tabs.toList()) }
            assertEquals(length, journal.length())
            assertFalse(File(directory, "workspace.json").exists())
        }

    @Test fun everySectionSurvivesRestartWithoutRewritingTheSnapshot() =
        runBlocking {
            val directory = temporary.newFolder()
            FileWorkspaceRepository(directory).update { fullWorkspace() }
            assertFalse(File(directory, "workspace.json").exists())
            val loaded = FileWorkspaceRepository(directory).load()
            assertSameOnDisk(fullWorkspace(), loaded)
            val expected = fullWorkspace().marks.seen
            val seen = loaded.marks.seen
            assertEquals(expected.keys.toList(), seen.keys.toList())
        }

    @Test fun cutAtEveryByteOfTheLastRecordKeepsThePreviousStateAndLaterWrites() =
        runBlocking {
            val directory = temporary.newFolder()
            val journal = File(directory, "workspace.log")
            val before = FileWorkspaceRepository(directory).update { fullWorkspace() }
            val start = journal.length().toInt()
            FileWorkspaceRepository(directory).update { it.withRoutes(last = "after") }
            val whole = journal.readBytes()
            for (cut in start until whole.size) {
                journal.writeBytes(whole.copyOf(cut))
                val fresh = FileWorkspaceRepository(directory)
                assertSameOnDisk(before, fresh.load())
                fresh.update { it.withRoutes(base = "next") }
                assertEquals("next", FileWorkspaceRepository(directory).load().baseRoute)
            }
            assertTrue(File(directory, "workspace.tail").exists())
        }

    @Test fun flippedBitInTheLastRecordIsNotApplied() =
        runBlocking {
            val directory = temporary.newFolder()
            val journal = File(directory, "workspace.log")
            val before = FileWorkspaceRepository(directory).update { fullWorkspace() }
            val start = journal.length().toInt()
            FileWorkspaceRepository(directory).update { it.withRoutes(last = "after") }
            val whole = journal.readBytes()
            for (index in start until whole.size) {
                val flipped = whole.copyOf()
                flipped[index] = (flipped[index].toInt() xor 1).toByte()
                journal.writeBytes(flipped)
                assertSameOnDisk(before, FileWorkspaceRepository(directory).load())
            }
        }

    @Test fun legacySnapshotIsReadAsIsAndTheFirstChangeDoesNotRewriteIt() =
        runBlocking {
            val directory = temporary.newFolder()
            val snapshot = File(directory, "workspace.json")
            snapshot.writeText(encodeWorkspace(fullWorkspace()))
            val original = snapshot.readBytes()
            val repository = FileWorkspaceRepository(directory)
            assertSameOnDisk(fullWorkspace(), repository.load())
            repository.update { it.withRoutes(last = "legacy-change") }
            assertArrayEquals(original, snapshot.readBytes())
            assertEquals("legacy-change", FileWorkspaceRepository(directory).load().lastRoute)
        }

    @Test fun journalOfAnotherSnapshotIsSetAsideAfterADowngrade() =
        runBlocking {
            val directory = temporary.newFolder()
            val repository = FileWorkspaceRepository(directory)
            repository.update { fullWorkspace() }
            repository.update { it.withRoutes(last = "journal-only") }
            // An older build reads only workspace.json and rewrites it whole.
            val older = fullWorkspace().copy(tabs = emptyList()).withRoutes(last = "older-build")
            File(directory, "workspace.json").writeText(encodeWorkspace(older))
            assertSameOnDisk(older, repository.load())
            assertTrue(File(directory, "workspace.log.stale").exists())
            FileWorkspaceRepository(directory).update { it.withRoutes(base = "after-downgrade") }
            val reloaded = FileWorkspaceRepository(directory).load()
            assertEquals("after-downgrade", reloaded.baseRoute)
            assertEquals("older-build", reloaded.lastRoute)
            assertTrue(reloaded.tabs.isEmpty())
        }

    @Test fun interruptedCompactionDoesNotApplyTheOldJournalTwice() =
        runBlocking {
            val directory = temporary.newFolder()
            val repository = FileWorkspaceRepository(directory)
            repository.update { fullWorkspace() }
            val current = repository.update { it.copy(tabs = it.tabs.drop(1)) }
            // Compaction wrote the new snapshot and stopped before it replaced the journal.
            File(directory, "workspace.json").writeText(encodeWorkspace(current))
            val loaded = FileWorkspaceRepository(directory).load()
            assertSameOnDisk(current, loaded)
            assertEquals(1, loaded.tabs.size)
        }

    @Test fun staleInstanceCatchesUpAfterAnotherOneCompacted() =
        runBlocking {
            val directory = temporary.newFolder()
            val limits = WorkspaceLimits(journalBytes = 1)
            val first = FileWorkspaceRepository(directory, limits)
            val second = FileWorkspaceRepository(directory, limits)
            first.update { fullWorkspace() }
            assertSameOnDisk(fullWorkspace(), second.load())
            repeat(5) { index -> first.update { it.withRoutes(last = "first-$index") } }
            val merged = second.update { it.withRoutes(base = "second") }
            assertEquals("first-4", merged.lastRoute)
            assertTrue(File(directory, "workspace.json").exists())
            assertSameOnDisk(merged, FileWorkspaceRepository(directory).load())
        }

    @Test fun growthPastTheLimitIsRejectedWhileShrinkingStillWorks() =
        runBlocking {
            val directory = temporary.newFolder()
            val copies = (1..3).map { journalCopy(journalThread(it * 10L), 40, it.toLong()) }
            val tab = OpenThread(journalThread(1), "tab")
            val roomy = FileWorkspaceRepository(directory, WorkspaceLimits(journalBytes = 1L shl 20))
            val full = roomy.update { it.copy(copies = copies, tabs = listOf(tab)) }
            val limit = encodeWorkspace(full).toByteArray().size - 1_000
            val strict = FileWorkspaceRepository(directory, WorkspaceLimits(journalBytes = 1, workspaceBytes = limit))
            strict.update { it.copy(tabs = emptyList()) }
            assertTrue(FileWorkspaceRepository(directory).load().tabs.isEmpty())
            try {
                strict.update { it.withRoutes(last = "growing") }
                fail("Expected IOException")
            } catch (_: IOException) {
                assertNull(FileWorkspaceRepository(directory).load().lastRoute)
            }
            strict.update { it.copy(copies = it.copies.drop(1)) }
            assertTrue(File(directory, "workspace.json").length() <= limit)
            assertEquals(2, FileWorkspaceRepository(directory).load().copies.size)
        }

    @Test fun busyDirectoryLockIsWaitedOutInsteadOfLosingTheChange() =
        runBlocking {
            val directory = temporary.newFolder()
            val held = CompletableDeferred<Unit>()
            val holder =
                launch(Dispatchers.IO) {
                    withDraftDirectoryLock(directory) {
                        held.complete(Unit)
                        delay(HOLD_MILLIS)
                    }
                }
            held.await()
            val saved = FileWorkspaceRepository(directory).update { it.withRoutes(last = "after-wait") }
            holder.join()
            assertEquals("after-wait", saved.lastRoute)
            assertEquals("after-wait", FileWorkspaceRepository(directory).load().lastRoute)
        }
}

// Longer than one 2-second attempt to take the directory lock.
private const val HOLD_MILLIS = 2_600L
