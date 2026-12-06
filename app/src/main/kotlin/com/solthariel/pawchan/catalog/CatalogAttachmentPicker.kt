package com.solthariel.pawchan.catalog

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil3.BitmapImage
import coil3.ImageLoader
import coil3.compose.SubcomposeAsyncImage
import com.solthariel.pawchan.core.ui.ModalScrimStrength
import com.solthariel.pawchan.core.ui.modalLayerSurface
import com.solthariel.pawchan.media.AttachmentCaption
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.BindAttachmentImagePreload
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.VideoThumbnailBadge
import com.solthariel.pawchan.media.calculateAttachmentGridMetrics
import com.solthariel.pawchan.media.rememberMediaThumbnailOrigin
import com.solthariel.pawchan.media.thumbnail.LocalThumbnailLoader
import com.solthariel.pawchan.core.ui.ModalWindow as Dialog

@Composable
internal fun CatalogAttachmentPicker(
    attachments: List<MediaAttachmentUi>,
    imageLoader: ImageLoader,
    onDismiss: () -> Unit,
    onSelected: (MediaAttachmentUi) -> Unit,
    onLongPress: (MediaAttachmentUi) -> Unit = {},
) {
    BindAttachmentImagePreload(attachments, imageLoader)
    Dialog(
        onDismissRequest = onDismiss,
        strength = ModalScrimStrength.MEDIA,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dismissInteraction = remember { MutableInteractionSource() }
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ).systemBarsPadding()
                    .padding(PICKER_SCREEN_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            val metrics =
                calculateAttachmentGridMetrics(
                    itemCount = attachments.size,
                    availableWidth = maxWidth.value,
                    availableHeight = maxHeight.value,
                    maximumCellSize = PICKER_MAX_CELL_SIZE.value,
                    gap = PICKER_GAP.value,
                )
            val cellSize = metrics.cellSize.dp
            val rowWidth = cellSize * ATTACHMENT_GRID_COLUMNS.toFloat() + PICKER_GAP
            Column(Modifier.modalLayerSurface(), verticalArrangement = Arrangement.spacedBy(PICKER_GAP)) {
                attachments.chunked(ATTACHMENT_GRID_COLUMNS).forEach { rowAttachments ->
                    Row(
                        modifier = Modifier.width(rowWidth),
                        horizontalArrangement = Arrangement.spacedBy(PICKER_GAP),
                    ) {
                        rowAttachments.forEach { attachment ->
                            CatalogAttachmentCell(
                                attachment = attachment,
                                imageLoader = imageLoader,
                                cellSize = cellSize,
                                onSelected = onSelected,
                                onLongPress = onLongPress,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogAttachmentCell(
    attachment: MediaAttachmentUi,
    imageLoader: ImageLoader,
    cellSize: Dp,
    onSelected: (MediaAttachmentUi) -> Unit,
    onLongPress: (MediaAttachmentUi) -> Unit,
) {
    val origin = rememberMediaThumbnailOrigin(attachment, LocalThumbnailLoader.current, PICKER_CORNER_RADIUS)
    var displayedBitmap by remember(attachment.thumbnailUrl) { mutableStateOf<Bitmap?>(null) }
    Box(
        modifier =
            Modifier
                .size(cellSize)
                .onGloballyPositioned(origin::place)
                .clip(RoundedCornerShape(PICKER_CORNER_RADIUS))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(
                    onClick = {
                        origin.capture(bitmap = displayedBitmap)
                        onSelected(attachment)
                    },
                    onLongClick = { onLongPress(attachment) },
                ),
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = attachment.thumbnailUrl,
            imageLoader = imageLoader,
            contentDescription = attachment.fileName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onLoading = { displayedBitmap = null },
            onError = { displayedBitmap = null },
            onSuccess = { displayedBitmap = (it.result.image as? BitmapImage)?.bitmap },
        )
        if (attachment.viewer == AttachmentViewer.VIDEO) {
            VideoThumbnailBadge()
        }
        CatalogAttachmentMetadata(
            attachment = attachment,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
private fun CatalogAttachmentMetadata(
    attachment: MediaAttachmentUi,
    modifier: Modifier = Modifier,
) {
    AttachmentCaption(attachment, modifier)
}

private const val ATTACHMENT_GRID_COLUMNS = 2
private val PICKER_MAX_CELL_SIZE = 120.dp
private val PICKER_GAP = 8.dp
private val PICKER_SCREEN_PADDING = 16.dp
private val PICKER_CORNER_RADIUS = 3.dp
