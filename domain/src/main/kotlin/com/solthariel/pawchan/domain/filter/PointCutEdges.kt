package com.solthariel.pawchan.domain.filter

/**
 * A line emptied by the cut at the top or the bottom of the text takes the blank lines beside it too, so the cut never
 * leaves a blank line at an edge of the text. Null when the cut is not a whole line at an edge: blank lines the author
 * left elsewhere stay as they are.
 */
internal fun tidyTextEdges(
    text: CharSequence,
    from: Int,
    until: Int,
): Pair<Int, Int>? {
    val lineStart = spacesBefore(text, from)
    val lineEnd = skipSpaces(text, until)
    val wholeLine = atLineStart(text, lineStart) && (lineEnd == text.length || text[lineEnd] == NEWLINE)
    return when {
        !wholeLine -> null
        isBlankRange(text, 0, lineStart) -> 0 to skipBlankLines(text, lineEnd)
        isBlankRange(text, lineEnd, text.length) -> contentEndBefore(text, lineStart) to text.length
        else -> null
    }
}

private fun isBlankChar(char: Char): Boolean = char in SPACES || char == NEWLINE

private fun isBlankRange(
    text: CharSequence,
    start: Int,
    end: Int,
): Boolean = (start until end).all { isBlankChar(text[it]) }

/** The start of the first line with text at or after [index]; the end of the text when only blank lines follow. */
private fun skipBlankLines(
    text: CharSequence,
    index: Int,
): Int {
    var at = index
    var lineStart = index
    while (at < text.length && isBlankChar(text[at])) {
        if (text[at] == NEWLINE) lineStart = at + 1
        at++
    }
    return if (at == text.length) text.length else lineStart
}

/** The index just after the last character with text before [index]. */
private fun contentEndBefore(
    text: CharSequence,
    index: Int,
): Int {
    var at = index
    while (at > 0 && isBlankChar(text[at - 1])) at--
    return at
}
