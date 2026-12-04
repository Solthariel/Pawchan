package com.solthariel.pawchan.media

import androidx.compose.animation.core.Easing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min

/** Reference formulas, in viewport-relative coordinates; no Android drawing or storage dependencies. */
internal object ReferenceMediaMotion {
    val zoomEasing = Easing { ((1.0 - cos(Math.PI * it)) / 2.0).toFloat() }
    val restoreEasing = Easing { 1f - (1f - it) * (1f - it) }
    private val viscousFluidEnd = viscousFluid(1f)

    /** The page settles on the reference pager's Scroller curve: from rest, an early peak, a long decay. */
    val pagingEasing = Easing { if (it >= 1f) 1f else viscousFluid(it) / viscousFluidEnd }

    fun imageAlpha(
        shift: Float,
        height: Float,
    ): Float = 1f - (abs(shift) * 2f / height).coerceIn(0f, 1f)

    fun imageScale(
        shift: Float,
        height: Float,
    ): Float {
        val progress = (abs(shift) * 2f / height).coerceIn(0f, 1f)
        return 1f - progress * progress * CLOSE_SCALE_REDUCTION
    }

    /** Фон гаснет за сдвигом закрытия в обе стороны, вчетверо быстрее самого сдвига. */
    fun backgroundAlpha(
        shift: Float,
        height: Float,
    ): Float = 1f - (abs(shift) * BACKDROP_FADE_MULTIPLIER / height).coerceIn(0f, 1f)

    fun closeDuration(
        distance: Float,
        velocity: Float,
    ): Int =
        (abs(distance / (abs(velocity) * IMAGE_CLOSE_RESISTANCE)) * MILLIS_PER_SECOND)
            .toInt()
            .coerceIn(RESTORE_MS, CLOSE_MAX_MS)

    fun pageDuration(
        distance: Float,
        width: Float,
        velocity: Float,
        minimumVelocity: Float,
    ): Int {
        val duration =
            if (abs(velocity) > minimumVelocity) {
                PAGE_DURATION_MULTIPLIER * (MILLIS_PER_SECOND * abs(distance / velocity)).toInt()
            } else {
                ((abs(distance) / width + 1f) * ZOOM_MS).toInt()
            }
        return min(duration, PAGE_MAX_MS)
    }

    /** A page that is almost there arrives at once: the last pixels do not take the full reference time. */
    fun settleDuration(
        reference: Int,
        distance: Float,
        gap: Float,
    ): Int = min(reference, (abs(distance) / gap * ZOOM_MS).toInt())

    const val ZOOM_MS = 200
    const val RESTORE_MS = 150
    const val PAGE_GAP_DP = 16f
    private const val CLOSE_MAX_MS = 500
    private const val PAGE_MAX_MS = 600
    private const val CLOSE_SCALE_REDUCTION = 0.4f
}

private const val MILLIS_PER_SECOND = 1000f
private const val PAGE_DURATION_MULTIPLIER = 4

private const val BACKDROP_FADE_MULTIPLIER = 4f

/** android.widget.Scroller's default interpolation before normalisation: a slow start, then an exponential tail. */
private fun viscousFluid(fraction: Float): Float {
    val scaled = fraction * VISCOUS_FLUID_SCALE
    return if (scaled < 1f) {
        scaled - (1f - exp(-scaled))
    } else {
        VISCOUS_FLUID_KNEE + (1f - exp(1f - scaled)) * (1f - VISCOUS_FLUID_KNEE)
    }
}

private const val VISCOUS_FLUID_SCALE = 8f

/** 1/e: where the two parts of the curve meet. */
private const val VISCOUS_FLUID_KNEE = 0.36787944f
