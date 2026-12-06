package com.solthariel.pawchan.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class BackupZipGuardTest {
    @Test fun aWellFormedDirectoryReturnsTheEntryCount() {
        assertEquals(3, validateZipDirectory(zip(entries = 3)))
        assertEquals(1, validateZipDirectory(zip(entries = 1)))
        val most = BackupSection.entries.size + 1
        assertEquals(most, validateZipDirectory(zip(entries = most)))
    }

    @Test fun tooShortOrWrongSignatureIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { validateZipDirectory(ByteArray(10)) }
        assertRejected(EndRecord(entries = 3, signature = 1))
    }

    @Test fun anEmptyOrOversizedEntryCountIsRejected() {
        assertRejected(EndRecord(entries = 0))
        val tooMany = BackupSection.entries.size + 2
        assertRejected(EndRecord(entries = tooMany))
    }

    @Test fun entryCountsThatDisagreeAreRejected() {
        assertRejected(EndRecord(entries = 3, onDisk = 2))
    }

    @Test fun multiDiskAndCommentedArchivesAreRejected() {
        assertRejected(EndRecord(entries = 3, disk = 1))
        assertRejected(EndRecord(entries = 3, comment = 4))
    }

    @Test fun aDirectoryThatDoesNotEndWhereTheRecordStartsIsRejected() {
        assertRejected(EndRecord(entries = 3, claimedBytes = 50))
        assertRejected(EndRecord(entries = 3, offset = 10))
    }

    private fun assertRejected(record: EndRecord) {
        assertThrows(IllegalArgumentException::class.java) { validateZipDirectory(zip(record)) }
    }

    private fun zip(entries: Int): ByteArray = zip(EndRecord(entries))

    private fun zip(record: EndRecord): ByteArray {
        val end = ByteBuffer.allocate(END_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        end.putInt(record.signature)
        end.putShort(record.disk.toShort())
        end.putShort(0)
        end.putShort(record.onDisk.toShort())
        end.putShort(record.entries.toShort())
        end.putInt(record.claimedBytes)
        end.putInt(record.offset)
        end.putShort(record.comment.toShort())
        return ByteArray(OFFSET + DIRECTORY_BYTES) + end.array()
    }

    /** The end-of-directory record; every field is well formed unless a test changes it. */
    private data class EndRecord(
        val entries: Int,
        val onDisk: Int = entries,
        val signature: Int = SIGNATURE,
        val disk: Int = 0,
        val comment: Int = 0,
        val claimedBytes: Int = DIRECTORY_BYTES,
        val offset: Int = OFFSET,
    )

    private companion object {
        const val SIGNATURE = 0x06054b50
        const val END_BYTES = 22
        const val OFFSET = 30
        const val DIRECTORY_BYTES = 40
    }
}
