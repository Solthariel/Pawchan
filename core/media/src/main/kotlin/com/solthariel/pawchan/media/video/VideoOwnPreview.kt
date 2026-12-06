package com.solthariel.pawchan.media.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil3.ImageLoader
import com.solthariel.pawchan.media.ImageViewerMotion
import com.solthariel.pawchan.media.LocalOpeningOrigin
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaLoadingImage
import com.solthariel.pawchan.media.mediaTransform
import com.solthariel.pawchan.media.resolvedMediaUrl
import com.solthariel.pawchan.media.thumbnailKey

/**
 * Превью открытого видео на месте кадра, пока плеер не показал первый: вместо пустого затемнённого фона.
 * Это превью того же вложения по его адресу; оно едет, уменьшается и тает вместе со страницей.
 * Кадры плеера не сохраняются, поэтому при быстром листании на странице ролика не окажется картинка другого.
 */
@Composable
internal fun VideoOwnPreview(
    video: MediaAttachmentUi,
    loader: ImageLoader,
    motion: ImageViewerMotion,
    hasVideoOutput: Boolean,
    stage: VideoStage,
) {
    val gate = remember(motion) { VideoPreviewGate() }
    if (!gate.shows(hasVideoOutput, stage)) return
    // The thumbnail that flew in stays in place: the viewer's own copy may still be loading (the catalog picker
    // keeps its thumbnails elsewhere), and the gap showed only the dim between the opening and the first frame.
    val opening = LocalOpeningOrigin.current?.takeIf { it.key == video.thumbnailKey() }?.bitmap
    if (opening != null) {
        Image(
            bitmap = remember(opening) { opening.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier.fillMaxSize().mediaTransform(motion),
            contentScale = ContentScale.Fit,
        )
        return
    }
    MediaLoadingImage(video.thumbnailUrl?.let { resolvedMediaUrl(it) }, loader, Modifier.mediaTransform(motion))
}
