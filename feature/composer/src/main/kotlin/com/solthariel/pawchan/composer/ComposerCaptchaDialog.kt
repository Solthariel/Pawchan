package com.solthariel.pawchan.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import com.solthariel.pawchan.core.ui.DisableWindowAnimation
import com.solthariel.pawchan.feature.composer.R.string as L

@Composable
internal fun ComposerCaptchaDialog(
    state: ComposerScreenState,
    flow: ComposerSendFlow,
    imageLoader: ImageLoader,
    actions: ComposerScreenActions,
) {
    val busy = state.status.progress.submitting || state.status.progress.sent
    val dismiss = { if (!busy) flow.dismiss() }
    val captchaActions =
        NewThreadCaptchaActions(
            onEmojiSelected = {
                flow.arm()
                actions.captcha.onEmojiSelected(it)
            },
            onReloadCaptcha = {
                if (state.status.failure.error != ReplyError.SUBMISSION_UNCONFIRMED) flow.arm()
                actions.captcha.onReloadCaptcha()
            },
        )
    val display = rememberCaptchaDialogDisplay(state, flow)
    val showChallenge = !busy && display.shown.challenge != null
    val waitingToSend = display.shown.satisfied && flow.pending
    val loading = display.status.progress.captchaLoading
    val showPlaceholder =
        !showChallenge && (busy || waitingToSend || loading || display.status.failure.hasStatusFailure())
    ComposerModal(dismiss) {
        // Капча появляется сразу на своём месте: без системного въезда окна снизу.
        DisableWindowAnimation()
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ComposerStatusLine(
                display.shown,
                display.status,
                captchaActions.onReloadCaptcha,
                imageLoader,
                display.refreshing,
            )
            if (showChallenge) {
                ComposerCaptcha(display.shown, display.status.progress, imageLoader, captchaActions)
            } else if (showPlaceholder) {
                ComposerCaptchaPlaceholder(display.rows)
            }
            if (!busy && !flow.pending && state.status.canSubmit) {
                TextButton(
                    onClick = { flow.arm() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        androidx.compose.ui.res
                            .stringResource(L.ui_continue_sending),
                    )
                }
            }
            TextButton(onClick = dismiss, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(
                    androidx.compose.ui.res
                        .stringResource(L.ui_cancel),
                )
            }
        }
    }
}
