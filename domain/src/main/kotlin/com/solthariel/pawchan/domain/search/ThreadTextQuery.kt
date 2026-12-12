package com.solthariel.pawchan.domain.search

private const val MAX_TERMS = 8
private const val MAX_TERM_LENGTH = 40
private const val MIN_USEFUL_LENGTH = 2
private val TERM = Regex("[\\p{L}\\p{N}]+")

/**
 * The FTS4 expression for what the user typed: every word is a quoted prefix, all of them must match. The star
 * stays inside the quotes ("word*"): FTS4 rejects it after them, and the failure would read as "nothing found".
 * Quoting keeps words like OR or NEAR from turning into operators. Null when there is nothing worth searching for.
 */
fun threadTextMatchExpression(query: String): String? {
    val terms =
        TERM
            .findAll(query)
            .map { it.value.take(MAX_TERM_LENGTH) }
            .take(MAX_TERMS)
            .toList()
    if (terms.none { it.length >= MIN_USEFUL_LENGTH }) return null
    return terms.joinToString(" ") { "\"$it*\"" }
}
