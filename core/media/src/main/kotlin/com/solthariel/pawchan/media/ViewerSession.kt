package com.solthariel.pawchan.media

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.media.video.BindVideoPipReturn
import com.solthariel.pawchan.media.video.LocalVideoSessionPool

internal data class ViewerSession(
    val navigation: MediaViewerNavigation,
    val autoPlay: Boolean,
    /** Пауза перед открытием видео на этой странице: не ноль, пока листают быстро. */
    val startDelayMillis: Long = 0L,
)

/** Playback navigation belongs to the viewer lifetime, independently of the caller's gallery selection. */
@Composable
internal fun rememberViewerSession(selection: MediaViewerSelection): ViewerSession {
    var afterScroll by remember { mutableStateOf(false) }
    var startDelay by remember { mutableLongStateOf(0L) }
    val pace = remember { ViewerFlipPace() }
    val preferences = LocalMediaPreferences.current
    val attachment = selection.attachment
    val viewing = attachment != null && attachment.viewer != AttachmentViewer.NONE
    val events = LocalMediaViewEvents.current
    val pool = requireNotNull(LocalVideoSessionPool.current)
    LaunchedEffect(attachment, viewing) {
        if (viewing) events.opened(attachment)
    }
    LaunchedEffect(viewing, pool) {
        if (!viewing) {
            afterScroll = false
            startDelay = 0L
            pace.reset()
            pool.clear()
        }
    }
    DisposableEffect(pool) { onDispose { pool.clear() } }
    BindVideoPipReturn(selection.items, selection.onSelect)
    val navigation =
        selection
            .copy(onSelect = {
                afterScroll = true
                startDelay = pace.pageChanged(SystemClock.elapsedRealtime())
                selection.onSelect(it)
            })
            .navigation()
    return ViewerSession(navigation, viewerAutoPlay(preferences, afterScroll), startDelay)
}

/**
 * Видео, открытое нажатием, слушается «Автозапуска при открытии»; видео, к которому пришли листанием, —
 * «Автозапуска при перелистывании».
 */
internal fun viewerAutoPlay(
    preferences: MediaPreferences,
    afterScroll: Boolean,
): Boolean = if (afterScroll) preferences.autoplay.afterScroll else preferences.autoplay.onOpen
