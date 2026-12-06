package com.solthariel.pawchan.ffmpeg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets.ISO_8859_1

class Mp4BoxTest {
    @Test fun siblingBoxesAreListedWithTheirPayloadRanges() {
        val data = box("free", ByteArray(4)) + box("trak", ByteArray(0))
        val boxes = ByteBuffer.wrap(data).boxes(0, data.size)
        assertEquals(listOf(Mp4Box("free", 8, 12), Mp4Box("trak", 20, 20)), boxes)
    }

    @Test fun aZeroSizeBoxRunsToTheEnd() {
        val data = header(0, "mdat", 12)
        assertEquals(listOf(Mp4Box("mdat", 8, 12)), ByteBuffer.wrap(data).boxes(0, data.size))
    }

    @Test fun anExtendedSizeUsesTheSixteenByteHeader() {
        val buffer = ByteBuffer.allocate(20)
        buffer.putInt(1)
        buffer.put("mdat".toByteArray(ISO_8859_1))
        buffer.putLong(20)
        val data = buffer.array()
        assertEquals(listOf(Mp4Box("mdat", 16, 20)), ByteBuffer.wrap(data).boxes(0, data.size))
    }

    @Test fun aBoxLargerThanWhatRemainsIsRejected() {
        val data = header(64, "moov")
        assertThrows(IllegalArgumentException::class.java) { ByteBuffer.wrap(data).boxes(0, data.size) }
    }

    @Test fun aTruncatedHeaderIsRejected() {
        val data = ByteArray(5)
        assertThrows(IllegalArgumentException::class.java) { ByteBuffer.wrap(data).boxes(0, data.size) }
    }

    @Test fun aBoxSmallerThanItsOwnHeaderIsRejected() {
        val data = header(4, "moov")
        assertThrows(IllegalArgumentException::class.java) { ByteBuffer.wrap(data).boxes(0, data.size) }
    }

    @Test fun moreChildrenThanTheLimitAreRejected() {
        val many = (1..129).fold(ByteArray(0)) { acc, _ -> acc + box("free", ByteArray(0)) }
        assertThrows(IllegalArgumentException::class.java) { ByteBuffer.wrap(many).boxes(0, many.size) }
    }

    private fun header(
        size: Int,
        type: String,
        total: Int = HEADER,
    ): ByteArray {
        val buffer = ByteBuffer.allocate(total)
        buffer.putInt(size)
        buffer.put(type.toByteArray(ISO_8859_1))
        return buffer.array()
    }

    private fun box(
        type: String,
        payload: ByteArray,
    ): ByteArray =
        ByteBuffer
            .allocate(HEADER + payload.size)
            .putInt(HEADER + payload.size)
            .put(type.toByteArray(ISO_8859_1))
            .put(payload)
            .array()

    private companion object {
        const val HEADER = 8
    }
}
