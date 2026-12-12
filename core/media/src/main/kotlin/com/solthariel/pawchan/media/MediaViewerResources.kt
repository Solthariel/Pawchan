package com.solthariel.pawchan.media

import coil3.ImageLoader
import com.solthariel.pawchan.media.video.VideoFileCache
import okhttp3.OkHttpClient

/** Borrowed resources: the app creator owns and closes them, not a viewer composition. */
data class MediaViewerResources(
    val imageLoader: ImageLoader,
    val contentClient: OkHttpClient,
    /** Скачанные целиком видео: повторное открытие того же ролика идёт без сети; null — кэша нет. */
    val videoCache: VideoFileCache? = null,
)
