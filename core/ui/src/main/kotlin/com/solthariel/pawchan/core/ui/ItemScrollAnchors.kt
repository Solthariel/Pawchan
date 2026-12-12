package com.solthariel.pawchan.core.ui

import kotlin.math.roundToInt

/** Reachable post starts, followed by the real bottom only when it differs from a post start. */
internal data class ItemScrollAnchors(
    val end: FastScrollTarget,
) {
    val lastStep: Int = end.index + if (end.offset > 0) 1 else 0

    fun target(progress: Float): FastScrollTarget {
        if (!progress.isFinite() || lastStep <= 0) return FastScrollTarget(0, 0)
        val step = (progress.coerceIn(0f, 1f) * lastStep).roundToInt()
        return if (step >= lastStep) end else FastScrollTarget(step, 0)
    }

    /**
     * Положение ползунка: номер первого видимого поста плюс прочитанная доля этого поста ([offset] из [size]).
     * Без доли ползунок стоял на месте внутри длинного поста и прыгал на следующем, поэтому на длинных тредах
     * он дёргался при обычной прокрутке. Начала постов дают те же значения, что и раньше, так что [target]
     * остаётся обратной функцией.
     */
    fun progress(
        index: Int,
        offset: Int,
        size: Int = 0,
    ): Float {
        if (lastStep <= 0) return 0f
        val inside =
            when {
                index != end.index -> itemFraction(offset, size)
                end.offset > 0 -> offset.toFloat() / end.offset
                else -> 0f
            }
        return ((index + inside) / lastStep).coerceIn(0f, 1f)
    }
}
