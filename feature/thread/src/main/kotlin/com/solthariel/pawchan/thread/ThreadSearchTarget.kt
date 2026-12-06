package com.solthariel.pawchan.thread

/** Steps from [anchor] (see [threadSearchAnchor]) in list order, not by the result index; wraps at either end. */
internal fun threadSearchTarget(
    results: List<Long>,
    positions: Map<Long, Int>,
    anchor: Int,
    delta: Int,
): Long? {
    val ordered = results.mapNotNull { id -> positions[id]?.let { id to it } }.sortedBy { it.second }
    return if (delta > 0) {
        (ordered.firstOrNull { it.second > anchor } ?: ordered.firstOrNull())?.first
    } else {
        (ordered.lastOrNull { it.second < anchor } ?: ordered.lastOrNull())?.first
    }
}

/**
 * Where the next step starts: the running scroll's target, else the current match while it is still on screen,
 * else the first visible post.
 * A list that has reached its end cannot put the match on top, so the first visible post is then an earlier post
 * and counting from it would repeat the match or skip one.
 */
internal fun threadSearchAnchor(
    pending: Int?,
    current: Int?,
    currentShown: Boolean,
    firstVisible: Int,
): Int = pending ?: current?.takeIf { currentShown } ?: firstVisible

/** Index of the current match in a fresh run of the same search, or -1 when that post no longer matches. */
internal fun keptSearchIndex(
    previous: List<Long>,
    index: Int,
    next: List<Long>,
): Int = previous.getOrNull(index)?.let(next::indexOf) ?: -1
