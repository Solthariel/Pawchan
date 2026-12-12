package com.solthariel.pawchan.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaGallery
import com.solthariel.pawchan.media.MediaGalleryActions
import com.solthariel.pawchan.media.MediaMenuRequest
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun ThreadScreenDialogs(
    content: ThreadUiState.Content,
    tools: ThreadToolsState,
    bindings: ThreadDialogBindings,
    gallery: ThreadGalleryBindings,
    onOpen: (MediaAttachmentUi) -> Unit,
) {
    val close = { tools.dialog = ThreadDialog.NONE }
    when (tools.dialog) {
        ThreadDialog.NONE -> {}

        ThreadDialog.APPEARANCE -> {
            ThreadAppearanceDialog(bindings.appearance, bindings.onAppearance, close)
        }

        ThreadDialog.GALLERY -> {
            MediaGallery(
                content.presentation.gallery,
                bindings.thumbnails,
                MediaGalleryActions(close, onOpen, gallery.onMenu, gallery.onDownloadAll, gallery.onFavoriteAll),
                gallery.session,
            )
        }

        ThreadDialog.ARCHIVE -> {
            bindings.archive.copyDialog(content.address, close)
        }

        ThreadDialog.ARHIVACH -> {
            val address = content.address
            if (address != null) {
                bindings.archive.external
                    ?.submitDialog
                    ?.invoke(address, close)
            }
        }

        ThreadDialog.HIDDEN_RULES -> {
            bindings.hiddenRules?.let {
                HiddenPostRulesDialog(it, content.autohideCount(), LocalOpenAutohide.current, close)
            }
        }

        ThreadDialog.REPORT -> {
            bindings.reports?.let { ReportDialogHost(it, content, tools) }
        }
    }
}

/** Жалоба уходит только на живые посты; когда принято всё, окно закрывается, выбор снимается, итог в плашке. */
@Composable
private fun ReportDialogHost(
    controller: ThreadReportController,
    content: ThreadUiState.Content,
    tools: ThreadToolsState,
) {
    val res = LocalResources.current
    val close = { tools.dialog = ThreadDialog.NONE }
    val deleted = content.posts.filter { it.metadata.changes.deleted }.mapTo(hashSetOf()) { it.id }
    val targets = reportTargets(tools.reportTargets ?: tools.selected, deleted)
    if (targets.isEmpty()) {
        LaunchedEffect(Unit) {
            tools.clearSelection()
            tools.reportTargets = null
            tools.notice = res.getString(L.ui_no_posts_to_report)
            close()
        }
        return
    }
    ThreadReportDialog(
        controller,
        targets,
        onSent = { sent ->
            tools.clearSelection()
            tools.reportTargets = null
            tools.notice = res.getString(L.ui_sent, sent)
            close()
        },
        onClose = close,
    )
}

internal data class ThreadGalleryBindings(
    val session: com.solthariel.pawchan.media.MediaGallerySession,
    val onMenu: (MediaMenuRequest) -> Unit,
    val onDownloadAll: (List<MediaAttachmentUi>) -> Unit,
    val onFavoriteAll: ((List<MediaAttachmentUi>) -> Unit)? = null,
)
