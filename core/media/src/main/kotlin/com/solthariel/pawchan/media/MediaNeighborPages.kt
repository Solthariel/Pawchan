package com.solthariel.pawchan.media

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.solthariel.pawchan.media.video.VideoPosterFallback

/** The adjacent page is visible during dragging and settling, not replaced by a black jump. */
@Composable
internal fun MediaNeighborPages(
    navigation: MediaViewerNavigation,
    loader: ImageLoader,
    motion: ImageViewerMotion,
    pages: ViewerImagePages? = null,
) {
    val originals = pages?.originals ?: neighborOriginalsAllowed()
    navigation.previousItem?.let { MediaNeighborPage(it, loader, motion, -1, originals, pages) }
    navigation.nextItem?.let { MediaNeighborPage(it, loader, motion, 1, originals, pages) }
    // Страницу поймали во время доводки и листают дальше соседней: на экран выходят и следующие за ней.
    val window by remember(motion) { derivedStateOf { motion.pageWindow } }
    for (offset in window) {
        val item = if (offset in -1..1) null else navigation.neighbor(offset)
        if (item != null) key(offset) { MediaFarPage(item, loader, motion, offset) }
    }
}

@Composable
private fun MediaNeighborPage(
    item: MediaAttachmentUi,
    loader: ImageLoader,
    motion: ImageViewerMotion,
    offset: Int,
    originals: Boolean,
    pages: ViewerImagePages?,
) {
    val shift = Modifier.onPage(motion, offset)
    if (item.viewer == AttachmentViewer.VIDEO) {
        // Превью самого видео; пока его нет, на странице нейтральная заглушка, а не кадр другого ролика.
        MediaLoadingImage(
            item.thumbnailUrl?.let { resolvedMediaUrl(it) },
            loader,
            shift,
            fallback = { VideoPosterFallback() },
        )
        return
    }
    val url = if (originals) item.originalUrl else item.thumbnailUrl
    val resolved = url?.let { resolvedMediaUrl(it) }
    val painter = resolved?.let { pages?.painters?.get(it) }
    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().then(shift),
        )
        return
    }
    AsyncImage(
        model =
            rememberMediaImageRequest(
                resolved,
            ),
        imageLoader = loader,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().then(shift),
    )
}

/** Страница дальше соседней: только превью из списка; оригинал ради мелькнувшего файла не загружается. */
@Composable
private fun MediaFarPage(
    item: MediaAttachmentUi,
    loader: ImageLoader,
    motion: ImageViewerMotion,
    offset: Int,
) {
    MediaLoadingImage(
        item.thumbnailUrl?.let { resolvedMediaUrl(it) },
        loader,
        Modifier.onPage(motion, offset),
        fallback = { if (item.viewer == AttachmentViewer.VIDEO) VideoPosterFallback() },
    )
}

/** Страница стоит на своём месте в ряду и едет вместе с открытым файлом. */
private fun Modifier.onPage(
    motion: ImageViewerMotion,
    offset: Int,
): Modifier =
    graphicsLayer {
        translationX = motion.displacement.x + offset * motion.pageExtent
    }
