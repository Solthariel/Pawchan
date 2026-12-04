package com.solthariel.pawchan.media

import kotlin.math.abs
import kotlin.math.hypot

internal enum class ImageGestureMode { WAITING, PAN, TRANSFORM, PAGE, CLOSE }

internal enum class ImageRelease { RESTORE, FLING, PREVIOUS, NEXT, CLOSE }

/** На сколько файлов это отпускание сдвигает страницу. */
internal val ImageRelease.pageStep: Int
    get() =
        when (this) {
            ImageRelease.NEXT -> 1
            ImageRelease.PREVIOUS -> -1
            else -> 0
        }

/**
 * One gesture claims paging, common panning/scaling or vertical close, like the reference viewer: the
 * direction is chosen once, at the touch slop, and never changes until the finger lifts. A swipe flatter
 * than 30 degrees pages, a swipe steeper than 60 degrees at the vertical edge closes, and the arc between
 * is a neutral pan that only a sharp sideways move turns into paging. A claimed close cannot become paging
 * or pinch: once the file started following the finger vertically, sideways motion is ignored for good.
 */
internal class ImageViewerGestureSession(
    initial: ImageTransform,
    private val flingDistance: Float = 24f,
    private val decisionDistance: Float = 25f,
) {
    var transform: ImageTransform = initial
        private set
    var mode: ImageGestureMode = ImageGestureMode.WAITING
        private set
    var travelX: Float = 0f
        private set
    var travelY: Float = 0f
        private set

    /** Сдвиг страницы, пойманной касанием на ходу: ход самого пальца считается от него. */
    private var grabbedX = 0f
    private var grabbed = false

    /** Второй палец не превращает в масштабирование ни закрытие, ни страницу, которая уже поехала. */
    val pinchLocked: Boolean
        get() {
            val paging = mode == ImageGestureMode.PAGE && (grabbed || abs(travelX) >= decisionDistance)
            return paging || mode == ImageGestureMode.CLOSE
        }

    fun move(
        sample: ImageGestureSample,
        viewport: ImageViewport,
        slop: Float,
    ): Boolean {
        if (pinchLocked && sample.pointers > 1) return true
        return if (sample.pointers > 1 || mode == ImageGestureMode.TRANSFORM) {
            mode = ImageGestureMode.TRANSFORM
            travelX = 0f
            travelY = 0f
            transform = transform.zoom(sample, viewport)
            true
        } else {
            when (mode) {
                ImageGestureMode.WAITING -> {
                    startMove(sample, viewport, slop)
                }

                ImageGestureMode.PAN -> {
                    pan(sample, viewport)
                    true
                }

                else -> {
                    // Направление выбрано на пороге касания и не пересматривается: закрытие не станет
                    // листанием, листание не станет закрытием, сколько бы палец ни уходил в сторону.
                    travelX += sample.dx
                    travelY += sample.dy
                    true
                }
            }
        }
    }

    private fun startMove(
        sample: ImageGestureSample,
        viewport: ImageViewport,
        slop: Float,
    ): Boolean {
        travelX += sample.dx
        travelY += sample.dy
        val accepted = hypot(travelX, travelY) >= slop
        if (accepted) {
            mode = chooseMode(viewport)
            if (mode == ImageGestureMode.PAN) {
                pan(sample.copy(dx = travelX, dy = travelY), viewport)
            }
        }
        return accepted
    }

    /**
     * The reference angle split, measured on the accumulated travel: flatter than 30 degrees pages,
     * steeper than 60 degrees closes at the vertical edge, and between them the gesture pans; for a
     * fitted page that pan is a neutral zone that only a sharp sideways move turns into paging.
     */
    private fun chooseMode(viewport: ImageViewport): ImageGestureMode {
        val flat = abs(travelY) < abs(travelX) * PAGE_FLATNESS
        val closing = abs(travelY) >= abs(travelX) * CLOSE_STEEPNESS && transform.atVerticalEdge(travelY, viewport)
        return when {
            flat && transform.atHorizontalEdge(travelX, viewport) -> ImageGestureMode.PAGE
            closing -> ImageGestureMode.CLOSE
            transform.scale > viewport.minimumScale -> ImageGestureMode.PAN
            flat -> ImageGestureMode.PAGE
            else -> ImageGestureMode.PAN
        }
    }

    private fun pan(
        sample: ImageGestureSample,
        viewport: ImageViewport,
    ) {
        val proposed = transform.copy(x = transform.x + sample.dx, y = transform.y + sample.dy)
        transform = proposed.bounded(viewport)
        val residual = proposed.x - transform.x
        // Как в эталонном пейджере: листание забирает жест только у резкого движения вбок (положе 30°).
        if (abs(residual) > 1f && abs(sample.dy) < abs(sample.dx) * PAGE_FLATNESS) {
            mode = ImageGestureMode.PAGE
            travelX = residual
            travelY = 0f
        }
    }

    /**
     * Касание поймало страницу или закрытие на ходу: жест продолжает их с того же места.
     * [closeTravel] не null, когда поймано закрытие; иначе [pageOffset] задаёт сдвиг пойманной страницы.
     */
    fun grab(
        pageOffset: Float,
        closeTravel: Float?,
    ) {
        grabbed = true
        if (closeTravel == null) {
            mode = ImageGestureMode.PAGE
            travelX = pageOffset
            grabbedX = pageOffset
        } else {
            mode = ImageGestureMode.CLOSE
            travelY = closeTravel
        }
    }

    /** Страница не уходит за первый и последний файл: ход стоит на границе, и обратное движение отвечает сразу. */
    fun confine(
        minimum: Float,
        maximum: Float,
    ): Float {
        travelX = travelX.coerceIn(minimum, maximum)
        return travelX
    }

    fun release(
        viewport: ImageViewport,
        velocityX: Float,
        velocityY: Float,
        minVelocity: Float,
    ): ImageRelease =
        when (mode) {
            ImageGestureMode.PAGE -> {
                pageRelease(viewport.width, velocityX, minVelocity)
            }

            ImageGestureMode.CLOSE -> {
                if (closeCommitted(travelY, viewport.height, velocityY)) {
                    ImageRelease.CLOSE
                } else {
                    ImageRelease.RESTORE
                }
            }

            ImageGestureMode.PAN, ImageGestureMode.TRANSFORM -> {
                ImageRelease.FLING
            }

            ImageGestureMode.WAITING -> {
                ImageRelease.RESTORE
            }
        }

    private fun pageRelease(
        width: Float,
        velocity: Float,
        minVelocity: Float,
    ): ImageRelease {
        // Решает ход самого пальца: сдвиг пойманной страницы достался от прошлого свайпа.
        val travel = travelX - grabbedX
        return when {
            abs(travel) >= flingDistance && abs(velocity) >= minVelocity && travel * velocity <= 0f -> {
                ImageRelease.RESTORE
            }

            !pageCommitted(travel, width, velocity, minVelocity, flingDistance) -> {
                ImageRelease.RESTORE
            }

            travel > 0f -> {
                ImageRelease.PREVIOUS
            }

            else -> {
                ImageRelease.NEXT
            }
        }
    }
}

