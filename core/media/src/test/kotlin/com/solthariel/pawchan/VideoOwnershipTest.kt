package com.solthariel.pawchan

import com.solthariel.pawchan.media.video.VideoSoundMemory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoOwnershipTest {
    @Test fun soundStateIsIsolatedBetweenApplicationOwners() {
        val first = VideoSoundMemory()
        val second = VideoSoundMemory()
        val original = first.muted
        try {
            first.muted = true
            second.muted = false
            assertTrue(first.muted)
            assertFalse(second.muted)
        } finally {
            first.muted = original
        }
    }
}
