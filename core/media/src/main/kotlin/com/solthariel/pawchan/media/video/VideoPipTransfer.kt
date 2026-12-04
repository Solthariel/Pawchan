package com.solthariel.pawchan.media.video

/** The viewer retains its surface when the platform rejects the PiP request. */
internal fun commitPipTransfer(
    accepted: Boolean,
    transfer: () -> Unit,
): Boolean {
    if (!accepted) return false
    transfer()
    return true
}

/**
 * Следующее видео занимает уже открытое окно PiP. Прежнее останавливается и освобождает окно,
 * новое переносит в него поверхность и закрывает свой просмотрщик.
 */
internal fun replacePipVideo(
    current: VideoPlaybackSession,
    next: VideoPipRequest,
    release: (VideoPlaybackSession) -> Unit,
    show: (VideoPlaybackSession) -> Unit,
) {
    current.pause()
    release(current)
    current.close()
    show(next.session)
    next.session.redrawPaused()
    next.onShown()
}