private fun pageCommitted(
    travel: Float,
    extent: Float,
    velocity: Float,
    minVelocity: Float,
    flingDistance: Float,
): Boolean =
    abs(travel) >= extent * IMAGE_SWIPE_FRACTION ||
        (abs(travel) >= flingDistance && abs(velocity) >= minVelocity && travel * velocity > 0f)

/**
 * Reference dismissal moves at quarter speed and varies its threshold with release velocity: a fast flick
 * closes almost without travel, a slow drag needs half of the height, a backward flick only restores.
 */
private fun closeCommitted(
    travel: Float,
    height: Float,
    velocity: Float,
): Boolean {
    val speed = abs(velocity) * IMAGE_CLOSE_RESISTANCE / CLOSE_VELOCITY_FACTOR
    val thresholdFactor =
        if (travel * velocity >= 0f) {
            1f - speed.coerceAtMost(CLOSE_MAX_VELOCITY_REDUCTION)
        } else {
            speed.coerceAtLeast(1f)
        }
    return abs(travel) >= height * IMAGE_SWIPE_FRACTION * thresholdFactor
}

internal const val IMAGE_CLOSE_RESISTANCE = 0.25f
private const val IMAGE_SWIPE_FRACTION = 0.5f

/** tan(60 degrees): the reference viewer closes only for a swipe at least this steep from horizontal. */
private const val CLOSE_STEEPNESS = 1.7320508f

/** tan(30 degrees): the reference pager claims only a swipe at most this flat from horizontal. */
private const val PAGE_FLATNESS = 0.57735026f
private const val CLOSE_VELOCITY_FACTOR = 1000f
private const val CLOSE_MAX_VELOCITY_REDUCTION = 0.9f
