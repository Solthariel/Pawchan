package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import coil3.ImageLoader
import com.solthariel.pawchan.composer.CAPTCHA_PLACEHOLDER_TAG
import com.solthariel.pawchan.composer.ComposerCaptchaDialog
import com.solthariel.pawchan.composer.ComposerCaptchaState
import com.solthariel.pawchan.composer.ComposerDraftState
import com.solthariel.pawchan.composer.ComposerFailureState
import com.solthariel.pawchan.composer.ComposerFieldActions
import com.solthariel.pawchan.composer.ComposerProgressState
import com.solthariel.pawchan.composer.ComposerScreenActions
import com.solthariel.pawchan.composer.ComposerScreenState
import com.solthariel.pawchan.composer.ComposerScreenStatus
import com.solthariel.pawchan.composer.ComposerSendFlow
import com.solthariel.pawchan.composer.NewThreadCaptchaActions
import com.solthariel.pawchan.composer.ReplyError
import com.solthariel.pawchan.core.ui.AppNoticeHost
import com.solthariel.pawchan.domain.posting.EmojiCaptchaChallenge
import com.solthariel.pawchan.domain.posting.EmojiCaptchaOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ComposerCaptchaRefreshUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun initialLoadingFailureAndSuccessKeepTheSameDialogSize() {
        val context =
            androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation()
                .targetContext
        val loader = ImageLoader.Builder(context).build()
        val initial =
            ComposerScreenState(
                ComposerDraftState(),
                null,
                ComposerCaptchaState(),
                ComposerScreenStatus(ComposerProgressState(captchaLoading = true), ComposerFailureState(), false),
            )
        val state = mutableStateOf(initial)
        val flow = ComposerSendFlow().apply { open(initial, 0L) }
        val actions = ComposerScreenActions(ComposerFieldActions({}, {}), NewThreadCaptchaActions({}, {}), {}, {})
        try {
            compose.setContent {
                MaterialTheme { AppNoticeHost { ComposerCaptchaDialog(state.value, flow, loader, actions) } }
            }
            val surface = compose.onNodeWithTag("composer-modal-surface")
            val before = surface.fetchSemanticsNode().boundsInRoot
            compose.runOnIdle {
                state.value =
                    initial.copy(
                        status =
                            initial.status.copy(
                                progress = ComposerProgressState(),
                                failure = ComposerFailureState(ReplyError.REJECTED, "2ch отклонил сообщение"),
                            ),
                    )
            }
            compose.onNodeWithText("2ch отклонил сообщение").assertIsDisplayed()
            assertEquals(before, surface.fetchSemanticsNode().boundsInRoot)
            val challenge = EmojiCaptchaChallenge("new", byteArrayOf(1), listOf(EmojiCaptchaOption(1, byteArrayOf(2))))
            compose.runOnIdle {
                state.value =
                    initial.copy(
                        captcha = ComposerCaptchaState(challenge = challenge),
                        status = initial.status.copy(progress = ComposerProgressState()),
                    )
            }
            compose.onNodeWithContentDescription("Вариант эмодзи 1").assertIsDisplayed()
            assertEquals(before, surface.fetchSemanticsNode().boundsInRoot)
        } finally {
            loader.shutdown()
        }
    }

    @Test fun refreshShowsTheSkeletonInsteadOfTheOldChoicesAndKeepsTheLayout() {
        val context =
            androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation()
                .targetContext
        val loader = ImageLoader.Builder(context).build()
        val challenge = EmojiCaptchaChallenge("old", byteArrayOf(1), listOf(EmojiCaptchaOption(1, byteArrayOf(2))))
        val initial =
            ComposerScreenState(
                ComposerDraftState(),
                null,
                ComposerCaptchaState(challenge = challenge),
                ComposerScreenStatus(ComposerProgressState(), ComposerFailureState(), false),
            )
        val state = mutableStateOf(initial)
        val flow = ComposerSendFlow().apply { open(initial, 0L) }
        var selected = 0
        val actions =
            ComposerScreenActions(
                ComposerFieldActions({}, {}),
                NewThreadCaptchaActions({ selected++ }, {
                    state.value =
                        initial.copy(
                            captcha = ComposerCaptchaState(),
                            status = initial.status.copy(progress = ComposerProgressState(captchaLoading = true)),
                        )
                }),
                {},
                {},
            )
        try {
            compose.setContent {
                MaterialTheme { AppNoticeHost { ComposerCaptchaDialog(state.value, flow, loader, actions) } }
            }
            val option = compose.onNodeWithContentDescription("Вариант эмодзи 1")
            option.assertIsDisplayed()
            val before = compose.onNodeWithTag("composer-modal-surface").fetchSemanticsNode().boundsInRoot
            val optionBefore = option.fetchSemanticsNode().boundsInRoot
            val imageBefore = compose.onNodeWithContentDescription("Капча 2ch").fetchSemanticsNode().boundsInRoot
            compose.onNodeWithContentDescription("Повторить загрузку капчи").performClick()
            compose.onNodeWithText("Обновляю…").assertIsDisplayed()
            option.assertDoesNotExist()
            compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertIsDisplayed()
            val spinner = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
            compose.onAllNodes(spinner).assertCountEquals(0)
            assertEquals(before, compose.onNodeWithTag("composer-modal-surface").fetchSemanticsNode().boundsInRoot)
            assertEquals(0, selected)
            val next = EmojiCaptchaChallenge("new", byteArrayOf(3), listOf(EmojiCaptchaOption(2, byteArrayOf(4))))
            compose.runOnIdle { state.value = initial.copy(captcha = ComposerCaptchaState(challenge = next)) }
            compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertDoesNotExist()
            val imageNow = compose.onNodeWithContentDescription("Капча 2ch").fetchSemanticsNode().boundsInRoot
            assertEquals(imageBefore, imageNow)
            assertEquals(optionBefore, option.fetchSemanticsNode().boundsInRoot)
            option.assertIsEnabled().performClick()
            compose.runOnIdle { assertEquals(1, selected) }
            compose.onNodeWithContentDescription("Повторить загрузку капчи").performClick()
            compose.runOnIdle {
                state.value =
                    initial.copy(
                        captcha = ComposerCaptchaState(),
                        status = initial.status.copy(failure = ComposerFailureState(ReplyError.NETWORK)),
                    )
            }
            option.assertDoesNotExist()
            compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertIsDisplayed()
            compose.onNodeWithText("Нет соединения с 2ch").assertIsDisplayed()
            assertEquals(before, compose.onNodeWithTag("composer-modal-surface").fetchSemanticsNode().boundsInRoot)
        } finally {
            loader.shutdown()
        }
    }
}
