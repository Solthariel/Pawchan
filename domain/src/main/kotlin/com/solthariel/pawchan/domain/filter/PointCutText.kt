package com.solthariel.pawchan.domain.filter

internal const val SPACES = " \t"
internal const val NEWLINE = '\n'
internal const val END_PUNCTUATION = ".!?…"
internal const val MID_PUNCTUATION = ",;:"

internal fun atLineStart(
    text: CharSequence,
    index: Int,
): Boolean = index == 0 || text[index - 1] == NEWLINE

internal fun endsPhraseAfter(
    text: CharSequence,
    index: Int,
): Boolean {
    val next = skipSpaces(text, index)
    return next == text.length || text[next] == NEWLINE || text[next] in END_PUNCTUATION
}

internal fun skipSpaces(
    text: CharSequence,
    index: Int,
): Int {
    var at = index
    while (at < text.length && text[at] in SPACES) at++
    return at
}

internal fun skipPunctuation(
    text: CharSequence,
    index: Int,
): Int {
    var at = index
    while (at < text.length && (text[at] in MID_PUNCTUATION || text[at] in END_PUNCTUATION)) at++
    return at
}

/** The index just after the last non-space character before [index]. */
internal fun spacesBefore(
    text: CharSequence,
    index: Int,
): Int {
    var at = index
    while (at > 0 && text[at - 1] in SPACES) at--
    return at
}

internal fun deletedRanges(
    length: Int,
    kept: IntArray,
): List<IntRange> {
    val alive = BooleanArray(length)
    kept.forEach { alive[it] = true }
    val ranges = mutableListOf<IntRange>()
    var index = 0
    while (index < length) {
        if (alive[index]) {
            index++
        } else {
            val first = index
            while (index < length && !alive[index]) index++
            ranges += first until index
        }
    }
    return ranges
}
