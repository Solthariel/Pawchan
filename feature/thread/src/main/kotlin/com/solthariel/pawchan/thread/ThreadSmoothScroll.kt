package com.solthariel.pawchan.thread

import androidx.compose.foundation.lazy.LazyListState

/**
 * A post within about a screen of the visible ones scrolls there smoothly; a farther post is reached in one jump.
 * The old "jump next to it, then animate the rest" showed two moves and flashed posts that never loaded.
 */
internal suspend fun LazyListState.scrollToThreadPost(index: Int) {
    val info = layoutInfo
    if (index < 0 || info.totalItemsCount == 0) return
    val target = index.coerceAtMost(info.totalItemsCount - 1)
    val visible = info.visibleItemsInfo
    if (visible.isNotEmpty() && !threadPostIsNear(target, visible.first().index, visible.last().index)) {
        scrollToItem(target)
        return
    }
    val remaining = layoutInfo.totalItemsCount
    if (remaining > 0) animateScrollToItem(target.coerceAtMost(remaining - 1))
}

/** Near means no farther from the visible posts than the number of posts that fit on the screen. */
internal fun threadPostIsNear(
    target: Int,
    firstVisible: Int,
    lastVisible: Int,
): Boolean {
    val span = lastVisible - firstVisible + 1
    return target in (firstVisible - span)..(lastVisible + span)
}
