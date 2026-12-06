package com.solthariel.pawchan

import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.thread.threadBottomInset
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadBottomInsetTest {
    @Test fun withoutTheKeyboardTheListEndsAboveTheBottomBar() {
        assertEquals(88.dp, threadBottomInset(bottomBar = 80.dp, keyboard = 0.dp))
    }

    @Test fun anOpenKeyboardLetsTheLastPostScrollAboveIt() {
        // Search keeps the keyboard up: the last post used to stay hidden under it.
        assertEquals(328.dp, threadBottomInset(bottomBar = 80.dp, keyboard = 320.dp))
    }
}
