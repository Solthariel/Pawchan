package com.solthariel.pawchan.domain.filter

private const val CLOSING_PUNCTUATION = ",.;:!?)»]…"
private val OPENING_PAIRS = mapOf('(' to ')', '[' to ']', '{' to '}', '«' to '»', '"' to '"', '“' to '”')

/** The span to delete around the match [start, end): the match itself plus the spaces and marks it leaves orphaned. */
internal fun tidyCutBounds(
    text: CharSequence,
    start: Int,
    end: Int,
): Pair<Int, Int> {
    var bounds = withoutEmptyPairOrHyphen(text, start to end)
    bounds = withoutDanglingComma(text, bounds)
    bounds = withMergedMarks(text, bounds)
    bounds = withoutLineStartPunctuation(text, bounds)
    val spaced = tidySpaces(text, bounds.first, bounds.second)
    return tidyTextEdges(text, spaced.first, spaced.second) ?: tidyEmptyLine(text, spaced.first, spaced.second)
}

/** Пустые скобки и кавычки: «шла (саша) по»; дефис, оставшийся без слова с одной из сторон. */
private fun withoutEmptyPairOrHyphen(
    text: CharSequence,
    bounds: Pair<Int, Int>,
): Pair<Int, Int> {
    val (from, until) = bounds
    val emptyPair = from > 0 && until < text.length && OPENING_PAIRS[text[from - 1]] == text[until]
    return when {
        emptyPair -> from - 1 to until + 1
        isHyphenAfterWord(text, from, until) -> from - 1 to until
        isHyphenBeforeWord(text, from, until) -> from to until + 1
        else -> bounds
    }
}

/** «привет, саша!» без запятой перед концом фразы. */
private fun withoutDanglingComma(
    text: CharSequence,
    bounds: Pair<Int, Int>,
): Pair<Int, Int> {
    val (from, until) = bounds
    val comma = spacesBefore(text, from)
    if (comma == 0 || text[comma - 1] != ',' || !endsPhraseAfter(text, until)) return bounds
    val after = skipSpaces(text, until)
    val end = if (after < text.length && text[after] in END_PUNCTUATION) after else until
    return comma - 1 to end
}

/** «слово, саша, и»: две запятые подряд сливаются в одну; «слово, саша; и»: остаётся знак за словом. */
private fun withMergedMarks(
    text: CharSequence,
    bounds: Pair<Int, Int>,
): Pair<Int, Int> {
    val (from, until) = bounds
    val mark = spacesBefore(text, from)
    if (mark == 0 || until >= text.length) return bounds
    val before = text[mark - 1]
    val after = text[until]
    return when {
        before !in MID_PUNCTUATION || after !in MID_PUNCTUATION -> bounds
        before == after -> from to until + 1
        else -> mark - 1 to until
    }
}

/** «саша, привет» в начале строки. */
private fun withoutLineStartPunctuation(
    text: CharSequence,
    bounds: Pair<Int, Int>,
): Pair<Int, Int> {
    val (from, until) = bounds
    val leading = atLineStart(text, from) && until < text.length && text[until] in MID_PUNCTUATION
    return if (leading) from to skipSpaces(text, skipPunctuation(text, until)) else bounds
}

private fun isHyphenAfterWord(
    text: CharSequence,
    from: Int,
    until: Int,
): Boolean =
    from >= 2 && text[from - 1] == '-' && text[from - 2].isLetterOrDigit() &&
        (until == text.length || !text[until].isLetterOrDigit())

private fun isHyphenBeforeWord(
    text: CharSequence,
    from: Int,
    until: Int,
): Boolean =
    until + 1 < text.length && text[until] == '-' && text[until + 1].isLetterOrDigit() &&
        (atLineStart(text, from) || text[from - 1] in SPACES)

/** Одиночный пробел между соседями не остаётся двойным, а пробел перед знаком или на краю строки уходит. */
private fun tidySpaces(
    text: CharSequence,
    from: Int,
    until: Int,
): Pair<Int, Int> {
    val spaceBefore = from > 0 && text[from - 1] in SPACES
    val spaceAfter = until < text.length && text[until] in SPACES
    return when {
        spaceBefore && spaceAfter -> from to until + 1
        spaceBefore && until < text.length && text[until] in CLOSING_PUNCTUATION -> from - 1 to until
        atLineStart(text, from) && spaceAfter -> from to skipSpaces(text, until)
        (until == text.length || text[until] == NEWLINE) && spaceBefore -> spacesBefore(text, from) to until
        else -> from to until
    }
}

/** Строка, из которой вырезано всё, не остаётся пустой: уходит один перевод строки. */
private fun tidyEmptyLine(
    text: CharSequence,
    from: Int,
    until: Int,
): Pair<Int, Int> =
    when {
        !atLineStart(text, from) || !(until == text.length || text[until] == NEWLINE) -> from to until
        until < text.length -> from to until + 1
        from > 0 -> from - 1 to until
        else -> from to until
    }
