package com.solthariel.pawchan.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import com.solthariel.pawchan.core.ui.ModalScrimStrength
import com.solthariel.pawchan.core.ui.UnscaledInterface
import com.solthariel.pawchan.media.MediaViewerResources
import com.solthariel.pawchan.media.video.VideoViewer
import com.solthariel.pawchan.core.ui.FullScreenModalWindow as Dialog

/**
 * Источник (тред, каталог, галерея, превью) остаётся в композиции под просмотрщиком,
 * поэтому его прокрутка и поля не сбрасываются.
 */
@Composable
internal fun PreservedMediaContent(
    visible: Boolean,
    content: @Composable () -> Unit,
    viewer: @Composable () -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    Box(Modifier.fillMaxSize()) {
        holder.SaveableStateProvider(MEDIA_CONTENT_STATE_KEY) { content() }
        if (!visible) viewer()
    }
}

/**
 * Просмотрщик открывается в собственном окне поверх всех окон экрана
 * (галерея, превью постов, выбор вложений каталога), в отдельном диалоговом окне.
 */
@Composable
fun MediaContentHost(
    selection: MediaViewerSelection,
    mediaLoaders: MediaViewerResources,
    mediaSave: MediaSaveActions,
    onMenu: ((MediaMenuRequest) -> Unit)?,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    VideoRuntimeScope {
        val visibleSelection = rememberVisibleMediaSelection(selection)
        val attachment = visibleSelection.attachment
        val session = rememberViewerSession(visibleSelection)
        val navigation = session.navigation
        val origins = remember { MediaThumbnailOriginStore() }
        CompositionLocalProvider(LocalMediaThumbnailOrigin provides origins) {
            PreservedMediaContent(
                visible = attachment == null || attachment.viewer == AttachmentViewer.NONE,
                content = content,
                viewer = {
                    MediaViewerWindow(onClose) {
                        val chrome = remember { MediaChromeState() }
                        val initialSpeed = LocalMediaPreferences.current.startSpeed
                        val videoSpeed = remember { ViewerVideoSpeed(initialSpeed) }
                        MediaRotationScope {
                            CompositionLocalProvider(
                                LocalMediaChromeState provides chrome,
                                LocalViewerVideoSpeed provides videoSpeed,
                                LocalMediaPickerPlayback provides mediaSave.pickerPlayback,
                                LocalViewerAutoPlay provides session.autoPlay,
                                LocalViewerStartDelay provides session.startDelayMillis,
                            ) {
                                when (attachment?.viewer) {
                                    AttachmentViewer.IMAGE -> {
                                        MediaImageOpening(attachment) {
                                            ImageViewer(
                                                image = attachment,
                                                imageLoader = mediaLoaders.imageLoader,
                                                onDownload = { mediaSave.request(attachment) },
                                                onMenu = onMenu?.viewerMenu(attachment),
                                                onClose = onClose,
                                                navigation = navigation,
                                            )
                                        }
                                    }

                                    AttachmentViewer.VIDEO -> {
                                        MediaImageOpening(attachment) {
                                            VideoViewer(
                                                video = attachment,
                                                loaders = mediaLoaders,
                                                onDownload = { mediaSave.request(attachment) },
                                                onMenu = onMenu?.viewerMenu(attachment),
                                                onClose = onClose,
                                                navigation = navigation,
                                            )
                                        }
                                    }

                                    AttachmentViewer.NONE, null -> {}
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}

/** Each viewer has an independent lease of the application's bounded video pool. */
@Composable
private fun VideoRuntimeScope(content: @Composable () -> Unit) {
    val inheritedRuntime = com.solthariel.pawchan.media.video.LocalMediaVideoRuntime.current
    val fallback =
        remember {
            com.solthariel.pawchan.media.video
                .MediaVideoRuntime()
        }
    val runtime = inheritedRuntime ?: fallback
    androidx.compose.runtime.DisposableEffect(fallback) { onDispose { fallback.close() } }
    val pool = remember(runtime) { runtime.viewerPool() }
    CompositionLocalProvider(
        com.solthariel.pawchan.media.video.LocalMediaVideoRuntime provides runtime,
        com.solthariel.pawchan.media.video.LocalVideoSessionPool provides pool,
    ) {
        content()
    }
}

/** Системное затемнение и анимацию окна отключает само полноэкранное окно: фон и закрытие рисует просмотрщик. */
@Composable
internal fun MediaViewerWindow(
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        scrim = ModalScrimStrength.MEDIA,
        content = { UnscaledInterface(content) },
    )
}

internal val LocalMediaPickerPlayback =
    androidx.compose.runtime.staticCompositionLocalOf<MediaPickerPlayback?> { null }

private const val MEDIA_CONTENT_STATE_KEY = "media-underlying-content"

private fun ((MediaMenuRequest) -> Unit).viewerMenu(attachment: MediaAttachmentUi): (MediaViewerMenu) -> Unit =
    { menu -> this(MediaMenuRequest(attachment, MediaMenuPlace.VIEWER, menu)) }
