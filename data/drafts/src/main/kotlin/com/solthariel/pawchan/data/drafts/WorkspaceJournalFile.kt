package com.solthariel.pawchan.data.drafts

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.zip.CRC32

/** Запись журнала на диске: длина, CRC32 и JSON. */
internal fun frameJournalRecord(body: ByteArray): ByteArray =
    ByteBuffer
        .allocate(HEADER_BYTES + body.size)
        .putInt(body.size)
        .putInt(checksum(body, 0, body.size))
        .put(body)
        .array()

/** Целые записи журнала с позиции чтения; [damaged] значит, что за [end] лежит оборванный или испорченный хвост. */
internal class JournalRead(
    val records: List<JsonObject>,
    val end: Long,
    val damaged: Boolean,
)

internal fun readJournal(
    file: File,
    start: Long,
    limit: Long,
): JournalRead {
    if (file.length() - start > limit) throw IOException("Workspace journal exceeds safety limit")
    val bytes = readFrom(file, start, limit)
    val records = ArrayList<JsonObject>()
    var position = 0
    var entry = entryAt(bytes, position)
    while (entry != null) {
        records += entry.record
        position = entry.next
        entry = entryAt(bytes, position)
    }
    return JournalRead(records, start + position, position < bytes.size)
}

/** Первая запись журнала как есть: по ней видно, что журнал заменили после сжатия. */
internal fun readJournalHeader(file: File): ByteArray? {
    val prefix = readFrom(file, 0, HEADER_BYTES.toLong())
    if (prefix.size < HEADER_BYTES) return null
    val declared = ByteBuffer.wrap(prefix).int
    val length = declared.toLong().coerceIn(0L, HEADER_LIMIT)
    val bytes = readFrom(file, 0, HEADER_BYTES + length)
    return entryAt(bytes, 0)?.let { bytes.copyOf(it.next) }
}

/** Дописывает запись и сбрасывает её на диск; при сбое обрезает журнал обратно, чтобы не оставить мусор. */
internal fun appendJournal(
    file: File,
    record: ByteArray,
    end: Long,
): Long {
    try {
        FileOutputStream(file, true).use { output ->
            output.write(record)
            output.fd.sync()
        }
    } catch (failure: IOException) {
        truncateJournal(file, end)
        throw failure
    }
    return end + record.size
}

/** Убирает хвост за [end], сохранив его рядом в [aside]: целые записи до него остаются. */
internal fun cutJournalTail(
    file: File,
    end: Long,
    aside: File,
) {
    aside.writeBytes(readFrom(file, end, file.length()))
    truncateJournal(file, end)
}

private class JournalEntry(
    val record: JsonObject,
    val next: Int,
)

private fun entryAt(
    bytes: ByteArray,
    position: Int,
): JournalEntry? {
    if (bytes.size - position < HEADER_BYTES) return null
    val header = ByteBuffer.wrap(bytes, position, HEADER_BYTES)
    val length = header.int
    val expected = header.int
    val body = position + HEADER_BYTES
    val whole = length >= 0 && length <= bytes.size - body && checksum(bytes, body, length) == expected
    return if (whole) parseRecord(bytes, body, length)?.let { JournalEntry(it, body + length) } else null
}

private fun parseRecord(
    bytes: ByteArray,
    offset: Int,
    length: Int,
): JsonObject? =
    try {
        Json.parseToJsonElement(String(bytes, offset, length, Charsets.UTF_8)).jsonObject
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

private fun readFrom(
    file: File,
    start: Long,
    limit: Long,
): ByteArray {
    if (!file.exists()) return ByteArray(0)
    return RandomAccessFile(file, "r").use { input ->
        val available = (input.length() - start).coerceIn(0L, limit)
        if (available > Int.MAX_VALUE) throw IOException("Workspace journal exceeds safety limit")
        ByteArray(available.toInt()).also { bytes ->
            input.seek(start)
            input.readFully(bytes)
        }
    }
}

private fun truncateJournal(
    file: File,
    end: Long,
) {
    RandomAccessFile(file, "rw").use { output ->
        output.setLength(end)
        output.fd.sync()
    }
}

private fun checksum(
    bytes: ByteArray,
    offset: Int,
    length: Int,
): Int {
    val crc = CRC32()
    crc.update(bytes, offset, length)
    return crc.value.toInt()
}

private const val HEADER_BYTES = 8
private const val HEADER_LIMIT = 64L * 1024
