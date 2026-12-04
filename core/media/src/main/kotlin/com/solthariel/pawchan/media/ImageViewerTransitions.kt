package com.solthariel.pawchan.media

import android.content.Context
import android.widget.Scroller
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal class ImageViewerTransitions(
    private val scope: CoroutineScope,
    private val context: Context?,
    private val motion: ImageViewerMotion,
) {
    private var animation: Job? = null
    private var scroller: Scroller? = null

    /** На сколько файлов доводит страницу идущая анимация: переход, решённый при отпускании пальца. */
    private var pendingSteps = 0

    fun stop() {
        hold()
    }

    /**
     * Новое касание во время доводки ловит страницу там, где она есть: без скачка к соседнему файлу
     * и без отскока назад. Решённый переход не теряется: число его шагов возвращается новому жесту.
     */
    fun hold(): Int {
        val steps = pendingSteps
        pendingSteps = 0
        animation?.cancel()
        animation = null
        scroller?.forceFinished(true)
        scroller = null
        return steps
    }

    fun zoom(target: ImageTransform) {
        val start = motion.transform
        animation =
            scope.launch {
                Animatable(0f).animateTo(
                    1f,
                    tween(ReferenceMediaMotion.ZOOM_MS, easing = ReferenceMediaMotion.zoomEasing),
                ) {
                    motion.frame(
                        ImageTransform(
                            start.scale + (target.scale - start.scale) * value,
                            start.x + (target.x - start.x) * value,
                            start.y + (target.y - start.y) * value,
                        ).bounded(motion.viewport),
                        Offset.Zero,
                        false,
                    )
                }
            }
    }

    fun release(
        result: ImageRelease,
        velocity: Offset,
        steps: Int,
        action: (() -> Unit)?,
    ) {
        hold()
        // Решённый переход записан сразу: касание, пришедшее раньше первого кадра анимации, его не потеряет.
        pendingSteps = if (result == ImageRelease.CLOSE || action == null) 0 else steps
        animation =
            scope.launch {
                when {
                    result == ImageRelease.CLOSE && action != null -> {
                        close(velocity.y, action)
                    }

                    motion.closing -> {
                        restore()
                    }

                    result == ImageRelease.FLING || (action == null && motion.displacement.x == 0f) -> {
                        settleScale()
                        if (result == ImageRelease.FLING) fling(velocity)
                    }

                    else -> {
                        page(steps, velocity.x, action)
                    }
                }
            }
    }

    /**
     * Файл улетает за экран как в эталоне: линейно, со скоростью отпускания, за 150–500 мс;
     * прозрачность и масштаб доезжают сами, потому что привязаны к сдвигу.
     */
    private suspend fun close(
        velocity: Float,
        action: () -> Unit,
    ) {
        val extent = (motion.viewport.height + motion.viewport.fittedHeight * motion.transform.scale) / 2f
        val target = if (motion.displacement.y < 0f) -extent - motion.transform.y else extent - motion.transform.y
        val start = motion.displacement.y
        val duration = ReferenceMediaMotion.closeDuration(target - start, velocity)
        motion.fadeWindow(0f)
        Animatable(0f).animateTo(1f, tween(duration, easing = LinearEasing)) {
            motion.frame(shift = Offset(0f, start + (target - start) * value), close = true)
            motion.fadeWindow(value)
        }
        action()
    }

    private suspend fun restore() {
        Animatable(motion.displacement, Offset.VectorConverter).animateTo(
            Offset.Zero,
            tween(ReferenceMediaMotion.RESTORE_MS, easing = ReferenceMediaMotion.restoreEasing),
        ) {
            motion.frame(shift = value)
        }
        motion.frame(shift = Offset.Zero, close = false)
    }

    /** Страница доезжает до решённого файла; сам переход выполняется только в конце, никогда под пальцем. */
    private suspend fun page(
        steps: Int,
        velocity: Float,
        action: (() -> Unit)?,
    ) {
        val target = if (action == null) 0f else -steps * motion.pageExtent
        val distance = target - motion.displacement.x
        val minimumVelocity = MIN_FLING_DP * (context?.resources?.displayMetrics?.density ?: 1f)
        val reference = ReferenceMediaMotion.pageDuration(distance, motion.viewport.width, velocity, minimumVelocity)
        // Страница, пойманная у самой цели, не ждёт ещё двести миллисекунд: переход выполняется почти сразу.
        val duration = ReferenceMediaMotion.settleDuration(reference, distance, motion.pageGap)
        Animatable(motion.displacement.x).animateTo(
            target,
            tween(duration, easing = ReferenceMediaMotion.pagingEasing),
        ) { motion.frame(shift = motion.displacement.copy(x = value)) }
        pendingSteps = 0
        action?.invoke()
    }

    private suspend fun settleScale() {
        if (motion.transform.scale < motion.viewport.minimumScale) {
            val target = ImageTransform(motion.viewport.minimumScale)
            val start = motion.transform
            Animatable(0f).animateTo(
                1f,
                tween(ReferenceMediaMotion.ZOOM_MS, easing = ReferenceMediaMotion.zoomEasing),
            ) {
                motion.frame(
                    ImageTransform(
                        start.scale + (target.scale - start.scale) * value,
                        start.x * (1f - value),
                        start.y * (1f - value),
                    ).bounded(motion.viewport),
                )
            }
        }
    }

    private suspend fun fling(velocity: Offset) {
        val host = context ?: return
        if (abs(velocity.x) + abs(velocity.y) == 0f) return
        val xLimit =
            ((motion.viewport.fittedWidth * motion.transform.scale - motion.viewport.width) / 2f).coerceAtLeast(0f)
        val yLimit =
            ((motion.viewport.fittedHeight * motion.transform.scale - motion.viewport.height) / 2f).coerceAtLeast(0f)
        val fling = Scroller(host)
        scroller = fling
        fling.fling(
            motion.transform.x.roundToInt(),
            motion.transform.y.roundToInt(),
            velocity.x.roundToInt(),
            velocity.y.roundToInt(),
            -xLimit.roundToInt(),
            xLimit.roundToInt(),
            -yLimit.roundToInt(),
            yLimit.roundToInt(),
        )
        while (!fling.isFinished) {
            withFrameNanos { }
            if (fling.computeScrollOffset()) {
                motion.frame(
                    motion.transform
                        .copy(
                            x = fling.currX.toFloat(),
                            y = fling.currY.toFloat(),
                        ).bounded(motion.viewport),
                )
            }
        }
        scroller = null
    }
}

private const val MIN_FLING_DP = 400f
