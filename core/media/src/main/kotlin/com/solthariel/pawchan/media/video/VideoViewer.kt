package com.solthariel.pawchan.media.video

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.ModalScrimStrength
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.ImageViewerMotion
import com.solthariel.pawchan.media.LocalMediaChromeState
import com.solthariel.pawchan.media.LocalMediaPreferences
import com.solthariel.pawchan.media.LocalViewerAutoPlay
import com.solthariel.pawchan.media.LocalViewerVideoSpeed
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaBackdrop
import com.solthariel.pawchan.media.MediaChromeState
import com.solthariel.pawchan.media.MediaNeighborPages
import com.solthariel.pawchan.media.MediaToolbar
import com.solthariel.pawchan.media.MediaViewerChrome
import com.solthariel.pawchan.media.MediaViewerMenu
import com.solthariel.pawchan.media.MediaViewerNavigation
import com.solthariel.pawchan.media.MediaViewerResources
import com.solthariel.pawchan.media.metadata.videoMetadataSource
import com.solthariel.pawchan.media.preloadAllowed
import com.solthariel.pawchan.media.resolvedMediaUrl
import kotlinx.coroutines.delay

@Composable
internal fun VideoViewer(
    video: MediaAttachmentUi,
    loaders: MediaViewerResources,
    onDownload: () -> Unit,
    onMenu: ((MediaViewerMenu) -> Unit)?,
    onClose: () -> Unit,
    navigation: MediaViewerNavigation = MediaViewerNavigation(),
) {
    val localSource =
        resolvedMediaUrl(video.originalUrl)
    val context = LocalContext.current
    // Возврат из PiP подхватывает ту же играющую сессию: без переоткрытия, перемотки и чёрного кадра.
    val runtime = requireNotNull(LocalMediaVideoRuntime.current)
    val pool = requireNotNull(LocalVideoSessionPool.current)
    val adopted = remember(localSource, runtime) { runtime.handoff.adopt(localSource) }
    // Открытое заранее или недавно покинутое видео берётся из запаса: без нового открытия и чёрной паузы.
    val pooled = remember(localSource, pool) { if (adopted == null) pool.take(localSource) else null }
    val player =
        remember(localSource, runtime, pool) {
            adopted ?: pooled?.first ?: ownedVideoSession(
                videoEngine(context.applicationContext, loaders.contentClient, context.cacheDir, loaders.videoCache),
                localSource,
                runtime.sound,
            )
        }
    val speedMemory = LocalViewerVideoSpeed.current
    DisposableEffect(player, speedMemory) {
        speedMemory?.applyTo(player, adopted != null)
        onDispose { }
    }
    BindVideoSessionDiagnostics(video, player, videoSessionOrigin(adopted, pooled))
    val status by key(player) { player.status.collectAsStateWithLifecycle() }
    BindVideoPlaybackLifecycle(
        player,
        adopted = adopted != null,
        pooled = pooled?.second,
        autoPlay = LocalViewerAutoPlay.current,
    )
    BindVideoCompletion(player, status)
    BindNextVideoPreload(navigation.nextItem, loaders, ready = status.stage == VideoStage.READY)
    val onPip = rememberVideoPip(video, player, onClose)
    key(player) {
        VideoSurface(
            player = player,
            video = video,
            navigation = navigation,
            state = status,
            actions =
                VideoSurfaceActions(
                    imageLoader = loaders.imageLoader,
                    onRetry = {
                        player.retry()
                    },
                    onDownload = onDownload,
                    onMenu = onMenu,
                    onClose = onClose,
                    onPip = onPip,
                ),
        )
    }
}

