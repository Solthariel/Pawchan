package com.solthariel.pawchan.media.video

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Rational
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.solthariel.pawchan.core.media.R
import com.solthariel.pawchan.domain.model.MediaDimensions
import com.solthariel.pawchan.media.MediaAttachmentUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Что передаёт просмотрщик окну PiP: саму играющую сессию (без переоткрытия и перемотки).
 * [onShown] закрывает просмотрщик, когда окно PiP уже на экране.
 */
internal class VideoPipRequest(
    val attachment: MediaAttachmentUi,
    val session: VideoPlaybackSession,
    val dimensions: MediaDimensions?,
    val onShown: () -> Unit,
    val access: VideoPrivacyAccess? = null,
)

/** Открытое окно PiP: [replace] ставит в него другое видео и сообщает, получилось ли. */
internal fun interface VideoPipWindow {
    fun replace(request: VideoPipRequest): Boolean
}

/** Где продолжить файл после PiP: позиция, игрался ли он и скорость. */
internal data class VideoPipResume(
    val position: Long,
    val playing: Boolean,
    val speed: VideoSpeed,
)

/** Развёрнутое окно PiP: просмотрщик снова открывается на этом файле. */
internal data class VideoPipReturn(
    val attachment: MediaAttachmentUi,
    val atMillis: Long = SystemClock.elapsedRealtime(),
) {
    val fresh: Boolean
        get() = SystemClock.elapsedRealtime() - atMillis < RETURN_EXPIRY_MS
}

/** Передача между просмотрщиком и окном PiP внутри одного процесса. */
internal class VideoPipHandoff : AutoCloseable {
    @Volatile var pending: VideoPipRequest? = null

    /** Открытое окно, если оно есть: следующее видео идёт в него, а не в новое окно. */
    @Volatile var window: VideoPipWindow? = null

    /** Позиция, на которой закрыли PiP: просмотрщик того же файла продолжит с неё. */
    @Volatile private var resume: Pair<String, VideoPipResume>? = null

    val returning = MutableStateFlow<VideoPipReturn?>(null)

    /** Нужен только для срока возврата: до первого возврата объект не трогает Android. */
    private val handler = lazy { Handler(Looper.getMainLooper()) }
    private val main by handler
    private var parked: VideoPlaybackSession? = null
    private val expire =
        Runnable {
            parked?.let { player ->
                remember(player.url, VideoPipResume(player.status.value.position, false, player.sound.value.speed))
                player.close()
            }
            parked = null
        }

    /** true: видео ушло в уже открытое окно. Иначе запрос остаётся в [pending] ждать новое окно. */
    fun offer(request: VideoPipRequest): Boolean {
        if (window?.replace(request) == true) return true
        pending = request
        return false
    }

    /** Развёрнутое окно PiP оставляет сессию просмотрщику; не подхваченная вовремя закрывается. */
    fun park(session: VideoPlaybackSession) {
        main.removeCallbacks(expire)
        parked?.takeIf { it !== session }?.close()
        parked = session
        main.postDelayed(expire, RETURN_EXPIRY_MS)
    }

    fun adopt(url: String): VideoPlaybackSession? {
        val session = parked?.takeIf { it.url == url } ?: return null
        main.removeCallbacks(expire)
        parked = null
        session.inPip = false
        return session
    }

    fun remember(
        url: String,
        state: VideoPipResume,
    ) {
        resume = url to state
    }

    fun takeResume(url: String): VideoPipResume? {
        val saved = resume?.takeIf { it.first == url } ?: return null
        resume = null
        return saved.second
    }

    override fun close() {
        if (handler.isInitialized()) main.removeCallbacks(expire)
        parked?.close()
        parked = null
        pending?.session?.inPip = false
        pending = null
        window = null
        resume = null
        returning.value = null
    }
}

/**
 * Хост просмотрщика текущего экрана подхватывает возврат из PiP: открывает тот же файл
 * (из списка экрана, если он там есть, иначе один этот файл).
 */
@Composable
internal fun BindVideoPipReturn(
    items: List<MediaAttachmentUi>,
    onSelect: (MediaAttachmentUi) -> Unit,
) {
    val currentItems by rememberUpdatedState(items)
    val currentSelect by rememberUpdatedState(onSelect)
    val access = LocalVideoPrivacyAccess.current
    val handoff = LocalMediaVideoRuntime.current?.handoff ?: return
    LaunchedEffect(access, handoff) {
        combine(handoff.returning, access?.changes ?: flowOf(true)) { request, allowed -> request to allowed }
            .collect { (request, allowed) ->
                if (!allowed || access?.isAllowed() == false || request == null) return@collect
                if (handoff.returning.compareAndSet(request, null) && request.fresh) {
                    val attachment = request.attachment
                    currentSelect(currentItems.firstOrNull { it.originalUrl == attachment.originalUrl } ?: attachment)
                }
            }
    }
}

internal fun Context.canUsePip(): Boolean = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

internal fun Context.launchVideoPip(
    request: VideoPipRequest,
    handoff: VideoPipHandoff,
) {
    if (handoff.offer(request)) return
    try {
        startActivity(
            Intent(this, VideoPipActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    } catch (_: ActivityNotFoundException) {
        request.restoreAfterLaunchFailure(this, handoff)
    } catch (_: SecurityException) {
        request.restoreAfterLaunchFailure(this, handoff)
    } catch (_: IllegalStateException) {
        request.restoreAfterLaunchFailure(this, handoff)
    }
}

private fun VideoPipRequest.restoreAfterLaunchFailure(
    context: Context,
    handoff: VideoPipHandoff,
) {
    if (handoff.pending === this) handoff.pending = null
    session.inPip = false
    Toast.makeText(context, R.string.video_pip_failed, Toast.LENGTH_SHORT).show()
}

/** Ratios are checked and clamped before constructing Android's PiP Rational. */
internal fun MediaDimensions?.pipAspect(actual: Double? = null): Rational {
    val ratio = videoPipAspect(actual, this?.width, this?.height)
    return Rational((ratio * ASPECT_SCALE).toInt(), ASPECT_SCALE)
}

private const val ASPECT_SCALE = 10_000
private const val RETURN_EXPIRY_MS = 30_000L

/** The permission is checked both while binding UI and again when the user clicks. */
@Composable
internal fun rememberVideoPip(
    video: MediaAttachmentUi,
    player: VideoPlaybackSession,
    onClose: () -> Unit,
): (() -> Unit)? {
    val context = LocalContext.current
    val access = LocalVideoPrivacyAccess.current
    val pipAllowed = LocalVideoPipAllowed.current
    val handoff = LocalMediaVideoRuntime.current?.handoff
    val host = context.applicationContext as? MediaVideoHost
    val sameOwner = handoff != null && host?.mediaVideoRuntime?.handoff === handoff
    val available = sameOwner && pipAllowed && access?.isAllowed() != false && context.canUsePip()
    val currentClose by rememberUpdatedState(onClose)
    return remember(video, player, context, access, handoff, available) {
        if (handoff != null && available) {
            {
                if (access?.isAllowed() != false) {
                    player.inPip = true
                    val request = VideoPipRequest(video, player, video.dimensions, { currentClose() }, access)
                    context.launchVideoPip(request, handoff)
                }
            }
        } else {
            null
        }
    }
}
