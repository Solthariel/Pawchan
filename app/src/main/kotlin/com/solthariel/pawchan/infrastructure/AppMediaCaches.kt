package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.media.video.VideoFileCache
import com.solthariel.pawchan.threads.ThreadPreviewCache

/**
 * Кэши приложения, которые не относятся к загрузчикам изображений и миниатюр: превью ОП для «Тредов» и «Истории»
 * (в памяти) и скачанные видео просмотрщика (на диске). Живут столько же, сколько сетевой стек, и сбрасываются
 * вместе с остальным кэшем в «Очистить кэш».
 */
internal class AppMediaCaches(
    val previews: ThreadPreviewCache = ThreadPreviewCache(),
    val videos: VideoFileCache? = null,
) {
    /** Сбрасывает превью и удаляет сохранённые видео; false, если какое-то видео удалить не удалось. */
    fun clear(): Boolean {
        previews.clear()
        return videos?.clear() ?: true
    }
}
