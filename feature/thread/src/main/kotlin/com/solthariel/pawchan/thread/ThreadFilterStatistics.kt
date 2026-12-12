package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.filter.ContentFilterEngine
import com.solthariel.pawchan.domain.filter.ContentFilterHit
import com.solthariel.pawchan.domain.filter.ContentFilterRule
import com.solthariel.pawchan.domain.filter.ContentFilterStatisticsRepository
import com.solthariel.pawchan.domain.filter.withoutMatches
import com.solthariel.pawchan.domain.model.ThreadAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal fun ThreadUiState.Content.filteredThreadPosts(
    engine: ContentFilterEngine,
    revealed: Set<Long>,
    showHiddenPosts: Boolean,
    hideSagePosts: Boolean,
): FilteredThreadPosts {
    val thread = requireNotNull(address)
    val hits = mutableListOf<ContentFilterHit>()
    val omitted = mutableMapOf<Long, ThreadPostUi>()
    var pointCuts = 0
    val filtered =
        posts.mapNotNull { post ->
            val verdict = post.verdict(engine, thread, PostFilterScope(id, revealed, hideSagePosts))
            verdict.hit?.let { hits += it }
            if (verdict.pointCut) pointCuts++
            if (!showHiddenPosts && verdict.autoHidden && !post.metadata.hidden) {
                omitted[post.id] = verdict.post
                null
            } else {
                verdict.post
            }
        }
    return FilteredThreadPosts(filtered, hits, omitted, pointCuts)
}

/** What the filters decided about one post: how to show it, the statistics hit it earns, whether a rule hid it. */
private class PostVerdict(
    val post: ThreadPostUi,
    val hit: ContentFilterHit?,
    val autoHidden: Boolean,
    /** A point rule cut a piece out of the post and the post is still shown. */
    val pointCut: Boolean = false,
)

/** The thread-wide facts a verdict depends on: the opening post, the posts the reader revealed, the sage setting. */
private class PostFilterScope(
    val openingId: Long,
    val revealed: Set<Long>,
    val hideSagePosts: Boolean,
) {
    fun sageHides(post: ThreadPostUi) = hideSagePosts && post.id != openingId && post.sage && post.id !in revealed
}

private fun ThreadPostUi.verdict(
    engine: ContentFilterEngine,
    thread: ThreadAddress,
    scope: PostFilterScope,
): PostVerdict {
    val opening = id == scope.openingId
    val matched = if (opening) null else engine.comment(thread.board, document.plainText, thread.thread.value)
    // Точечное правило только режет текст и никогда не скрывает пост, даже если текста не осталось:
    // картинки и ответы на месте, карточка остаётся в ленте.
    val point =
        takeIf { matched == null && !metadata.hidden && id !in scope.revealed }
            ?.pointCut(engine, thread, opening)
    val rule = matched
    val hiddenByRule = rule != null && id !in scope.revealed
    val hiddenBySage = scope.sageHides(this)
    val hit =
        when {
            hiddenByRule && !metadata.hidden -> ContentFilterHit(requireNotNull(rule).id, thread, id, false)
            point != null -> ContentFilterHit(point.rule.id, thread, id, opening)
            else -> null
        }
    val label = rule?.label?.takeIf { hiddenByRule } ?: "sage".takeIf { hiddenBySage }
    val autoHidden = hiddenByRule || hiddenBySage
    val marked =
        (point?.post ?: this).withVisibility(
            hidden = metadata.hidden || autoHidden,
            label = label,
            ruleId = rule?.id?.takeIf { hiddenByRule },
        )
    return PostVerdict(marked, hit, autoHidden, pointCut = point != null && !autoHidden)
}

private fun ThreadPostUi.withVisibility(
    hidden: Boolean,
    label: String?,
    ruleId: String?,
): ThreadPostUi =
    copy(
        metadata =
            metadata.copy(
                visibility =
                    ThreadPostVisibility(hidden = hidden, contentFilterLabel = label, contentFilterId = ruleId),
            ),
    )

/** [post] is the cut post; it stays in the feed even when nothing readable is left of its text. */
internal data class ThreadPointCut(
    val rule: ContentFilterRule,
    val post: ThreadPostUi,
)

private fun ThreadPostUi.pointCut(
    engine: ContentFilterEngine,
    thread: ThreadAddress,
    openingPost: Boolean,
): ThreadPointCut? {
    val match = engine.pointMatch(thread.board, document.plainText, openingPost, thread.thread.value)
    val cut = match?.let { document.withoutMatches(it.ranges) }
    if (match == null || cut == null || cut.plainText == document.plainText) return null
    val shown = copy(document = cut, richText = RichPostTextUi.create(cut))
    // The first rule can match only a `>>N` reference or a marked answer, which stay whole: credit the rule that cut.
    val cutter = match.hits.firstOrNull { document.withoutMatches(it.ranges).plainText != document.plainText }
    return ThreadPointCut(cutter?.rule ?: match.rule, shown)
}

internal fun recordThreadFilterStatistics(
    scope: CoroutineScope,
    state: StateFlow<ThreadUiState>,
    statistics: ContentFilterStatisticsRepository?,
) {
    if (statistics != null) {
        scope.launch {
            state.collect { published ->
                val hits =
                    (published as? ThreadUiState.Content)
                        ?.presentation
                        ?.contentFilters
                        ?.hits
                        .orEmpty()
                if (hits.isNotEmpty()) statistics.record(hits)
            }
        }
    }
}
