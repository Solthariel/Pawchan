package com.solthariel.pawchan.media

import androidx.compose.runtime.staticCompositionLocalOf
import com.solthariel.pawchan.domain.settings.VideoPlaybackSpeed
import com.solthariel.pawchan.media.video.VideoSoundControls

/** Lives for one open viewer, including transitions across images and pooled videos. */
internal class ViewerVideoSpeed(
    initial: VideoPlaybackSpeed,
) {
    var value: VideoPlaybackSpeed = initial

    fun applyTo(
        player: VideoSoundControls,
        adopted: Boolean,
    ) {
        if (!adopted) player.setSpeed(value)
        value = player.sound.value.speed
    }

    fun cycle(player: VideoSoundControls) {
        player.cycleSpeed()
        value = player.sound.value.speed
    }
}

internal val LocalViewerVideoSpeed = staticCompositionLocalOf<ViewerVideoSpeed?> { null }
