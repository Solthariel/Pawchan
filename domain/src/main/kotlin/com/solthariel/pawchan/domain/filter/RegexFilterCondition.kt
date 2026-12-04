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
}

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
