package com.solthariel.pawchan.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListSelectionTest {
    @Test fun tappingARowSelectsItAndTheSecondTapReleasesIt() {
        val state = ListSelectionState<String>()
        state.toggle("a")
        assertFalse(state.active)
        state.start()
        state.toggle("a")
        state.toggle("b")
        state.toggle("a")
        assertEquals(setOf("b"), ListPicking(state, listOf("a", "b", "c")).picked)
    }

    @Test fun selectAllTakesTheShownRowsAndTheSecondPressClearsThem() {
        val state = ListSelectionState<String>()
        val shown = listOf("a", "b")
        state.start()
        state.selectAll(shown)
        assertEquals(setOf("a", "b"), ListPicking(state, shown).picked)
        state.selectAll(shown)
        assertEquals(emptySet<String>(), ListPicking(state, shown).picked)
        state.selectAll(emptyList())
        assertTrue(state.active)
    }

    @Test fun rowsThatLeftTheListAreNeitherCountedNorDeleted() {
        val state = ListSelectionState<String>()
        state.start()
        state.toggle("a")
        state.toggle("gone")
        val picking = ListPicking(state, listOf("a", "b"))
        assertEquals(setOf("a"), picking.picked)
        assertEquals(setOf("a"), picking.picker?.keys)
    }

    @Test fun stoppingLeavesTheModeAndDropsThePendingQuestion() {
        val state = ListSelectionState<String>()
        assertNull(ListPicking(state, listOf("a")).picker)
        state.start()
        state.toggle("a")
        state.askDelete()
        assertTrue(state.confirming)
        state.stop()
        assertFalse(state.active)
        assertFalse(state.confirming)
        assertEquals(emptySet<String>(), ListPicking(state, listOf("a")).picked)
    }
}
