package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TombstoneTextTest {
    private fun varint(value: Long): ByteArray {
        val out = ArrayList<Byte>()
        var rest = value
        while (rest >= 0x80) {
            out.add(((rest and 0x7F) or 0x80).toByte())
            rest = rest ushr 7
        }
        out.add(rest.toByte())
        return out.toByteArray()
    }

    private fun number(
        field: Int,
        value: Long,
    ) = varint(field.toLong() shl 3) + varint(value)

    private fun bytes(
        field: Int,
        value: ByteArray,
    ): ByteArray {
        val head = varint((field.toLong() shl 3) or 2) + varint(value.size.toLong())
        return head + value
    }

    private fun text(
        field: Int,
        value: String,
    ) = bytes(field, value.toByteArray())

    private val apk = "/data/app/~~x==/com.solthariel.pawchan-y==/lib/arm64/libmpv.so"

    private fun tombstone(thread: Long = 7L): ByteArray {
        val frame = number(1, 0x4a1b4L) + text(4, "mpv_render") + number(5, 52L) + text(6, apk)
        val crashed = text(2, "mpv") + bytes(4, frame)
        val signal = number(1, 11L) + text(2, "SIGSEGV") + text(4, "SEGV_MAPERR") + number(8, 1L) + number(9, 0L)
        return number(6, thread) + bytes(10, signal) + text(14, "abort at https://2ch.hk/b/res/12345.html") +
            bytes(16, number(1, 7L) + bytes(2, crashed))
    }

    @Test fun theCrashedThreadBecomesTextWithAMaskedStack() {
        val text = tombstoneText(tombstone())!!
        assertTrue("Signal: SIGSEGV (SEGV_MAPERR), fault address 0x0" in text)
        assertTrue("Abort: abort at https://2ch.hk/…" in text)
        assertTrue("Thread: mpv (tid 7)" in text)
        assertTrue("#00 pc 000000000004a1b4  <apk>/lib/arm64/libmpv.so (mpv_render+52)" in text)
    }

    @Test fun aTombstoneWithoutTheCrashedThreadOrWithDamageGivesNull() {
        assertNull(tombstoneText(tombstone(thread = 99L)))
        val whole = tombstone()
        assertNull(tombstoneText(whole.copyOf(whole.size - 3)))
        assertNull(tombstoneText(byteArrayOf(-1, -1)))
        assertEquals(null, parseProto(byteArrayOf(0x0B)))
    }
}
