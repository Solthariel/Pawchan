package com.solthariel.pawchan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.media.LocalViewerVideoSpeed
import com.solthariel.pawchan.media.MediaViewerNavigation
import com.solthariel.pawchan.media.ViewerVideoSpeed
import com.solthariel.pawchan.media.video.VideoOutputDetails
import com.solthariel.pawchan.media.video.VideoPlaybackControls
import com.solthariel.pawchan.media.video.VideoPlaybackPanel
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import com.solthariel.pawchan.media.video.VideoSoundState
import com.solthariel.pawchan.media.video.VideoSpeed
import com.solthariel.pawchan.media.video.VideoStage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VideoPlaybackPanelRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun unknownDurationStillShowsTimeLabelsAndPlaybackControls() {
        compose.setContent {
            val player = remember { TestVideoControls() }
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) { VideoPlaybackPanel(player) }
            }
        }
        compose.onAllNodesWithText("0:00").assertCountEquals(1)
        compose.onAllNodesWithText("—:—").assertCountEquals(1)
        compose.onNodeWithContentDescription("Воспроизвести").assertIsDisplayed()
        compose.onNodeWithContentDescription("Воспроизвести").performClick()
        compose.onNodeWithContentDescription("Пауза").assertIsDisplayed()
    }

    @Test
    fun errorKeepsControlsAndNeighborNavigationAvailable() {
        val player = TestVideoControls()
        var next = 0
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    VideoPlaybackPanel(player, MediaViewerNavigation(next = { next += 1 }))
                }
            }
        }
        compose.runOnIdle { player.status.value = player.status.value.copy(stage = VideoStage.ERROR) }
        compose.onAllNodesWithText("0:00").assertCountEquals(1)
        compose.onAllNodesWithText("—:—").assertCountEquals(1)
        compose.onNodeWithContentDescription("Воспроизвести").assertIsDisplayed()
        compose.onNodeWithContentDescription("Следующий файл").performClick()
        compose.runOnIdle { assertEquals(1, next) }
    }

    @Test
    fun decoderButtonReportsActualModeAndRequestsOppositeMode() {
        val player = TestVideoControls()
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { VideoPlaybackPanel(player) }
        }
        compose.onNodeWithContentDescription("Определение декодера").assertIsNotEnabled()
        compose.runOnIdle { player.status.value = player.status.value.copy(output = VideoOutputDetails(hardwareDecoded = true)) }
        compose.onNodeWithContentDescription("Аппаратный декодер. Переключить на программный").performClick()
        compose.runOnIdle { assertEquals(true, player.status.value.attempt.software) }
        compose.runOnIdle { player.status.value = player.status.value.copy(output = VideoOutputDetails(hardwareDecoded = false)) }
        compose.onNodeWithContentDescription("Программный декодер. Попробовать аппаратный").performClick()
        compose.runOnIdle { assertEquals(false, player.status.value.attempt.software) }
    }

    @Test
    fun speedButtonUpdatesViewerSpeedForTheNextVideo() {
        val player = TestVideoControls()
        val viewerSpeed = ViewerVideoSpeed(VideoSpeed.NORMAL)
        compose.setContent {
            CompositionLocalProvider(LocalViewerVideoSpeed provides viewerSpeed) {
                MaterialTheme(colorScheme = darkColorScheme()) { VideoPlaybackPanel(player) }
            }
        }
        compose.onNodeWithContentDescription("Скорость воспроизведения: 1x").performClick()
        compose.runOnIdle {
            assertEquals(VideoSpeed.ONE_QUARTER, viewerSpeed.value)
            val next = TestVideoControls()
            viewerSpeed.applyTo(next, adopted = false)
            assertEquals(VideoSpeed.ONE_QUARTER, next.sound.value.speed)
        }
    }

    @Test
    fun muteIsDisabledForSilentVideoAndEnabledWhenAudioIsPresent() {
        val player = TestVideoControls()
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { VideoPlaybackPanel(player) }
        }
        compose.onNodeWithContentDescription("Выключить звук").assertIsNotEnabled()
        compose.runOnIdle { player.sound.value = player.sound.value.copy(hasAudio = true) }
        compose.onNodeWithContentDescription("Выключить звук").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Включить звук").assertIsEnabled()
    }
}

internal class TestVideoControls : VideoPlaybackControls {
    override val status = MutableStateFlow(VideoPlaybackStatus(stage = VideoStage.READY))

    override fun togglePlay() {
        status.value = status.value.copy(playing = !status.value.playing)
    }

    override fun seekTo(position: Long) {
        status.value = status.value.copy(timeline = status.value.timeline.copy(position = position))
    }

    override fun setSoftware(enabled: Boolean) {
        status.value = status.value.copy(attempt = status.value.attempt.copy(software = enabled))
    }

    override val sound = MutableStateFlow(VideoSoundState())

    override fun toggleMuted() {
        sound.value = sound.value.copy(muted = !sound.value.muted)
    }

    override fun cycleSpeed() = setSpeed(sound.value.speed.next())

    override fun setSpeed(speed: VideoSpeed) {
        sound.value = sound.value.copy(speed = speed)
    }

    override fun retry() = Unit
}
