package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.filter.ContentFilterHit

internal data class FilteredThreadPosts(
    val posts: List<ThreadPostUi>,
    val hits: List<ContentFilterHit>,
    val omitted: Map<Long, ThreadPostUi>,
    /** Posts shown with a piece cut out by a point rule: not hidden, so not in [matchedCount]. */
    val pointCuts: Int = 0,
) {
    val matchedCount: Int get() = omitted.size + posts.count { it.metadata.contentFilterLabel != null }
}
