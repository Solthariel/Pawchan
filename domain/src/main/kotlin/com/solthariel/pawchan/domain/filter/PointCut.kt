package com.solthariel.pawchan.domain.filter

/**
 * Original-text ranges to delete so that every match disappears and the rest still reads naturally:
 * "шла саша по шоссе" gives "шла по шоссе", "привет, саша!" gives "привет!". Each match is handled on the text
 * as it is after the later matches were cut, exactly like cutting one word at a time from the end.
 */
fun pointCutRanges(
    text: String,
    matches: List<IntRange>,
): List<IntRange> {
    if (matches.isEmpty()) return emptyList()
    val work = StringBuilder(text)
    var origin = IntArray(text.length) { it }
    // Лишние сверх предела остаются в тексте как есть: срезаются первые по порядку, а идём от конца к началу.
    val firstMatches = matches.map { it.alignedToCodePoints(text) }.sortedBy { it.first }.take(MAX_POINT_MATCHES)
    for (match in firstMatches.asReversed()) {
        val (start, end) = survivingSpan(origin, match) ?: continue
        val (from, until) = tidyCutBounds(work, start, end)
        work.delete(from, until)
        origin = origin.copyOfRange(0, from) + origin.copyOfRange(until, origin.size)
    }
    return deletedRanges(text.length, origin)
}

/** Where [match] sits in the text left after the later cuts; null when nothing of it is left. */
private fun survivingSpan(
    origin: IntArray,
    match: IntRange,
): Pair<Int, Int>? {
    val start = origin.indexOfFirst { it >= match.first }
    val end = origin.indexOfFirst { it > match.last }.let { if (it < 0) origin.size else it }
    return if (start < 0 || end <= start) null else start to end
}

/** Вырез не разрезает эмодзи и другие суррогатные пары: границы расширяются до целых символов. */
internal fun IntRange.alignedToCodePoints(text: CharSequence): IntRange {
    val splitsStart = first in 1 until text.length && text[first].isLowSurrogate() && text[first - 1].isHighSurrogate()
    val next = last + 1
    val splitsEnd = next in 1 until text.length && text[next].isLowSurrogate() && text[next - 1].isHighSurrogate()
    return (if (splitsStart) first - 1 else first)..(if (splitsEnd) next else last)
}
