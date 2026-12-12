package com.solthariel.pawchan.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.feature.composer.R
import com.solthariel.pawchan.feature.composer.R.string as L

@Composable
internal fun ComposerStatusLine(
    captcha: ComposerCaptchaState,
    status: ComposerScreenStatus,
    onReload: () -> Unit,
    imageLoader: coil3.ImageLoader,
    captchaRefreshing: Boolean = false,
) {
    val confirmedReload = confirmedCaptchaReload(status.failure, onReload)
    val remaining = rememberCaptchaRemainingSeconds(captcha)
    val cooldown = rememberDeadlineRemainingSeconds(status.failure.retryDeadlineElapsedMillis)
    val expired = remaining == 0L
    val reloadLabel = stringResource(R.string.captcha_retry)
    // Статус по центру строки: слева пустое место той же ширины, что таймер с кнопкой справа.
    // Пока пост уходит, обе колонки не нужны (капча уже решена, обновлять нечего): текст занимает всю ширину
    // и «Сообщение отправлено» с «Отправка 45%» встают в одну строку.
    val posting = postingNow(status.progress)
    Row(
        Modifier.fillMaxWidth().then(
            Modifier.height(
                48.dp *
                    androidx.compose.ui.platform.LocalDensity.current.fontScale
                        .coerceAtLeast(1f),
            ),
        ),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        if (!posting) CaptchaPendingIndicator(status.progress.captchaSelecting && !expired)
        ComposerStatusBody(captcha, status, imageLoader, expired, cooldown, captchaRefreshing)
        if (!posting) {
            val reload = if ((cooldown ?: 0L) > 0L) null else confirmedReload
            ComposerStatusSide(remaining, expired, reloadLabel, status, reload)
        }
    }
}

/** Пост уходит или уже ушёл: боковые колонки статуса прячутся. */
internal fun postingNow(progress: ComposerProgressState): Boolean = progress.submitting || progress.sent

@Composable
private fun RowScope.ComposerStatusSide(
    remaining: Long?,
    expired: Boolean,
    reloadLabel: String,
    status: ComposerScreenStatus,
    onReload: (() -> Unit)?,
) {
    Row(
        // A multiline failure must not push the reload button below the visible viewport.
        Modifier.width(STATUS_SIDE_WIDTH).align(androidx.compose.ui.Alignment.Top),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        ComposerStatusControls(remaining, expired, reloadLabel, status, onReload)
    }
}

@Composable
private fun RowScope.ComposerStatusBody(
    captcha: ComposerCaptchaState,
    status: ComposerScreenStatus,
    imageLoader: coil3.ImageLoader,
    expired: Boolean,
    cooldown: Long?,
    captchaRefreshing: Boolean,
) {
    val idle = !status.progress.submitting && !status.progress.sent
    val captchaIdle = idle && status.uploadBudget?.status == null
    val display =
        composerStatusText(
            status.progress,
            status.failure,
            captcha.satisfied,
            stringResource(R.string.captcha_solved),
            cooldown,
            captchaRefreshing,
        ).withUploadBudget(
            status.uploadBudget.takeUnless {
                status.failure.hasStatusFailure()
            },
            status.progress,
        )
    val mayShowSteps = !expired && !display.failed && status.uploadBudget?.status == null
    if (mayShowSteps && showCaptchaSelection(captcha, status)) {
        Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CaptchaSelectedSteps(captcha.selectedImages, imageLoader, Modifier)
        }
    } else {
        val label =
            if (expired && !display.failed && captchaIdle) {
                stringResource(R.string.captcha_expired)
            } else {
                display.label
            }
        ComposerStatusLabel(label, display.failed, Modifier.weight(1f))
    }
}

@Composable
private fun RowScope.ComposerStatusControls(
    remaining: Long?,
    expired: Boolean,
    reloadLabel: String,
    status: ComposerScreenStatus,
    onReload: (() -> Unit)?,
) {
    val res = LocalResources.current

    if (remaining != null) {
        Text(
            captchaTimerLabel(remaining),
            Modifier.weight(1f).padding(start = 6.dp).semantics {
                contentDescription = res.getString(L.ui_seconds_remaining, remaining)
            },
            color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    IconButton(
        onClick = { onReload?.invoke() },
        modifier = Modifier.size(48.dp).semantics { contentDescription = reloadLabel },
        enabled =
            !status.progress.submitting && !status.progress.sent &&
                !status.progress.captchaLoading && !status.progress.captchaSelecting && onReload != null,
    ) {
        UiIcon(UiIconKind.REFRESH, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(24.dp))
    }
}

private val STATUS_SIDE_WIDTH = 100.dp
