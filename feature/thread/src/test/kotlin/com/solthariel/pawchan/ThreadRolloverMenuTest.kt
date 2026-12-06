package com.solthariel.pawchan

import com.solthariel.pawchan.thread.ThreadRolloverAction
import com.solthariel.pawchan.thread.showsRolloverItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadRolloverMenuTest {
    @Test fun itemIsShownOnlyWhenTheBoardAndTheGlobalSettingAllowIt() {
        assertTrue(showsRolloverItem(true, ThreadRolloverAction(available = true)))
        assertFalse(showsRolloverItem(true, ThreadRolloverAction(available = false)))
        assertFalse(showsRolloverItem(false, ThreadRolloverAction(available = true)))
    }

    @Test fun anEnabledThreadStillHidesTheItemWhenTheGlobalSettingIsOff() {
        assertFalse(showsRolloverItem(true, ThreadRolloverAction(enabled = true, available = false)))
    }
}
