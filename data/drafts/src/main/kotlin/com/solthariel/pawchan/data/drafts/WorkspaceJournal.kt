package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.util.zip.CRC32
import kotlin.random.Random

/**
 * [journalBytes]: с какого размера журнал сжимается в снимок (не меньше четверти снимка); [workspaceBytes]:
 * больше какого размера снимок не растёт. Тесты уменьшают оба, чтобы сжатие и предел срабатывали на малых данных.
 */
internal class WorkspaceLimits(
    val journalBytes: Long = MIN_JOURNAL_BYTES,
    val workspaceBytes: Int = MAX_WORKSPACE_BYTES,
)

/**
 * workspace.json остаётся тем же снимком, что и раньше, а каждое изменение дописывается в workspace.log
 * одной записью с контрольной суммой и сбросом на диск. Первая запись журнала привязывает его к снимку:
 * журнал от другого снимка (после сжатия или отката на старую версию) не применяется. Снимок целиком
 * переписывается только при сжатии, когда журнал дорастает до четверти снимка. Вызывать под замком каталога:
 * перед каждым действием экземпляр догоняет то, что дописали другие экземпляры.
 */
internal class WorkspaceJournal(
    directory: File,
    private val limits: WorkspaceLimits,
) {
    private val snapshot = File(directory, "workspace.json")
    private val journal = File(directory, "workspace.log")
    private val stale = File(directory, "workspace.log.stale")
    private val tail = File(directory, "workspace.tail")
    private var state = WorkspaceState()
    private var header: ByteArray? = null
    private var end = 0L
    private var snapshotBytes = 0L
    private var mark: SnapshotMark? = null

    suspend fun current(): WorkspaceState {
        sync()
        return state
    }

    suspend fun update(transform: (WorkspaceState) -> WorkspaceState): WorkspaceState {
        sync()
        val old = state
        val new = transform(old)
        if (new != old) persist(old, new)
        return state
    }

    private suspend fun persist(
        old: WorkspaceState,
        new: WorkspaceState,
    ) {
        val record = journalRecord(old, new)
        if (record.isNotEmpty()) {
            val framed = frameJournalRecord(record.toString().toByteArray())
            val threshold = maxOf(limits.journalBytes, snapshotBytes / COMPACTION_SHARE)
            if (end + framed.size > threshold) {
                compact(old, new, framed)
            } else {
                end = appendJournal(journal, framed, end)
            }
        }
        state = new
    }

    private suspend fun sync() {
        val known = header
        when {
            known == null || snapshotMark(snapshot) != mark -> reload()
            journal.length() < end || !known.contentEquals(readJournalHeader(journal)) -> reload()
            journal.length() > end -> catchUp()
        }
    }

    private suspend fun catchUp() {
        val read = readJournal(journal, end, SAFETY_BYTES)
        if (read.damaged) {
            reload()
        } else {
            state = replayJournal(state, read.records)
            end = read.end
        }
    }

    private suspend fun reload() {
        header = null
        val loaded = readWorkspaceSnapshot(snapshot)
        val read = readJournal(journal, 0, SAFETY_BYTES)
        val bound = read.records.firstOrNull()?.get(SNAPSHOT_KEY) == JsonPrimitive(loaded.identity)
        val restored = replayJournal(loaded.state, if (bound) read.records.drop(1) else emptyList())
        if (bound) {
            if (read.damaged) cutJournalTail(journal, read.end, tail)
            header = readJournalHeader(journal)
            end = read.end
        } else {
            if (journal.exists()) journal.renameTo(stale)
            startJournal(loaded.identity)
        }
        state = restored
        snapshotBytes = loaded.bytes
        mark = snapshotMark(snapshot)
    }

    private suspend fun compact(
        old: WorkspaceState,
        new: WorkspaceState,
        framed: ByteArray,
    ) {
        val bytes = encodeWorkspace(new).toByteArray()
        when {
            bytes.size <= limits.workspaceBytes -> replaceSnapshot(bytes)

            // Over the limit only a shrinking change is accepted, so unused copies can still be removed.
            encodeWorkspace(old).toByteArray().size > bytes.size -> end = appendJournal(journal, framed, end)

            else -> throw IOException("Workspace exceeds 64 MiB; remove unused copies")
        }
    }

    private suspend fun replaceSnapshot(bytes: ByteArray) {
        atomicWrite(snapshot, bytes)
        snapshotBytes = bytes.size.toLong()
        mark = snapshotMark(snapshot)
        startJournal(snapshotIdentity(bytes))
    }

    private suspend fun startJournal(identity: String) {
        val first =
            buildJsonObject {
                put(SNAPSHOT_KEY, identity)
                put(ID_KEY, Random.nextLong())
            }
        val framed = frameJournalRecord(first.toString().toByteArray())
        atomicWrite(journal, framed)
        header = framed
        end = framed.size.toLong()
    }
}

internal class SnapshotRead(
    val state: WorkspaceState,
    val identity: String,
    val bytes: Long,
)

internal fun readWorkspaceSnapshot(file: File): SnapshotRead {
    if (!file.exists()) return SnapshotRead(WorkspaceState(), snapshotIdentity(ByteArray(0)), 0)
    if (file.length() > SAFETY_BYTES) throw IOException("Workspace exceeds safety limit")
    val bytes = file.readBytes()
    val state =
        try {
            decodeWorkspace(String(bytes, Charsets.UTF_8))
        } catch (failure: IllegalArgumentException) {
            throw IOException("Saved workspace is damaged; original file was not overwritten", failure)
        }
    return SnapshotRead(state, snapshotIdentity(bytes), bytes.size.toLong())
}

/** Снимок, к которому привязан журнал: контрольная сумма и длина файла. */
internal fun snapshotIdentity(bytes: ByteArray): String {
    val crc = CRC32()
    crc.update(bytes, 0, bytes.size)
    return "${crc.value}:${bytes.size}"
}

internal fun replayJournal(
    base: WorkspaceState,
    records: List<JsonObject>,
): WorkspaceState =
    try {
        records.fold(base) { state, record -> state.withJournalRecord(record) }
    } catch (failure: IllegalArgumentException) {
        throw IOException("Saved workspace journal is damaged; files were not overwritten", failure)
    }

private data class SnapshotMark(
    val length: Long,
    val modified: Long,
)

private fun snapshotMark(file: File): SnapshotMark = SnapshotMark(file.length(), file.lastModified())

private const val SNAPSHOT_KEY = "snapshot"
private const val ID_KEY = "id"
private const val COMPACTION_SHARE = 4
private const val MIN_JOURNAL_BYTES = 1024L * 1024
private const val MAX_WORKSPACE_BYTES = 64 * 1024 * 1024

// Reading never trusts a larger file, whatever limits a test passes.
private const val SAFETY_BYTES = 64L * 1024 * 1024
