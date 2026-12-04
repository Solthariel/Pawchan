package com.solthariel.pawchan.media.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import coil3.ImageLoader
import com.solthariel.pawchan.media.ImageViewerMotion
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaLoadingImage
import com.solthariel.pawchan.media.mediaTransform
import com.solthariel.pawchan.media.resolvedMediaUrl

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
    MediaLoadingImage(video.thumbnailUrl?.let { resolvedMediaUrl(it) }, loader, Modifier.mediaTransform(motion))
}
