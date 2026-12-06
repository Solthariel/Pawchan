package com.solthariel.pawchan

import com.solthariel.pawchan.archive.ArchiveController
import com.solthariel.pawchan.archive.ArchiveServices
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import com.solthariel.pawchan.navigation.defaultBoardAddress
import com.solthariel.pawchan.workspace.WorkspaceController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveControllerTest {
    private val address = ThreadAddress(defaultBoardAddress(), requireNotNull(ThreadId.parse(42)))
    private val snapshot = ThreadSnapshot(address, "Тред", ThreadFlags(false, false, false), emptyList())
    private val storage = MemoryWorkspace()
    private var enqueued = 0

    @Test fun saveWithoutALoadedThreadReportsTheFailureAndReleasesTheBusyFlag() =
        runTest {
            val controller = controller()
            controller.save(address, media = false)
            runCurrent()
            assertEquals("Нет загруженного треда", controller.notice.value)
            assertFalse(controller.busy.value)
            assertNull(controller.saved.value)
            assertTrue(storage.value.copies.isEmpty())
        }

    @Test fun saveKeepsTheLoadedThreadAndRemoveDeletesItAgain() =
        runTest {
            val controller = controller()
            workspace.observe(snapshot)
            runCurrent()
            controller.save(address, media = false)
            runCurrent()
            val storedCopy = storage.value.copies.single()
            assertEquals(snapshot, storedCopy.snapshot)
            assertEquals("Копия сохранена", controller.notice.value)
            assertEquals(address, controller.saved.value)
            assertEquals(0, enqueued)
            controller.consumeSaved()
            assertNull(controller.saved.value)
            controller.remove(setOf(address))
            runCurrent()
            assertTrue(storage.value.copies.isEmpty())
            assertEquals("Локальная копия удалена", controller.notice.value)
            assertEquals(1, enqueued)
            controller.consumeNotice()
            assertNull(controller.notice.value)
        }

    @Test fun saveWithMediaQueuesTheFiles() =
        runTest {
            val controller = controller()
            workspace.observe(snapshot)
            runCurrent()
            controller.save(address, media = true)
            runCurrent()
            val mediaCopy = storage.value.copies.single()
            assertTrue(mediaCopy.archive.includeMedia)
            assertEquals("Копия сохранена, файлы в очереди", controller.notice.value)
            assertEquals(1, enqueued)
        }

    @Test fun clearAllAndUpdateAllWorkWithoutCopies() =
        runTest {
            val controller = controller()
            controller.updateAll()
            runCurrent()
            assertEquals("Копии обновлены", controller.notice.value)
            assertEquals(0, enqueued)
            controller.clearAll()
            runCurrent()
            assertEquals("Сохранённые копии удалены", controller.notice.value)
            assertEquals(1, enqueued)
        }

    @Test fun zipOfAMissingCopyFailsWithAReadableMessage() =
        runTest {
            val controller = controller()
            try {
                controller.writeZip(address, ByteArrayOutputStream())
                fail("expected IOException")
            } catch (failure: IOException) {
                assertEquals("Сохранённая копия не найдена", failure.message)
            }
        }

    private lateinit var workspace: WorkspaceController

    private fun TestScope.controller(): ArchiveController {
        workspace = WorkspaceController(backgroundScope, storage)
        runCurrent()
        val services =
            ArchiveServices(
                Files.createTempDirectory("archive-controller").toFile(),
                storage,
                OkHttpClient(),
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
                        DomainOutcome.Failure(DomainFailure.NotFound)
                },
            )
        return ArchiveController(backgroundScope, workspace, services) { enqueued++ }
    }

    private class MemoryWorkspace : WorkspaceRepository {
        var value = WorkspaceState()

        override suspend fun load(): WorkspaceState = value

        override suspend fun update(transform: (WorkspaceState) -> WorkspaceState): WorkspaceState {
            value = transform(value)
            return value
        }
    }
}
