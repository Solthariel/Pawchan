package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ComposerCaptchaPlaceholderUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var loader: ImageLoader
    private lateinit var initial: ComposerScreenState
    private lateinit var state: MutableState<ComposerScreenState>
    private val flow = ComposerSendFlow()

    @Before fun show() {
        loader = ImageLoader.Builder(InstrumentationRegistry.getInstrumentation().targetContext).build()
        val challenge = EmojiCaptchaChallenge("task", byteArrayOf(1), listOf(EmojiCaptchaOption(1, byteArrayOf(2))))
        initial =
            ComposerScreenState(
                ComposerDraftState(),
                null,
                ComposerCaptchaState(challenge = challenge),
                ComposerScreenStatus(ComposerProgressState(), ComposerFailureState(), false),
            )
        state = mutableStateOf(initial)
        flow.open(initial, 0L)
        val actions = ComposerScreenActions(ComposerFieldActions({}, {}), NewThreadCaptchaActions({}, {}), {}, {})
        compose.setContent {
            MaterialTheme { AppNoticeHost { ComposerCaptchaDialog(state.value, flow, loader, actions) } }
        }
    }

    @After fun closeLoader() = loader.shutdown()

    @Test fun waitingForTheAnswerKeepsTheDialogSizeAndShowsTheSkeleton() {
        val before = surface()
        compose.onNodeWithContentDescription("Вариант эмодзи 1").assertIsDisplayed()
        compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertDoesNotExist()
        compose.runOnIdle {
            val submitting = ComposerProgressState(submitting = true)
            state.value = initial.copy(status = initial.status.copy(progress = submitting))
        }
        compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertIsDisplayed()
        compose.onNodeWithContentDescription("Вариант эмодзи 1").assertDoesNotExist()
        compose.onNodeWithText("Отмена").assertIsNotEnabled()
        noSpinner()
        assertEquals(before, surface())
    }

    @Test fun rejectedCaptchaAndTheReloadAfterItShowTheSameSkeletonWithoutASpinner() {
        val before = surface()
        compose.runOnIdle {
            state.value =
                initial.copy(
                    captcha = ComposerCaptchaState(),
                    status = initial.status.copy(failure = ComposerFailureState(ReplyError.CAPTCHA)),
                )
        }
        compose.onNodeWithText("Капча недействительна").assertIsDisplayed()
        val rejected = compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).also { it.assertIsDisplayed() }
        val skeleton = rejected.fetchSemanticsNode().boundsInRoot
        assertEquals(before, surface())
        compose.runOnIdle {
            state.value =
                initial.copy(
                    captcha = ComposerCaptchaState(),
                    status = initial.status.copy(progress = ComposerProgressState(captchaLoading = true)),
                )
        }
        compose.onNodeWithText("Обновляю…").assertIsDisplayed()
        assertEquals(skeleton, compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).fetchSemanticsNode().boundsInRoot)
        noSpinner()
        assertEquals(before, surface())
    }

    @Test fun aSolvedCaptchaThatIsAboutToBeSentDoesNotCollapseTheDialog() {
        val before = surface()
        compose.runOnIdle {
            flow.arm()
            state.value = initial.copy(captcha = ComposerCaptchaState(satisfied = true, token = "token"))
        }
        compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertIsDisplayed()
        assertEquals(before, surface())
        compose.runOnIdle { flow.disarm() }
        compose.onNodeWithTag(CAPTCHA_PLACEHOLDER_TAG).assertDoesNotExist()
    }

    private fun surface() = compose.onNodeWithTag("composer-modal-surface").fetchSemanticsNode().boundsInRoot

    private fun noSpinner() {
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
    }
}
