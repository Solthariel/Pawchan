package com.solthariel.pawchan.media.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun BindVideoPlaybackLifecycle(
    session: VideoPlaybackSession,
    adopted: Boolean = false,
    /** Сессия из [VideoSessionPool]: true/false — играть ли дальше; null — сессия новая. */
    pooled: Boolean? = null,
    autoPlay: Boolean = true,
    retainOnDispose: Boolean = true,
    initialPosition: Long = 0L,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val access = LocalVideoPrivacyAccess.current
    val picker = com.solthariel.pawchan.media.LocalMediaPickerPlayback.current
    val startDelay = com.solthariel.pawchan.media.LocalViewerStartDelay.current
    val speedMemory = com.solthariel.pawchan.media.LocalViewerVideoSpeed.current
    val handoff = LocalMediaVideoRuntime.current?.handoff
    val pool = LocalVideoSessionPool.current
    BindVideoPickerReturn(session, access)
    DisposableEffect(session, lifecycle, access, picker, handoff, pool) {
        session.audio(context)
        session.privacy.bind(access)
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        picker?.stopped()
                        if (!session.inPip) session.pause()
                    }

                    Lifecycle.Event.ON_RESUME -> {
                        picker?.returned()
                    }

                    else -> {}
                }
            }
        lifecycle.addObserver(observer)
        if (adopted) {
            session.redrawPaused()
        } else if (pooled != null) {
            session.reattach(pooled && autoPlay && access?.isAllowed() != false)
        } else {
            session.startFresh(autoPlay, access?.isAllowed() != false, initialPosition, startDelay, handoff)
        }
        speedMemory?.value = session.sound.value.speed
        onDispose {
            lifecycle.removeObserver(observer)
            session.leave(retainOnDispose, pool)
        }
    }
}

/** Новая сессия. После закрытого окна PiP тот же файл продолжается с позиции, где его закрыли, и без паузы. */
private fun VideoPlaybackSession.startFresh(
    autoPlay: Boolean,
    allowed: Boolean,
    initialPosition: Long,
    startDelay: Long,
    handoff: VideoPipHandoff?,
) {
    val resume = handoff?.takeResume(url)
    if (resume == null) {
        startAt(initialPosition, autoPlay && allowed, startDelay)
    } else {
        setSpeed(resume.speed)
        startAt(resume.position, resume.playing && allowed, 0L)
    }
}

/**
 * Сессию, переданную окну PiP, закрывает уже оно; ушли свайпом — сессия ждёт возврата в запасе.
 * Не успевшая открыться за паузу быстрого листания в запас не идёт: возобновлять в ней нечего.
 */
private fun VideoPlaybackSession.leave(
    retain: Boolean,
    pool: VideoSessionLease?,
) {
    if (inPip) return
    if (retain && opened && pool != null) pool.retain(this) else close()
}
