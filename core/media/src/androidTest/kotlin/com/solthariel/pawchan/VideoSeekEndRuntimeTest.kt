package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.solthariel.pawchan.media.video.VideoPlaybackControls
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import com.solthariel.pawchan.media.video.VideoSeekRow
import com.solthariel.pawchan.media.video.VideoSoundState
import com.solthariel.pawchan.media.video.VideoSpeed
import com.solthariel.pawchan.media.video.VideoStage
import com.solthariel.pawchan.media.video.VideoTimeline
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test

/** A clip that has finished shows its full length under the thumb, not the last poll taken a moment earlier. */
class VideoSeekEndRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun finishedClipShowsItsDurationAsTheCurrentTime() {
        val status =
            VideoPlaybackStatus(
                stage = VideoStage.READY,
                timeline = VideoTimeline(position = 2_000L, duration = 3_000L),
                ended = true,
                seekable = true,
            )
        compose.setContent { MaterialTheme { VideoSeekRow(EndControls(), status) } }
        compose.onAllNodesWithText("0:03").assertCountEquals(2)
    }

    @Test fun clipThatIsStillPlayingKeepsItsOwnTime() {
        val status =
            VideoPlaybackStatus(
                stage = VideoStage.READY,
                timeline = VideoTimeline(position = 2_000L, duration = 3_000L),
                seekable = true,
            )
        compose.setContent { MaterialTheme { VideoSeekRow(EndControls(), status) } }
        compose.onAllNodesWithText("0:02").assertCountEquals(1)
        compose.onAllNodesWithText("0:03").assertCountEquals(1)
    }
}

private class EndControls : VideoPlaybackControls {
    override val status = MutableStateFlow(VideoPlaybackStatus())
    override val sound = MutableStateFlow(VideoSoundState())

    override fun togglePlay() = Unit

    override fun seekTo(position: Long) = Unit

    override fun setSoftware(enabled: Boolean) = Unit

    override fun retry() = Unit

    override fun toggleMuted() = Unit

    override fun cycleSpeed() = Unit

    override fun setSpeed(speed: VideoSpeed) = Unit
}
