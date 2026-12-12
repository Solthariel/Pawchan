package com.solthariel.pawchan.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.solthariel.pawchan.catalog.CatalogAttachmentPicker
import com.solthariel.pawchan.catalog.CatalogAttachmentSession
import com.solthariel.pawchan.core.ui.FastScrollGesture
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.infrastructure.media.MediaContextMenuHost
import com.solthariel.pawchan.infrastructure.media.MediaMenuTargets
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaContentHost
import com.solthariel.pawchan.media.MediaMenuRequest
import com.solthariel.pawchan.media.MediaViewerSelection
import com.solthariel.pawchan.media.rememberMediaSaveActions
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.media.viewerItems
import com.solthariel.pawchan.threads.LocalThreadPreviews
import com.solthariel.pawchan.threads.ThreadPreviewContext
import com.solthariel.pawchan.threads.ThreadPreviewLoader
import com.solthariel.pawchan.workspace.LocalWorkspace

/** Тот же выбор файлов и просмотрщик, что и в каталоге. */
@Composable
internal fun ThreadPreviewHost(
    enabled: Boolean,
    dependencies: AppDependencies,
    onThread: (ThreadAddress) -> Unit,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val history = LocalWorkspace.current?.controller?.history
    val loader =
        remember(history, dependencies.threadRepository, dependencies.mediaLoaders.caches.previews) {
            ThreadPreviewLoader(history, dependencies.threadRepository, dependencies.mediaLoaders.caches.previews)
        }
    val thumbnails =
        remember(dependencies.mediaLoaders.thumbnailLoader) {
            ThumbnailLoading(dependencies.mediaLoaders.thumbnailLoader, FastScrollGesture())
        }
    val session = remember { CatalogAttachmentSession() }
    var selected by remember { mutableStateOf<MediaAttachmentUi?>(null) }
    var group by remember { mutableStateOf<List<MediaAttachmentUi>>(emptyList()) }
    var menu by remember { mutableStateOf<MediaMenuRequest?>(null) }
    val save = rememberMediaSaveActions(dependencies.mediaLoaders.mediaDownloadQueue)
    val open: (MediaAttachmentUi) -> Unit = { file ->
        if (file.viewer == AttachmentViewer.NONE) save.request(file) else selected = file
    }
    val previewContext =
        ThreadPreviewContext(loader, thumbnails) { files ->
            group = files.viewerItems()
            session.openOrChoose(files, open)
        }
    BackHandler(enabled = selected != null) { selected = null }
    MediaContentHost(
        selection = MediaViewerSelection(selected, group) { selected = it },
        mediaLoaders = dependencies.mediaLoaders.viewer,
        mediaSave = save,
        onMenu = { menu = it },
        onClose = { selected = null },
    ) {
        CompositionLocalProvider(LocalThreadPreviews provides previewContext) {
            content()
            ThreadPreviewPicker(session, dependencies.mediaLoaders.imageLoader, open)
        }
    }
    MediaContextMenuHost(
        request = menu,
        loaders = dependencies.mediaLoaders,
        save = save,
        onNotice = {},
        targets =
            MediaMenuTargets(openThread = { file ->
                file.source.origin
                    ?.threadAddress
                    ?.let(onThread)
            }),
        onClose = { menu = null },
    )
}

/** Выбор вложения получает тот же источник анимации, что и просмотрщик. */
@Composable
private fun ThreadPreviewPicker(
    session: CatalogAttachmentSession,
    imageLoader: coil3.ImageLoader,
    open: (MediaAttachmentUi) -> Unit,
) {
    if (session.visible) {
        CatalogAttachmentPicker(
            attachments = requireNotNull(session.choices),
            imageLoader = imageLoader,
            onDismiss = session::dismiss,
            onSelected = { session.select(it, open) },
        )
    }
}
