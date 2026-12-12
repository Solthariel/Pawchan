package com.solthariel.pawchan.data.database

internal const val PRUNE_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L

/**
 * Пора ли чистить индекс: первый раз после запуска всегда, дальше не чаще раза в сутки. Без «ещё не чистили»
 * вместо особого числа: вычитание из Long.MIN_VALUE переполняется, и чистка не шла никогда.
 */
internal fun pruneDue(
    now: Long,
    last: Long?,
): Boolean = last == null || now - last >= PRUNE_INTERVAL_MILLIS
