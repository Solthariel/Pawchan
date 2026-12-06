package com.solthariel.pawchan.media

import com.solthariel.pawchan.domain.settings.VideoPlaybackSpeed
import com.solthariel.pawchan.media.video.VideoSoundControls
import com.solthariel.pawchan.media.video.VideoSoundState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerVideoSpeedTest {
    @Test fun speedFollowsFlipsAndResetsForNewViewer() {
        val memory = ViewerVideoSpeed(VideoPlaybackSpeed.FAST)
        val first = Player()
        memory.applyTo(first, adopted = false)
        assertEquals(VideoPlaybackSpeed.FAST, first.sound.value.speed)
        memory.cycle(first)
        val second = Player(VideoPlaybackSpeed.SLOW) // previously pooled or preloaded
        memory.applyTo(second, adopted = false)
        assertEquals(VideoPlaybackSpeed.ONE_THREE_QUARTERS, second.sound.value.speed)
        val reopened = ViewerVideoSpeed(VideoPlaybackSpeed.FAST)
        reopened.applyTo(second, adopted = false)
        assertEquals(VideoPlaybackSpeed.FAST, second.sound.value.speed)
    }

    @Test fun pipReturnAndRejectedSpeedKeepTheActualPlayerValue() {
        val memory = ViewerVideoSpeed(VideoPlaybackSpeed.NORMAL)
        val adopted = Player(VideoPlaybackSpeed.DOUBLE)
        memory.applyTo(adopted, adopted = true)
        assertEquals(VideoPlaybackSpeed.DOUBLE, memory.value)
        val rejects = Player(reject = true)
        memory.applyTo(rejects, adopted = false)
        assertEquals(VideoPlaybackSpeed.NORMAL, memory.value)
    }

    private class Player(
        speed: VideoPlaybackSpeed = VideoPlaybackSpeed.NORMAL,
        private val reject: Boolean = false,
    ) : VideoSoundControls {
        override val sound = MutableStateFlow(VideoSoundState(speed = speed))

        override fun toggleMuted() = Unit

        override fun cycleSpeed() = setSpeed(sound.value.speed.next())

        override fun setSpeed(speed: VideoPlaybackSpeed) {
            if (!reject) sound.value = sound.value.copy(speed = speed)
        }
    }
}
