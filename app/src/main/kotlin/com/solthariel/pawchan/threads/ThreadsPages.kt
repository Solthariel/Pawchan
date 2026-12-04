package com.solthariel.pawchan.threads

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import kotlinx.coroutines.flow.first

/** Вкладки экрана «Треды» и их пейджер; [peek] временно показывает скрытый список, выбранный в ⋮. */
internal class ThreadsPages(
    val tabs: List<ThreadsHubItem>,
    val pager: PagerState,
    val peek: (ThreadsHubItem) -> Unit,
)

/**
 * Скрытый список из ⋮ встаёт последней вкладкой и сразу открывается. Он остаётся, пока на нём стоят:
 * уход на другую вкладку убирает его с переключателя, сама настройка «Отображение списков» не меняется.
 */
@Composable
internal fun rememberThreadsPages(layout: NavigationLayout): ThreadsPages {
    var peeked by rememberSaveable { mutableStateOf<ThreadsHubItem?>(null) }
    val tabs = threadsTabsWith(layout, peeked)
    val pager = rememberPagerState { tabs.size }
    val temporary = peeked?.takeIf { it in tabs && it !in threadsTabs(layout) }
    LaunchedEffect(temporary) {
        if (temporary != null) {
            val page = tabs.lastIndex
            pager.scrollToPage(page)
            snapshotFlow { pager.currentPage != page && !pager.isScrollInProgress }.first { it }
        }
        peeked = null
    }
    return ThreadsPages(tabs, pager) { peeked = it }
}
