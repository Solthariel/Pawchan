package com.solthariel.pawchan.domain.filter

internal class FilterCondition(
    rule: ContentFilterRule,
) {
    private val regex = if (rule.mode == ContentFilterMode.JAVA_REGEX) RegexFilterCondition(rule) else null
    private val literal = if (regex == null) LiteralFilterCondition(rule) else null

    fun ranges(source: String): List<IntRange>? = regex?.ranges(source) ?: literal?.ranges(source)

    /** All matches, for a rule that cuts them out instead of hiding the post. */
    fun allRanges(source: String): List<IntRange> = regex?.allRanges(source) ?: literal?.allRanges(source).orEmpty()
}
