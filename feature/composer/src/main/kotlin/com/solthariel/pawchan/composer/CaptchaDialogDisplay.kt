package com.solthariel.pawchan.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

internal data class CaptchaDialogDisplay(
    val shown: ComposerCaptchaState,
    val status: ComposerScreenStatus,
    val rendered: ComposerCaptchaState,
    val refreshing: Boolean,
    val snapshot: Boolean,
)

/** The previous challenge is only layout material, never a valid session challenge. */
@Composable
internal fun rememberCaptchaDialogDisplay(
    state: ComposerScreenState,
    flow: ComposerSendFlow,
): CaptchaDialogDisplay {
    val suppressed = state.captcha === flow.suppressedCaptcha
    val shown = if (suppressed) ComposerCaptchaState() else state.captcha
    val status =
        if (suppressed) {
            state.status.copy(progress = ComposerProgressState(captchaLoading = true))
        } else {
            state.status
        }
    var previousCaptcha by remember { mutableStateOf<ComposerCaptchaState?>(null) }
    SideEffect {
        if (!status.progress.captchaLoading && shown.challenge != null) previousCaptcha = shown
    }
    val failed = status.failure.hasStatusFailure()
    val snapshot =
        !suppressed && shown.challenge == null && !shown.satisfied && previousCaptcha?.challenge != null &&
            (status.progress.captchaLoading || failed)
    val refreshing = snapshot && status.progress.captchaLoading
    val rendered = if (snapshot) requireNotNull(previousCaptcha) else shown
    return CaptchaDialogDisplay(shown, status, rendered, refreshing, snapshot)
}
