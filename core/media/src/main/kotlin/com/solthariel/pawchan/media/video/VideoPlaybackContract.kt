package com.solthariel.pawchan.media.video

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal enum class VideoEvent {
    OPENING,
    PLAYING,
    ENDED,
    BUFFERING,
    PROGRESS,
    VIDEO_OUTPUT,
    VIDEO_OUTPUT_PENDING,
    ERROR,
    INCOMPLETE,
}

internal enum class VideoStage { BUFFERING, READY, ERROR }

internal enum class VideoFailure { SOURCE, PLAYBACK }

internal data class VideoPlaybackStatus(
    val stage: VideoStage = VideoStage.BUFFERING,
    val timeline: VideoTimeline = VideoTimeline(),
    val playing: Boolean = false,
    val ended: Boolean = false,
    val seekable: Boolean = false,
    val output: VideoOutputDetails = VideoOutputDetails(),
    val attempt: VideoAttempt = VideoAttempt(),
) {
    val position: Long get() = timeline.position
    val duration: Long get() = timeline.duration
    val hardwareDecoded: Boolean? get() = output.hardwareDecoded
    val videoAspect: Double? get() = output.videoAspect
    val software: Boolean get() = attempt.software
    val localSource: Boolean get() = attempt.local
}

internal data class VideoTimeline(
    val position: Long = 0L,
    val duration: Long = 0L,
)

internal data class VideoOutputDetails(
    val hardwareDecoded: Boolean? = null,
    val videoAspect: Double? = null,
)

/** Скорость воспроизведения: нажатие по кнопке перебирает 1x → 1.5x → 2x → 0.5x. */
internal enum class VideoSpeed(
    val label: String,
) {
    NORMAL("1x"),
    FAST("1.5x"),
    DOUBLE("2x"),
    SLOW("0.5x"),
    ;

    /** Скорость для нативного плеера: тысячные доли (1000 — обычная). */
    val milli: Int get() = (label.removeSuffix("x").toFloat() * MILLI_PER_SPEED).toInt()

    fun next(): VideoSpeed = entries[(ordinal + 1) % entries.size]
}

private const val MILLI_PER_SPEED = 1000f

/** Звук и скорость: живут отдельно от статуса движка, чтобы снимки движка их не затирали. */
internal data class VideoSoundState(
    val muted: Boolean = false,
    val speed: VideoSpeed = VideoSpeed.NORMAL,
    val hasAudio: Boolean = false,
)

/** Выключенный звук запоминается между видео до перезапуска процесса. */
internal object VideoSoundMemory {
    @Volatile var muted: Boolean = false
}

/** Настройка «Звук видео по умолчанию»: выставляет начальное состояние, дальше кнопка его запоминает. */
fun setVideoStartMuted(muted: Boolean) {
    VideoSoundMemory.muted = muted
}

internal interface VideoSoundControls {
    val sound: StateFlow<VideoSoundState>

    fun toggleMuted()

    fun cycleSpeed()

    fun setSpeed(speed: VideoSpeed)
}

/** Звук и скорость сессии; применяются к движку сразу и при каждом открытии файла. */
internal class VideoSound(
    private val engine: VideoEngineBackend,
) : VideoSoundControls {
    private val mutable = MutableStateFlow(VideoSoundState(muted = VideoSoundMemory.muted))
    override val sound: StateFlow<VideoSoundState> = mutable
    var hasAudio: Boolean
        get() = sound.value.hasAudio
        set(value) {
            mutable.value = sound.value.copy(hasAudio = value)
        }

    fun apply() {
        setSpeed(sound.value.speed)
        engine.muted(sound.value.muted)
    }

    override fun toggleMuted() {
        if (!hasAudio) return
        val muted = !sound.value.muted
        VideoSoundMemory.muted = muted
        mutable.value = sound.value.copy(muted = muted)
        engine.muted(muted)
    }

    override fun cycleSpeed() = setSpeed(sound.value.speed.next())

    override fun setSpeed(speed: VideoSpeed) {
        val accepted = engine.speed(speed.milli)
        val actual = VideoSpeed.entries.firstOrNull { it.milli == accepted } ?: VideoSpeed.NORMAL
        mutable.value = sound.value.copy(speed = actual)
    }
}

internal interface VideoPlaybackControls : VideoSoundControls {
    val status: StateFlow<VideoPlaybackStatus>

    fun togglePlay()

    fun seekTo(position: Long)

    fun setSoftware(enabled: Boolean)

    fun retry()
}

internal data class VideoAttempt(
    val software: Boolean = false,
    val local: Boolean = true,
    val failure: VideoFailure? = null,
) {
    fun afterFailure(): VideoAttempt? =
        when {
            !software -> copy(software = true)
            else -> null
        }
}

internal interface VideoEngineBackend : AutoCloseable {
    fun open(
        source: String,
        software: Boolean,
        onEvent: (VideoEvent, VideoPlaybackStatus) -> Unit,
    )

    fun attach(view: android.widget.FrameLayout)

    fun detach(view: android.widget.FrameLayout)

    fun play()

    /** Replay on the already opened source. No HTTP client or new open is needed here. */
    fun replay() {
        seekTo(0L)
        play()
    }

    fun pause()

    fun seekTo(position: Long)

    fun volume(percent: Int)

    fun muted(value: Boolean)

    fun speed(milli: Int): Int

    fun stop()

    /**
     * Explicit, bounded main-thread snapshot of the rendered texture; no native decoder readback.
     * Decoder checks read it; the viewer neither keeps it nor shows it on another page.
     */
    val posterFrame: android.graphics.Bitmap? get() = null

    /** Сведения о потоках открытого файла; пусто, пока файл не открыт. */
    val metadata: Map<String, String> get() = emptyMap()
}
