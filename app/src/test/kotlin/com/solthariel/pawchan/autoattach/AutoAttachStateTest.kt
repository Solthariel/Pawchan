package com.solthariel.pawchan.autoattach

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoAttachStateTest {
    @Test
    fun theStateSurvivesAWriteAndARead() {
        val state =
            AutoAttachState(
                packs = setOf("a", "b"),
                order = AutoAttachOrder.SHUFFLE,
                end = AutoAttachEnd.STOP,
                boards = mapOf("2ch/b" to setOf("c")),
                threads = mapOf("2ch/b/1" to 5L),
                cursors = mapOf("a|b" to AutoCursor("x.png", 7L, setOf("a/x.png"), "a")),
                hideFromGallery = false,
            )
        assertEquals(state, decodeAutoAttach(encodeAutoAttach(state)))
    }

    @Test
    fun anOldFileWithOneFolderBecomesOnePack() {
        val old =
            """{"folder":"fox","order":"BY_NAME","end":"RESTART","boards":{"2ch/b":"cats"},""" +
                """"threads":{},"cursors":{"fox":{"name":"1.png","modified":3,"used":[]}}}"""
        val state = decodeAutoAttach(old)
        assertEquals(setOf("fox"), state.packs)
        assertEquals(mapOf("2ch/b" to setOf("cats")), state.boards)
        assertEquals("1.png", state.cursors["fox"]?.lastName)
        assertTrue(state.hideFromGallery)
    }

    @Test
    fun garbageReadsAsAnEmptyState() {
        assertEquals(AutoAttachState(), decodeAutoAttach("not json"))
    }

    @Test
    fun enablingAThreadWithoutPacksAsksForPacks() {
        val board = BoardAddress(requireNotNull(SiteId.parse("2ch")), requireNotNull(BoardId.parse("b")))
        val address = ThreadAddress(board, requireNotNull(ThreadId.parse(1L)))
        assertTrue(AutoAttachState().enablingWithoutPacks(address))
        assertFalse(AutoAttachState(packs = setOf("fox")).enablingWithoutPacks(address))
        val enabled = AutoAttachState().withThread(address, true, 0L)
        assertFalse(enabled.enablingWithoutPacks(address))
    }

    private fun thread(number: Long): ThreadAddress {
        val board = BoardAddress(requireNotNull(SiteId.parse("2ch")), requireNotNull(BoardId.parse("b")))
        return ThreadAddress(board, requireNotNull(ThreadId.parse(number)))
    }

    @Test
    fun everyThreadHasItsOwnQueue() {
        // Пост в одном треде не двигает очередь другого треда с тем же паком.
        val packs = setOf("fox")
        val sent = AutoPick(AutoFile("01-dance.png", 1L, "fox"), AutoCursor("01-dance.png", 1L, lastPack = "fox"))
        val state = AutoAttachState(packs = packs).withSent(thread(1), sent, cursorKey(thread(1), packs), 5L)
        assertEquals("01-dance.png", state.cursors[cursorKey(thread(1), packs)]?.lastName)
        assertEquals(null, state.cursors[cursorKey(thread(2), packs)])
        assertFalse(cursorKey(thread(1), packs) == cursorKey(thread(1), setOf("fox", "cats")))
    }

    @Test
    fun aForgottenThreadTakesItsQueueAlong() {
        val packs = setOf("fox")
        val cursor = AutoCursor("01-dance.png", 1L)
        val start =
            AutoAttachState(
                packs = packs,
                threads = mapOf(threadKey(thread(1)) to 0L, threadKey(thread(2)) to 0L),
                cursors =
                    mapOf(
                        cursorKey(thread(1), packs) to cursor,
                        cursorKey(thread(2), packs) to cursor,
                        "fox" to cursor,
                    ),
            )
        val off = start.withThread(thread(1), false, 1L)
        assertEquals(setOf(cursorKey(thread(2), packs)), off.cursors.keys)
    }
}
