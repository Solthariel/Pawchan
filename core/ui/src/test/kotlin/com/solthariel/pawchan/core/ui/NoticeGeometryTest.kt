package com.solthariel.pawchan.core.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeGeometryTest {
    @Test fun confirmationStandsWhereTheSystemOneDoesWhenNothingIsUnderIt() {
        assertEquals(64.dp, noticeScreenOffset(0.dp))
    }

    @Test fun confirmationStandsEightDpAboveTheAppBarAndSystemNavigationWhenTheyAreHigher() {
        assertEquals(64.dp, noticeScreenOffset(56.dp))
        assertEquals(76.dp, noticeScreenOffset(68.dp))
        assertEquals(88.dp, noticeScreenOffset(80.dp))
    }

    @Test fun hostPaddingDoesNotCountTheSystemNavigationTwice() {
        val offset = noticeScreenOffset(80.dp)
        assertEquals(offset, noticeHostBottom(offset, 24.dp) + 24.dp)
        assertEquals(0.dp, noticeHostBottom(10.dp, 24.dp))
    }

    @Test fun sizesAreWholeEvenNumbers() {
        listOf(SYSTEM_NOTICE_OFFSET, NOTICE_BAR_GAP, NOTICE_PILL_HEIGHT).forEach {
            assertEquals(it.toString(), 0f, it.value % 2f, 0f)
        }
        assertEquals(44f, NOTICE_PILL_HEIGHT.value, 0f)
    }

    @Test fun androidShowsItsOwnConfirmationFromVersion13() {
        assertTrue(appConfirmsCopy(30))
        assertTrue(appConfirmsCopy(32))
        assertFalse(appConfirmsCopy(33))
        assertFalse(appConfirmsCopy(35))
    }
}
