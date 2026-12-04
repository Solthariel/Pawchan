package com.solthariel.pawchan.media

/**
 * Темп листания в просмотрщике. Страница, на которую пришли меньше чем через [FAST_FLIP_WINDOW_MILLIS]
 * после прошлой, считается пролистываемой: видео на ней открывается только спустя [FAST_FLIP_SETTLE_MILLIS],
 * а если за это время ушли дальше, не открывается совсем и не тратит запросы к серверу.
 */
internal class ViewerFlipPace {
    private var lastChangeAt: Long? = null

    /** Пауза перед открытием видео на странице, на которую перешли в момент [nowMillis]. */
    fun pageChanged(nowMillis: Long): Long {
        val previous = lastChangeAt
        lastChangeAt = nowMillis
        val fast = previous != null && nowMillis - previous < FAST_FLIP_WINDOW_MILLIS
        return if (fast) FAST_FLIP_SETTLE_MILLIS else 0L
    }

    fun reset() {
        lastChangeAt = null
    }
}

internal const val FAST_FLIP_WINDOW_MILLIS = 1_000L
internal const val FAST_FLIP_SETTLE_MILLIS = 500L
