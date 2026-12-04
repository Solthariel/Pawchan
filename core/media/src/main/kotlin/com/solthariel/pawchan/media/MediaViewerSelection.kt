package com.solthariel.pawchan.media

import kotlin.math.max

data class MediaViewerSelection(
    val attachment: MediaAttachmentUi?,
    val items: List<MediaAttachmentUi>,
    val onSelect: (MediaAttachmentUi) -> Unit,
) {
    fun navigation(): MediaViewerNavigation {
        val index =
            items.indexOfFirst {
                attachment != null && it.originalUrl == attachment.originalUrl && it.id == attachment.id &&
                    it.source.ownerPostId == attachment.source.ownerPostId
            }
        val previous = items.getOrNull(index - 1)?.takeIf { index > 0 }
        val next = items.getOrNull(index + 1)?.takeIf { index >= 0 }
        return MediaViewerNavigation(
            previous = previous?.let { { onSelect(it) } },
            next = next?.let { { onSelect(it) } },
            position = if (index < 0) 1 else index + 1,
            total = if (index < 0) 1 else items.size,
            previousItem = previous,
            nextItem = next,
            group = MediaViewerGroup(items, onSelect),
        )
    }
}

data class MediaViewerGroup(
    val items: List<MediaAttachmentUi>,
    val onSelect: (MediaAttachmentUi) -> Unit,
)

data class MediaViewerNavigation(
    val previous: (() -> Unit)? = null,
    val next: (() -> Unit)? = null,
    val position: Int = 1,
    val total: Int = 1,
    val previousItem: MediaAttachmentUi? = null,
    val nextItem: MediaAttachmentUi? = null,
    val group: MediaViewerGroup? = null,
) {
    /** На сколько файлов назад можно уйти одним листанием; без группы только на соседний. */
    internal val before: Int get() = reach(previous, position - 1)

    /** На сколько файлов вперёд можно уйти одним листанием; без группы только на соседний. */
    internal val after: Int get() = reach(next, total - position)

    /** Файл на странице [offset] относительно открытого; null, если такой страницы нет. */
    internal fun neighbor(offset: Int): MediaAttachmentUi? =
        when (offset) {
            -1 -> previousItem
            1 -> nextItem
            else -> group?.items?.getOrNull(position - 1 + offset)
        }

    /** Переход на [steps] файлов: на соседний готовым действием, дальше выбором файла в группе. */
    internal fun turn(steps: Int): (() -> Unit)? =
        when (steps) {
            0 -> null
            1 -> next
            -1 -> previous
            else -> group?.let { all -> neighbor(steps)?.let { item -> { all.onSelect(item) } } }
        }

    private fun reach(
        action: (() -> Unit)?,
        files: Int,
    ): Int =
        when {
            action == null -> 0
            group == null -> 1
            else -> max(1, files)
        }
}
