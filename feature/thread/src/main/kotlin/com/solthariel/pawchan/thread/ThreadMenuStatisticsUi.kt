package com.solthariel.pawchan.thread

import com.solthariel.pawchan.core.ui.formatByteSizeForUi

internal data class ThreadMenuStatisticsUi(
    val posts: String,
    val files: String,
    val size: String,
    val participants: String,
    /** null — удалённых постов нет, строка не показывается. */
    val deleted: String? = null,
    /** Скрытые вручную и правилами; строка видна всегда, в том числе с нулём. */
    val hidden: String = "0",
    /** Посты, из которых точечное правило вырезало кусок и которые остались видны; строка видна всегда. */
    val pointCuts: String = "0",
)

internal fun threadMenuStatistics(content: ThreadUiState.Content): ThreadMenuStatisticsUi {
    val size = formatByteSizeForUi(content.mediaBytes)
    val filters = content.presentation.contentFilters
    return ThreadMenuStatisticsUi(
        posts = content.posts.count { !it.metadata.changes.deleted }.toString(),
        files = content.files.toString(),
        size = size,
        participants =
            content.statistics.uniquePosters
                .takeIf { it > 0 }
                ?.toString() ?: "—",
        deleted =
            content.posts
                .count { it.metadata.changes.deleted }
                .takeIf { it > 0 }
                ?.toString(),
        hidden = hiddenPostCount(content).toString(),
        pointCuts = filters.pointCutPosts.toString(),
    )
}

/** Скрытые вручную или правилом, включая убранные из ленты (`omittedPosts`), без двойного счёта. */
internal fun hiddenPostCount(content: ThreadUiState.Content): Int =
    content.posts.count { it.metadata.hidden } + content.presentation.contentFilters.omittedPosts.size
