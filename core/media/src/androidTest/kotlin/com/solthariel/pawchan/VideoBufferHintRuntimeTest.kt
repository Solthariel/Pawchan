package com.solthariel.pawchan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.media.video.VideoAttempt
import com.solthariel.pawchan.media.video.VideoFailure
import com.solthariel.pawchan.media.video.VideoPlaybackStatus
import com.solthariel.pawchan.media.video.VideoStage
import com.solthariel.pawchan.media.video.VideoStateOverlay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VideoBufferHintRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bufferingHasNoLoadingIndicatorAndErrorStillAllowsRetry() {
        val loading = VideoPlaybackStatus(stage = VideoStage.BUFFERING)
        val ready = loading.copy(stage = VideoStage.READY)
        val state = mutableStateOf(loading)
        var retries = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MaterialTheme { Box(Modifier.fillMaxSize().testTag("stage")) { VideoStateOverlay(state.value) { retries++ } } }
        }
        val hint = compose.onNodeWithContentDescription("Загрузка видео")
        compose.mainClock.advanceTimeBy(2_000L)
        hint.assertDoesNotExist()
        compose.runOnIdle { state.value = ready }
        compose.mainClock.advanceTimeByFrame()
        hint.assertDoesNotExist()
        compose.runOnIdle { state.value = loading }
        compose.mainClock.advanceTimeBy(2_000L)
        hint.assertDoesNotExist()
        compose.onNodeWithText("Загрузка…").assertDoesNotExist()
        compose.runOnIdle { state.value = loading.copy(stage = VideoStage.ERROR, attempt = VideoAttempt(failure = VideoFailure.SOURCE)) }
        compose.mainClock.advanceTimeByFrame()
        hint.assertDoesNotExist()
        compose.onNodeWithText("Не удалось загрузить или прочитать видео.").assertIsDisplayed()
        compose.onNodeWithText("Повторить").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }
}
