package com.solthariel.pawchan.threads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.VideoThumbnailBadge
import com.solthariel.pawchan.media.rememberMediaThumbnailOrigin
import com.solthariel.pawchan.media.thumbnail.DeferredThumbnail
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.media.visiblePostAttachments

internal data class ThreadPreviewContext(
    val loader: ThreadPreviewLoader,
    val thumbnails: ThumbnailLoading,
    val open: (List<MediaAttachmentUi>) -> Unit,
)

internal val LocalThreadPreviews = staticCompositionLocalOf<ThreadPreviewContext?> { null }

/** Размер строки и начало названия остаются прежними; само превью помещается в прежнюю колонку. */
@Composable
internal fun ThreadRowLeading(
    address: ThreadAddress,
    source: ThreadSourceUi,
    current: Boolean,
    pick: (() -> Unit)? = null,
) {
    val preview = LocalThreadPreviews.current
    if (preview == null) {
        ThreadSourceIcon(source, current)
        return
    }
    val loaded by produceState(preview.loader.peek(address), preview.loader, address) {
        value = preview.loader.load(address)
    }
    val attachments = loaded?.let { visiblePostAttachments(it) }.orEmpty()
    val first = attachments.firstOrNull()
    val click = pick ?: first?.let { { preview.open(attachments) } }
    val target = if (click == null) Modifier else Modifier.clickable(onClick = click)
    Box(Modifier.width(THREADS_LEADING_WIDTH).height(48.dp).then(target), contentAlignment = Alignment.CenterStart) {
        if (first == null) {
            PreviewPlaceholder()
        } else {
            val origin = rememberMediaThumbnailOrigin(first, preview.thumbnails, THREAD_PREVIEW_RADIUS)
            Box(
                Modifier
                    .size(THREAD_PREVIEW_SIZE)
                    .testTag("thread-preview-image")
                    .onGloballyPositioned(origin::place)
                    .clip(RoundedCornerShape(THREAD_PREVIEW_RADIUS))
                    .clickable {
                        if (pick != null) {
                            pick()
                        } else {
                            origin.capture(enabled = attachments.size == 1)
                            preview.open(attachments)
                        }
                    },
            ) {
                if (first.thumbnailUrl == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { PreviewPlaceholder() }
                } else {
                    DeferredThumbnail(first.thumbnailUrl, preview.thumbnails, first.fileName, Modifier.fillMaxSize())
                }
                if (first.viewer == AttachmentViewer.VIDEO) {
                    VideoThumbnailBadge(Modifier.align(Alignment.Center), compact = true)
                }
            }
        }
    }
}

@Composable
private fun PreviewPlaceholder() {
    Icon(
        painterResource(com.solthariel.pawchan.core.media.R.drawable.thumbnail_pending),
        contentDescription = null,
        modifier = Modifier.size(24.dp).testTag("thread-preview-placeholder"),
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
    )
}

/** Размер и скругление превью ОП в строке; такие же значки у быстрых вкладок, чтобы они читались одной сеткой. */
internal val THREAD_PREVIEW_SIZE = 32.dp
internal val THREAD_PREVIEW_RADIUS = 4.dp
