package com.solthariel.pawchan.autoattach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoAttachPickTest {
    private val files = listOf(AutoFile("b10.png", 30L), AutoFile("a.png", 20L), AutoFile("b2.png", 10L))

    private fun names(
        order: AutoAttachOrder,
        end: AutoAttachEnd = AutoAttachEnd.RESTART,
        count: Int = 4,
    ): List<String> {
        var cursor = AutoCursor()
        return List(count) {
            val pick = pickAutoFile(files, order, cursor, end) { 0 }
            cursor = pick?.after ?: cursor
            pick?.file?.name.orEmpty()
        }
    }

    @Test
    fun byDateGoesOldestFirstAndRestarts() {
        assertEquals(listOf("b2.png", "a.png", "b10.png", "b2.png"), names(AutoAttachOrder.BY_DATE))
    }

    @Test
    fun byNameSortsNumbersByValue() {
        assertEquals(listOf("a.png", "b2.png", "b10.png", "a.png"), names(AutoAttachOrder.BY_NAME))
    }

    @Test
    fun stopEndsAfterTheLastFile() {
        assertEquals(listOf("a.png", "b2.png", "b10.png", ""), names(AutoAttachOrder.BY_NAME, AutoAttachEnd.STOP))
    }

    @Test
    fun shuffleDoesNotRepeatWithinALap() {
        assertEquals(3, names(AutoAttachOrder.SHUFFLE, count = 3).toSet().size)
    }

    @Test
    fun emptyFolderGivesNothing() {
        assertNull(pickAutoFile(emptyList(), AutoAttachOrder.BY_DATE, AutoCursor(), AutoAttachEnd.RESTART) { 0 })
    }

    @Test
    fun codecKeepsStateAndSurvivesGarbage() {
        val state =
            AutoAttachState(
                packs = setOf("Мемы"),
                boards = mapOf("2ch/b" to setOf("Коты")),
                threads = mapOf("2ch/b/1" to 5L),
            )
        assertEquals(state, decodeAutoAttach(encodeAutoAttach(state)))
        assertEquals(AutoAttachState(), decodeAutoAttach("not json"))
    }
}