@Composable
internal fun VideoSurface(
    player: VideoPlaybackSession,
    video: MediaAttachmentUi,
    state: VideoPlaybackStatus,
    actions: VideoSurfaceActions,
    navigation: MediaViewerNavigation,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val seekColors = MaterialTheme.colorScheme
    val chrome = LocalMediaChromeState.current ?: remember { MediaChromeState() }
    val motion = remember(player, video.id, video.source.ownerPostId) { ImageViewerMotion(scope, context, chrome) }
    DisposableEffect(motion) { onDispose { motion.stop() } }
    val chromeActivity = rememberVideoChromeActivity(motion, state)
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .videoChromeActivity(chromeActivity)
                .clipToBounds()
                .graphicsLayer { alpha = motion.windowAlpha },
    ) {
        MediaBackdrop(motion, opacity = ModalScrimStrength.MEDIA.alpha())
        MediaNeighborPages(navigation, actions.imageLoader, motion)
        val hasFrame by player.hasVideoOutput.collectAsStateWithLifecycle()
        // Под поверхностью, которая до первого кадра прозрачна: кадр сменяет превью без пустого фона между ними.
        VideoOwnPreview(video, actions.imageLoader, motion, hasFrame, state.stage)
        // при скрытых панелях «Обновить» появляется в самом меню.
        val metadata = remember(player, video.byteSize) { videoMetadataSource(player, video.byteSize) }
        val menu = { anchored: Boolean ->
            val hidden = !motion.controlsVisible
            actions.onMenu?.invoke(
                MediaViewerMenu(
                    onRefresh = actions.onRetry.takeIf { hidden },
                    softwareDecoder = state.software,
                    onSoftwareDecoder = { player.setSoftware(!state.software) },
                    onPip = actions.onPip,
                    metadata = metadata,
                    anchored = anchored,
                ),
            )
            Unit
        }
        VideoGestureSurface(player, video, motion, navigation, actions.onClose) { menu(false) }
        VideoStateOverlay(state, onRetry = actions.onRetry)
        val frameAspect = videoFrameAspect(state, video)
        val follow = Modifier.followingVideo(motion)
        VideoEdgeProgress(state, motion.controlsVisible, frameAspect, follow, rememberVideoSpeed(player))
        MediaViewerChrome(
            motion,
            // Ошибка загрузки не убирает кнопки, время и переход к соседним вложениям.
            bottom = { VideoPlaybackPanel(player, navigation, seekColors) },
            blackChrome = true,
        ) {
            MediaToolbar(
                video,
                navigation,
                actions.onClose,
                actions.onDownload,
                actions.onRetry,
                onMore = actions.onMenu?.let { { menu(true) } },
            )
        }
    }
}

internal data class VideoSurfaceActions(
    val imageLoader: coil3.ImageLoader,
    val onRetry: () -> Unit,
    val onDownload: () -> Unit,
    val onMenu: ((MediaViewerMenu) -> Unit)?,
    val onClose: () -> Unit,
    val onPip: (() -> Unit)?,
)

/** Следующее видео открывается, когда текущее уже готово: оно не отнимает сеть у того, что смотрят. */
@Composable
private fun BindNextVideoPreload(
    next: MediaAttachmentUi?,
    loaders: MediaViewerResources,
    ready: Boolean,
) {
    val context = LocalContext.current.applicationContext
    val enabled = preloadAllowed(LocalMediaPreferences.current.preloadVideo)
    val runtime = requireNotNull(LocalMediaVideoRuntime.current)
    val pool = requireNotNull(LocalVideoSessionPool.current)
    // Low-RAM phones should not keep a second mpv decoder and network stream alive.
    val lowRam =
        remember(context) {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice ?: true
        }
    val url = next?.takeIf { it.viewer == AttachmentViewer.VIDEO }?.let { resolvedMediaUrl(it.originalUrl) }
    LaunchedEffect(url, ready, enabled, lowRam, pool, runtime) {
        val preloadUrl = url ?: return@LaunchedEffect
        if (!ready || !enabled || lowRam) return@LaunchedEffect
        delay(PRELOAD_DELAY_MS)
        pool.preload(preloadUrl) {
            ownedVideoSession(
                videoEngine(context, loaders.contentClient, context.cacheDir, loaders.videoCache),
                preloadUrl,
                runtime.sound,
            )
        }
    }
}

private const val PRELOAD_DELAY_MS = 500L

private fun videoSessionOrigin(
    adopted: VideoPlaybackSession?,
    pooled: Pair<VideoPlaybackSession, Boolean>?,
): String =
    when {
        adopted != null -> "pip"
        pooled != null -> "pool"
        else -> "new"
    }
