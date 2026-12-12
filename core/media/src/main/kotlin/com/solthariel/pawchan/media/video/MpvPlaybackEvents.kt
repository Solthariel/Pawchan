package com.solthariel.pawchan.media.video

/** Main-thread playback snapshot and its delivery to the current session. */
internal class MpvPlaybackEvents {
    private var callback: (VideoEvent, VideoPlaybackStatus) -> Unit = { _, _ -> }
    private var snapshot = VideoPlaybackStatus()

    fun open(onEvent: (VideoEvent, VideoPlaybackStatus) -> Unit) {
        callback = onEvent
        snapshot = VideoPlaybackStatus()
    }

    fun emit(event: VideoEvent) = callback(event, snapshot)

    fun sample(
        sample: MpvPollSample,
        waitingForBytes: Boolean = false,
    ) {
        if (snapshot.ended && !sample.hasFile) return
        val stalled = waitingForBytes && !sample.paused && sample.position == snapshot.position
        snapshot =
            snapshot.copy(
                stage = pollPlaybackStage(snapshot.ended, sample.hasFile, sample.buffering || stalled),
                timeline = if (snapshot.ended) snapshot.timeline.atEnd(sample.duration) else sample.timeline(),
                playing = sample.hasFile && !sample.paused && !snapshot.ended,
                seekable = sample.duration > 0,
                output = VideoOutputDetails(sample.hardwareDecoded, sample.aspect),
            )
        emit(VideoEvent.PROGRESS)
    }

    fun sourceError() {
        callback(VideoEvent.ERROR, snapshot.copy(attempt = snapshot.attempt.copy(failure = VideoFailure.SOURCE)))
    }

    fun end(reason: String?) {
        when (reason) {
            "eof" -> {
                snapshot = snapshot.copy(ended = true, playing = false, timeline = snapshot.timeline.atEnd(0L))
                emit(VideoEvent.ENDED)
            }

            "error" -> {
                emit(VideoEvent.ERROR)
            }
        }
    }

    fun resumeOrSeek() {
        snapshot = snapshot.copy(ended = false)
    }

    fun close() {
        callback = { _, _ -> }
    }
}

private fun MpvPollSample.timeline() = VideoTimeline(position, duration)

/**
 * Ролик, дошедший до конца, стоит на своей длине: последний опрос приходит чуть раньше конца,
 * и ползунок оставался бы на 2:59 из 3:00. Длина неизвестна: остаётся как есть.
 */
private fun VideoTimeline.atEnd(sampledDuration: Long): VideoTimeline {
    val total = maxOf(duration, sampledDuration)
    return if (total > 0L) VideoTimeline(total, total) else this
}
