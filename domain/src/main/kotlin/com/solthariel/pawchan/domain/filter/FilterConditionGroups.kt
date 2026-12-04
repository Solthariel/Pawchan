package com.solthariel.pawchan.domain.filter

/** Rows are AND groups in ALL_TERMS; commas separate literal alternatives, never regex. */
fun filterAlternatives(value: String): List<String> =
    value
        .split(',', '\n', '\r')
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()

internal fun ContentFilterRule.conditionGroups(): List<List<String>> =
    when (mode) {
        ContentFilterMode.PHRASE -> values.map(::listOf)
        ContentFilterMode.JAVA_REGEX -> regexExpressions().map(::listOf)
        else -> values.flatMap { value -> value.lines().map(::filterAlternatives) }
    }

/** One expression per non-blank line; commas and inner spaces belong to the expression. */
internal fun ContentFilterRule.regexExpressions(): List<String> =
    values
        .flatMap { it.lines() }
        .map(String::trim)
        .filter(String::isNotEmpty)
