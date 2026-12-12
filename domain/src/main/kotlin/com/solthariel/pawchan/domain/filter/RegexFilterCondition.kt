package com.solthariel.pawchan.domain.filter

import java.util.regex.Pattern

/**
 * Java expressions with the flags `m` and `i`, as on regex101: every line is one expression and any of them
 * hides the post. Exceptions stay literal whole words, as in the builder modes.
 */
internal class RegexFilterCondition(
    rule: ContentFilterRule,
) {
    private val key = rule.regexKey()
    private val patterns = rule.regexExpressions().map { Pattern.compile(it, REGEX_FILTER_FLAGS) }
    private val exceptions = LiteralFilterCondition(rule.exceptionTerms())

    fun ranges(source: String): List<IntRange>? {
        val excluded = patterns.isEmpty() || exceptions.ranges(source) != null
        val found = if (excluded) null else RegexFilterWatchdog.search(key) { firstRanges(source) }
        return found?.takeIf { it.isNotEmpty() }
    }

    private fun firstRanges(source: String): List<IntRange> = patterns.mapNotNull { firstRange(it, source) }

    /** Every non-empty match of every expression, in text order, under the same watchdog as [ranges]. */
    fun allRanges(source: String): List<IntRange> {
        val excluded = patterns.isEmpty() || exceptions.ranges(source) != null
        if (excluded) return emptyList()
        val found = RegexFilterWatchdog.search(key) { patterns.flatMap { everyRange(it, source) } }
        return found.orEmpty().sortedBy { it.first }
    }
}

private fun everyRange(
    pattern: Pattern,
    source: String,
): List<IntRange> {
    val found = mutableListOf<IntRange>()
    val matcher = pattern.matcher(source)
    while (matcher.find() && found.size < MAX_POINT_MATCHES) {
        if (matcher.end() > matcher.start()) found += matcher.start() until matcher.end()
    }
    return found
}

/** More matches than this in one post are left as they are: the cut is a courtesy, not a way to flood the UI thread. */
internal const val MAX_POINT_MATCHES = 200

/** Identity of the expression text for [RegexFilterWatchdog]: an edited rule starts with a clean record. */
internal fun ContentFilterRule.regexKey(): String = regexExpressions().joinToString("\n")

/** The exceptions of an expression rule as an "any of these words" builder rule with no exceptions of its own. */
private fun ContentFilterRule.exceptionTerms(): ContentFilterRule =
    copy(
        condition = ContentFilterConditionSpec(ContentFilterMode.ANY_TERM, options.exceptions),
        options = ContentFilterOptions(),
    )

/** An expression that also matches nothing, like `а*`, must not hide every post: empty matches are skipped. */
private fun firstRange(
    pattern: Pattern,
    source: String,
): IntRange? {
    val matcher = pattern.matcher(source)
    while (matcher.find()) {
        if (matcher.end() > matcher.start()) return matcher.start() until matcher.end()
    }
    return null
}

/** `m` and `i`; UNICODE_CASE extends `i` to Cyrillic. UNICODE_CHARACTER_CLASS is left out: Android rejects it. */
internal const val REGEX_FILTER_FLAGS = Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE or Pattern.MULTILINE
