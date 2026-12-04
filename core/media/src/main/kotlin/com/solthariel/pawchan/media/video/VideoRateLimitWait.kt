package com.solthariel.pawchan.media.video

import com.solthariel.pawchan.data.network.ServerCoolingDownException
import com.solthariel.pawchan.data.network.serverBackoff
import com.solthariel.pawchan.ffmpeg.MediaHttpException
import com.solthariel.pawchan.media.MEDIA_RATE_LIMITED_HTTP_STATUS
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import java.io.IOException

/**
 * Быстрое листание даёт пачку запросов, сервер отвечает 429, и общий клиент какое-то время отклоняет
 * все запросы к нему. Видео пережидает эту паузу, а не показывает ошибку: функция возвращает, сколько ждать
 * перед повтором первого запроса, или null, когда ошибка другая либо ждать пришлось бы дольше
 * [RATE_LIMIT_WAIT_BUDGET_MILLIS] в сумме.
 */
internal fun rateLimitPauseMillis(
    error: IOException,
    waitedMillis: Long,
    cooldownMillis: () -> Long,
): Long? {
    val pause =
        when {
            error is ServerCoolingDownException -> error.retryAfterMillis
            error.isRateLimitStatus() -> cooldownMillis().coerceAtLeast(RATE_LIMIT_FALLBACK_PAUSE_MILLIS)
            else -> null
        }
    return pause?.takeIf { waitedMillis + it <= RATE_LIMIT_WAIT_BUDGET_MILLIS }
}

/** Сколько ещё общий клиент не пускает запросы к серверу этого адреса; ноль, если паузы нет. */
internal fun serverCooldownMillis(
    client: OkHttpClient?,
    url: String,
): Long {
    val host = url.toHttpUrlOrNull()?.host
    val backoff = client?.serverBackoff()
    return if (host == null || backoff == null) 0L else backoff.remainingMillis(host)
}

private fun IOException.isRateLimitStatus() = this is MediaHttpException && status == MEDIA_RATE_LIMITED_HTTP_STATUS

internal const val RATE_LIMIT_WAIT_BUDGET_MILLIS = 30_000L
private const val RATE_LIMIT_FALLBACK_PAUSE_MILLIS = 5_000L
