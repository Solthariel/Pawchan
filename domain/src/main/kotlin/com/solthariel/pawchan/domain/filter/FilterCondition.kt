package com.solthariel.pawchan.domain.filter

internal class FilterCondition(
    rule: ContentFilterRule,
) {
    private val search: (String) -> List<IntRange>? =
        if (rule.mode == ContentFilterMode.JAVA_REGEX) {
            RegexFilterCondition(rule)::ranges
        } else {
            LiteralFilterCondition(rule)::ranges
        }

    fun ranges(source: String): List<IntRange>? = search(source)
}
