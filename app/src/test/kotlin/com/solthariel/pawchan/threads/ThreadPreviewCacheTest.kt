package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.media.PostMediaDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ThreadPreviewCacheTest {
    @Test fun holdsAThousandThreadsByDefault() {
        val cache = ThreadPreviewCache()
        (1L..THREAD_PREVIEW_CACHE_LIMIT).forEach { cache.put(address(it), display()) }
        assertEquals(1_000, cache.size)
        assertNotNull("the oldest row of a full cache is still there", cache[address(1)])
        cache.put(address(1_001), display())
        assertEquals(1_000, cache.size)
    }

    @Test fun dropsTheRowNobodyAskedForLongest() {
        val cache = ThreadPreviewCache(limit = 3)
        (1L..3L).forEach { cache.put(address(it), display()) }
        assertNotNull(cache[address(1)])
        cache.put(address(4), display())
        assertNull(cache[address(2)])
        listOf(1L, 3L, 4L).forEach { assertNotNull(cache[address(it)]) }
    }

    @Test fun replacingAnEntryKeepsTheLatestAndDoesNotGrowTheCache() {
        val cache = ThreadPreviewCache(limit = 2)
        val latest = display()
        cache.put(address(1), display())
        cache.put(address(1), latest)
        assertEquals(1, cache.size)
        assertSame(latest, cache[address(1)])
    }

    @Test fun clearForgetsEverything() {
        val cache = ThreadPreviewCache()
        cache.put(address(1), display())
        cache.clear()
        assertEquals(0, cache.size)
        assertNull(cache[address(1)])
    }

    private fun display() = PostMediaDisplay(emptyList())

    private fun address(id: Long): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
            requireNotNull(ThreadId.parse(id)),
        )
}
