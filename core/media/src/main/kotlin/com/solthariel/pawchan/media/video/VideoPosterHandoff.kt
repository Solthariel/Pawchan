package com.solthariel.pawchan.media.video

/** Empty surfaces remain hidden independently of the availability of their thumbnail. */
internal fun videoSurfaceAlpha(hasVideoOutput: Boolean): Float = if (hasVideoOutput) 1f else 0f

/**
 * Один показ страницы видео: превью файла стоит на месте кадра до первого кадра и после него не возвращается.
 * Сброс поверхности, смена декодера, поворот или повторное открытие не кладут превью поверх ролика, который уже шёл.
 */
internal class VideoPreviewGate {
    private var frameSeen = false

    /** Очередное состояние плеера; true — превью видно. */
    fun shows(
        hasVideoOutput: Boolean,
        stage: VideoStage,
    ): Boolean {
        frameSeen = frameSeen || hasVideoOutput
        return !frameSeen && stage != VideoStage.ERROR
    }
}
