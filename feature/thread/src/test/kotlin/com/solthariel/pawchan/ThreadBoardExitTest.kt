package com.solthariel.pawchan

import com.solthariel.pawchan.thread.ThreadActions
import com.solthariel.pawchan.thread.withBoardExit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ThreadBoardExitTest {
    @Test
    fun toolbarArrowLeadsToTheBoardWhileSystemBackKeepsTheRoute() {
        val calls = mutableListOf<String>()
        val actions = ThreadActions({ calls += "route" }, {}, {}, {})
        actions.withBoardExit { calls += "board" }.onBack()
        actions.onBack()
        assertEquals(listOf("board", "route"), calls)
    }

    @Test
    fun withoutABoardExitTheArrowStaysTheSystemBack() {
        val actions = ThreadActions({}, {}, {}, {})
        assertSame(actions, actions.withBoardExit(null))
    }
}
