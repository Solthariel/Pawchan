package com.solthariel.pawchan.composer

internal class ComposerCaptchaPresentation(
    val data: ComposerCaptchaState,
    val progress: ComposerProgressState,
) {
    val captcha get() = data.challenge
    val captchaSelecting get() = progress.captchaSelecting
    val selectionEnabled: Boolean
        get() = !progress.captchaLoading && !progress.captchaSelecting && !progress.submitting && !progress.sent
}
