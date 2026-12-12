package com.solthariel.pawchan.domain.filter

import com.solthariel.pawchan.domain.model.BoardAddress

/** Prepared per rule revision, evaluated outside the UI thread. */
class ContentFilterEngine(
    rules: List<ContentFilterRule>,
    place: ContentFilterPlace = ContentFilterPlace.ANY,
) {
    private val prepared =
        rules
            .filter { it.enabled && it.appliesIn(place) && contentFilterValidationError(it) == null }
            .map { it to FilterCondition(it) }

    fun thread(
        board: BoardAddress,
        subject: String?,
        originalPost: String,
        threadId: Long? = null,
    ): ContentFilterRule? = threadMatch(board, subject, originalPost, threadId)?.rule

    fun comment(
        board: BoardAddress,
        text: String,
        threadId: Long? = null,
    ): ContentFilterRule? = commentMatch(board, text, threadId)?.rule

    fun threadMatch(
        board: BoardAddress,
        subject: String?,
        originalPost: String,
        threadId: Long? = null,
    ): FilterMatch? {
        for ((rule, condition) in prepared) {
            if (rule.sitsOut(board, rule.threads, threadId)) continue
            val match = condition.builderThreadMatch(rule, subject.orEmpty(), originalPost)
            if (match != null) return match
        }
        return null
    }

    fun commentMatch(
        board: BoardAddress,
        text: String,
        threadId: Long? = null,
    ): FilterMatch? {
        for ((rule, condition) in prepared) {
            if (rule.sitsOut(board, rule.comments, threadId)) continue
            condition.ranges(text)?.let { return FilterMatch(rule, FilterMatchField.COMMENT, it) }
        }
        return null
    }

    /**
     * Matches of the point-hiding rules that apply to this post, merged and in text order. The opening post answers to
     * the "OP posts" scope, every other post to the "comments" scope.
     */
    fun pointRanges(
        board: BoardAddress,
        text: String,
        openingPost: Boolean,
        threadId: Long? = null,
    ): List<IntRange> = pointMatch(board, text, openingPost, threadId)?.ranges.orEmpty()

    /**
     * [PointMatch.rule] is the first rule that matched. A match inside a link or a reference is never cut, so the
     * caller picks the rule that really cut something from [PointMatch.hits].
     */
    fun pointMatch(
        board: BoardAddress,
        text: String,
        openingPost: Boolean,
        threadId: Long? = null,
    ): PointMatch? {
        val hits =
            prepared
                .filter { (rule, _) ->
                    rule.options.pointHiding && (if (openingPost) rule.threads else rule.comments) &&
                        rule.appliesTo(board) && rule.matchesThreadId(threadId)
                }.map { (rule, condition) -> rule to condition.allRanges(text) }
                .filter { (_, ranges) -> ranges.isNotEmpty() }
        if (hits.isEmpty()) return null
        return PointMatch(
            hits.first().first,
            mergeRanges(hits.flatMap { it.second }),
            hits.map { (rule, ranges) -> PointHit(rule, mergeRanges(ranges)) },
        )
    }
}

/** A whole-post rule sits out when it is a point rule, is off for this scope, or does not apply here. */
private fun ContentFilterRule.sitsOut(
    board: BoardAddress,
    inScope: Boolean,
    threadId: Long?,
): Boolean = options.pointHiding || !inScope || !appliesTo(board) || !matchesThreadId(threadId)

/** What a point-hiding rule found in one post: the rule and the merged, ordered, non-overlapping matches. */
data class PointMatch(
    val rule: ContentFilterRule,
    val ranges: List<IntRange>,
    val hits: List<PointHit> = emptyList(),
)

/** The matches of one rule alone, in the order the rules were declared. */
data class PointHit(
    val rule: ContentFilterRule,
    val ranges: List<IntRange>,
)

private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
    val merged = mutableListOf<IntRange>()
    for (range in ranges.sortedBy { it.first }) {
        val last = merged.lastOrNull()
        if (last != null && range.first <= last.last) {
            merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
        } else {
            merged += range
        }
    }
    return merged
}
