package com.solthariel.pawchan

import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.domain.settings.VideoAutoplayPreferences
import com.solthariel.pawchan.media.viewerAutoPlay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Открытие нажатием и перелистывание слушаются разных настроек автозапуска. */
class ViewerAutoPlayTest {
    @Test
    fun bothWaysStartTheVideoByDefault() {
        assertTrue(viewerAutoPlay(MediaPreferences(), afterScroll = false))
        assertTrue(viewerAutoPlay(MediaPreferences(), afterScroll = true))
    }

    @Test
    fun aTappedVideoWaitsWhenAutostartOnOpenIsOff() {
        val preferences = MediaPreferences(autoplay = VideoAutoplayPreferences(onOpen = false))
        assertFalse(viewerAutoPlay(preferences, afterScroll = false))
        assertTrue(viewerAutoPlay(preferences, afterScroll = true))
    }

    @Test
    fun aFlippedVideoWaitsWhenAutostartOnFlipIsOff() {
        val preferences = MediaPreferences(autoplay = VideoAutoplayPreferences(afterScroll = false))
        assertTrue(viewerAutoPlay(preferences, afterScroll = false))
        assertFalse(viewerAutoPlay(preferences, afterScroll = true))
    }
}
