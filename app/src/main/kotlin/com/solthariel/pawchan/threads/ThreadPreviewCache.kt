package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.media.PostMediaDisplay
import java.util.LinkedHashMap

/**
 * Превью ОП, уже найденные для строк «Тредов» и «Истории». Кэш живёт вместе с сетевым стеком приложения,
 * а не с экраном: возвращение на экран и переход между «Тредами» и «Историей» не ищут те же превью заново.
 * Вытесняется самое давнее по обращению, поэтому строки, которые видны сейчас, остаются на месте.
 */
internal class ThreadPreviewCache(
    private val limit: Int = THREAD_PREVIEW_CACHE_LIMIT,
) {
    private val entries = LinkedHashMap<ThreadAddress, PostMediaDisplay>(0, LRU_LOAD_FACTOR, true)

    val size: Int get() = synchronized(entries) { entries.size }

    operator fun get(address: ThreadAddress): PostMediaDisplay? = synchronized(entries) { entries[address] }

    fun put(
        address: ThreadAddress,
        display: PostMediaDisplay,
    ) {
        synchronized(entries) {
            entries[address] = display
            val oldest = entries.keys.iterator()
            while (entries.size > limit && oldest.hasNext()) {
                oldest.next()
                oldest.remove()
            }
        }
    }

    fun clear() = synchronized(entries) { entries.clear() }
}

/** Четыре вкладки по сотне тредов плюс история: тысячи записей хватает, а сами записи — несколько ссылок. */
internal const val THREAD_PREVIEW_CACHE_LIMIT = 1_000
private const val LRU_LOAD_FACTOR = 0.75f
