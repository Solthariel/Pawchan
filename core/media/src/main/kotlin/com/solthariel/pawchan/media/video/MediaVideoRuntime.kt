package com.solthariel.pawchan.media.video

import androidx.compose.runtime.staticCompositionLocalOf

/** App-owned state shared by the viewer and the Android PiP activity. */
class MediaVideoRuntime : AutoCloseable {
    internal val sound = VideoSoundMemory()
    internal val handoff = VideoPipHandoff()
    private val sessions = lazy { VideoSessionPool() }

    internal fun viewerPool() = VideoSessionLease(sessions.value)

    fun setStartMuted(muted: Boolean) {
        sound.muted = muted
    }

    override fun close() {
        if (sessions.isInitialized()) sessions.value.clearAll()
        handoff.close()
    }
}

/** The app supplies the same owner to both its UI and the independently created PiP activity. */
interface MediaVideoHost {
    val mediaVideoRuntime: MediaVideoRuntime
}

val LocalMediaVideoRuntime = staticCompositionLocalOf<MediaVideoRuntime?> { null }
internal val LocalVideoSessionPool = staticCompositionLocalOf<VideoSessionLease?> { null }
