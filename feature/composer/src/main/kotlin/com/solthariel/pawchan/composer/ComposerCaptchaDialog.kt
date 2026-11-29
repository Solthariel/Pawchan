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
    val noChallenge = display.shown.challenge == null && !display.snapshot
    val needsPlaceholder = display.status.progress.captchaLoading || display.status.failure.hasStatusFailure()
    ComposerModal(dismiss) {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ComposerStatusLine(
                display.shown,
                display.status,
                captchaActions.onReloadCaptcha,
                imageLoader,
                display.refreshing,
            )
            if (!busy && noChallenge && needsPlaceholder) {
                ComposerCaptchaPlaceholder(display.status.progress.captchaLoading)
            }
            if (!busy) {
                ComposerCaptcha(
                    display.rendered,
                    display.status.progress,
                    imageLoader,
                    captchaActions,
                    display.snapshot,
                )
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
