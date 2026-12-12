package com.solthariel.pawchan.domain.filter

/**
 * What a point rule does to one text: [found] are the matches that will really be cut (a match inside a link already
 * grown to the whole link), [deleted] the original-text ranges removed together with the orphaned spaces and marks.
 */
class PointCutPlan(
    val found: List<IntRange>,
    val deleted: List<IntRange>,
)

/**
 * [links] are ordinary web links: a match that touches one removes the whole link, never half an address. [kept] are
 * ranges that stay whole whatever matched, such as `>>N` references and server-marked answers: a match that touches
 * one is ignored.
 */
fun pointCutPlan(
    text: String,
    matches: List<IntRange>,
    links: List<IntRange> = emptyList(),
    kept: List<IntRange> = emptyList(),
): PointCutPlan {
    val grown =
        matches
            .filter { match -> kept.none { it.overlaps(match) } }
            .map { match -> links.filter { it.overlaps(match) }.fold(match) { acc, link -> acc.union(link) } }
            .distinct()
    // The same cap as the cut itself: matches past it stay in the text, so they are not reported as cut.
    val found = grown.sortedBy { it.first }.take(MAX_POINT_MATCHES)
    return PointCutPlan(found, pointCutRanges(text, found))
}

internal fun IntRange.overlaps(other: IntRange): Boolean = first <= other.last && other.first <= last

private fun IntRange.union(other: IntRange): IntRange = minOf(first, other.first)..maxOf(last, other.last)
