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
    val refreshing: Boolean,
    val rows: Int,
)

/**
 * The previous challenge is never drawn again: it only says whether this is a refresh (for the status label)
 * and how many rows the placeholder needs to keep the dialog the same size.
 */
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
    val previous = previousCaptcha?.takeIf { it.challenge != null }
    val refreshing =
        !suppressed && shown.challenge == null && !shown.satisfied && previous != null && status.progress.captchaLoading
    return CaptchaDialogDisplay(shown, status, refreshing, captchaRows(previous?.keyboard?.size ?: 0))
}
