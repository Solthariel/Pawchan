package com.solthariel.pawchan.media.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlin.math.abs

/**
 * Плавное время для ползунка и тонкой полоски. Плеер сообщает позицию раз в 200 мс, поэтому между
 * опросами время досчитывается по кадрам с учётом скорости; новый опрос поправляет оценку, но не отодвигает
 * её назад, пока ролик играет без перерыва ([settledVideoPosition]). Дошедший до конца ролик стоит на длине.
 * Пока ждёт исполнения перемотка на [seekTarget], опрос принимается как есть: откат назад на пару сотен миллисекунд
 * тогда не дрожание, а выбор пользователя.
 */
@Composable
internal fun rememberSmoothVideoPosition(
    status: VideoPlaybackStatus,
    speed: Float = 1f,
    seekTarget: Long? = null,
): State<Long> {
    val shown = remember { mutableLongStateOf(status.position) }
    val running = status.playing && status.stage == VideoStage.READY
    LaunchedEffect(status.position, status.duration, status.ended, running, speed, seekTarget) {
        val settled = settledVideoPosition(status, shown.longValue, running, seeking = seekTarget != null)
        shown.longValue = settled
        if (running) followVideoPosition(status, speed, settled) { shown.longValue = it }
    }
    return shown
}

/**
 * Досчитывает время по кадрам только до предела в 400 мс после опроса: дальше оценка всё равно стоит на месте,
 * а лишние кадры не дают экрану (и тестам) успокоиться. Следующий опрос плеера запускает досчёт заново.
 */
internal suspend fun followVideoPosition(
    status: VideoPlaybackStatus,
    speed: Float,
    floor: Long = 0L,
    show: (Long) -> Unit,
) {
    val start = withFrameMillis { it }
    var elapsed = 0L
    while (elapsed < MAX_EXTRAPOLATION_MS) {
        withFrameMillis { now ->
            elapsed = now - start
            show(maxOf(floor, smoothVideoPosition(status.position, elapsed, speed, status.duration)))
        }
    }
}

/**
 * С чего начинается время после опроса. Закончившийся ролик стоит на своей длине (последний опрос приходит
 * чуть раньше конца). Опрос иногда отстаёт на десятки миллисекунд от уже показанного времени: пока ролик играет
 * без перерыва, такой откат (меньше [BACKWARD_JITTER_MS]) не показывается, и полоска не дёргается назад.
 * Перемотка назад и повтор ролика откатывают дальше и проходят сразу; а пока [seeking] (перемотка ещё не исполнена),
 * опрос принимается любой: пользователь мог выбрать место и на 300 мс раньше.
 */
internal fun settledVideoPosition(
    status: VideoPlaybackStatus,
    shown: Long,
    running: Boolean,
    seeking: Boolean = false,
): Long {
    val sample = status.position
    return when {
        status.ended && status.duration > 0L -> status.duration
        running && !seeking && sample < shown && shown - sample < BACKWARD_JITTER_MS -> shown
        else -> sample
    }
}

/** Скорость воспроизведения как множитель (от 0.25 до 2). */
@Composable
internal fun rememberVideoSpeed(controls: VideoSoundControls): Float =
    controls.sound
        .collectAsState()
        .value.speed.milli / SPEED_MILLI

/** Досчёт не уходит дальше 400 мс от последнего опроса: при подвисании полоска не убегает вперёд. */
internal fun smoothVideoPosition(
    sample: Long,
    elapsedMillis: Long,
    speed: Float,
    duration: Long,
): Long {
    val ahead = (elapsedMillis.coerceIn(0L, MAX_EXTRAPOLATION_MS) * speed).toLong()
    val end = if (duration > 0L) duration else Long.MAX_VALUE
    return (sample + ahead).coerceAtMost(maxOf(end, sample))
}

/** После отпускания ползунок держит выбранное место, пока плеер не дойдёт до него (не прыгает назад). */
internal fun seekSettled(
    position: Long,
    target: Long,
): Boolean = abs(position - target) <= SEEK_SETTLE_MS

internal const val SEEK_SETTLE_TIMEOUT_MS = 1_500L
private const val SEEK_SETTLE_MS = 1_000L
private const val MAX_EXTRAPOLATION_MS = 400L
internal const val BACKWARD_JITTER_MS = 500L
private const val SPEED_MILLI = 1000f
