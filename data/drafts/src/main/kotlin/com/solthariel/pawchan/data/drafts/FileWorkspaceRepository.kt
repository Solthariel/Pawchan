package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.data.maintenance.MaintenanceGate
import com.solthariel.pawchan.domain.workspace.WorkspaceRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Снимок workspace.json и журнал изменений рядом с ним (см. [WorkspaceJournal]). Экземпляры в одном и в разных
 * процессах работают под общим замком каталога и догоняют чужие записи перед своей; занятый замок ждут,
 * а не теряют изменение.
 */
class FileWorkspaceRepository internal constructor(
    private val directory: File,
    limits: WorkspaceLimits,
) : WorkspaceRepository {
    constructor(directory: File) : this(directory, WorkspaceLimits())

    private val gate = MaintenanceGate(File(directory.parentFile, "backup-maintenance"))
    private val journal = WorkspaceJournal(directory, limits)
    private val mutex = Mutex()

    override suspend fun load(): WorkspaceState = locked { journal.current() }

    override suspend fun update(transform: (WorkspaceState) -> WorkspaceState): WorkspaceState =
        locked {
            journal.update(transform)
        }

    private suspend fun <T> locked(block: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            gate.access { mutex.withLock { retryWhenBusy { withDraftDirectoryLock(directory, block) } } }
        }
}

/** Замок каталога держат дольше одной попытки: ждём ещё, а не отдаём ошибку и не теряем изменение. */
internal suspend fun <T> retryWhenBusy(block: suspend () -> T): T {
    repeat(BUSY_ROUNDS - 1) {
        try {
            return block()
        } catch (_: DraftLockBusyException) {
            delay(BUSY_PAUSE_MILLIS)
        }
    }
    return block()
}

private const val BUSY_ROUNDS = 8
private const val BUSY_PAUSE_MILLIS = 500L
