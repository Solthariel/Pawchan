package com.solthariel.pawchan.autoattach

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoAttachPackListTest {
    private val board = BoardAddress(requireNotNull(SiteId.parse("2ch")), requireNotNull(BoardId.parse("b")))
    private val address = ThreadAddress(board, requireNotNull(ThreadId.parse(1L)))
    private val global = AutoAttachState(packs = setOf("fox"))

    @Test
    fun theSettingsWindowEditsTheSharedSet() {
        val next = global.withChosenPacks(null, global.chosenPacks(null).toggled("cats"))
        assertEquals(setOf("fox", "cats"), next.packs)
        assertTrue(next.boards.isEmpty())
    }

    @Test
    fun aBoardStartsFromTheSharedSetAndTheFirstTapMakesItsOwn() {
        assertEquals(setOf("fox"), global.chosenPacks(address))
        val next = global.withChosenPacks(address, global.chosenPacks(address).toggled("cats"))
        assertEquals(setOf("fox"), next.packs)
        assertEquals(setOf("fox", "cats"), next.boards[boardKey(address)])
        assertEquals(setOf("fox", "cats"), next.chosenPacks(address))
    }

    @Test
    fun sameAsSettingsDropsTheBoardSet() {
        val own = global.withBoardPacks(address, setOf("cats"))
        assertNull(own.withBoardPacks(address, null).boards[boardKey(address)])
    }

    @Test
    fun searchIgnoresCaseAndSpacesAndAnEmptyQueryShowsAll() {
        val names = listOf("Fox stickers", "cats", "dogs")
        assertEquals(names, packsMatching(names, "  "))
        assertEquals(listOf("Fox stickers"), packsMatching(names, " fox "))
        assertEquals(emptyList<String>(), packsMatching(names, "owl"))
    }

    @Test
    fun selectAllAndClearAllTouchOnlyTheFoundPacks() {
        val chosen = setOf("hidden", "cats")
        val found = listOf("cats", "dogs")
        assertFalse(allChosen(found, chosen))
        assertEquals(setOf("hidden", "cats", "dogs"), chosen.withAll(found, true))
        assertTrue(allChosen(found, chosen.withAll(found, true)))
        assertEquals(setOf("hidden"), chosen.withAll(found, false))
        assertFalse(allChosen(emptyList(), chosen))
    }
}
