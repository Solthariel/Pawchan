package com.solthariel.pawchan.archive

/**
 * Пора ли обновлять копии. [everyMinutes] 0 значит с каждой проверкой ответов, как было. Ещё ни разу не
 * обновляли или часы ушли назад: пора. Срок считается от последнего успешного обновления.
 */
internal fun copiesDue(
    now: Long,
    last: Long?,
    everyMinutes: Int,
): Boolean = everyMinutes <= 0 || last == null || now < last || now - last >= everyMinutes * MILLIS_PER_MINUTE

private const val MILLIS_PER_MINUTE = 60_000L
