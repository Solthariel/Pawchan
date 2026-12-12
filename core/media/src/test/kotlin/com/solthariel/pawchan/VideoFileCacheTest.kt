package com.solthariel.pawchan

import com.solthariel.pawchan.media.video.VideoFileCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VideoFileCacheTest {
    @get:Rule val temporary = TemporaryFolder()
    private var tick = 0L
    private val clock = { ++tick * 1_000L }

    private fun cache(limit: Long) = VideoFileCache(File(temporary.root, "video_cache"), limit, clock)

    private fun clip(
        name: String,
        size: Int,
    ) = temporary.newFile(name).apply { writeBytes(ByteArray(size) { 5 }) }

    @Test fun savedClipIsFoundAgainByItsAddressAndTheTemporaryNameIsGone() {
        val cache = cache(1_000)
        val temp = clip("a.media", 100)
        assertTrue(cache.retain("https://x/a.mp4", temp))
        assertFalse(temp.exists())
        assertEquals(100L, cache.find("https://x/a.mp4")?.length())
        assertNull(cache.find("https://x/other.mp4"))
    }

    @Test fun clipLargerThanTheWholeCacheIsRefusedAndLeftToItsOwner() {
        val cache = cache(50)
        val temp = clip("big.media", 100)
        assertFalse(cache.retain("https://x/big.mp4", temp))
        assertTrue(temp.exists())
    }

    @Test fun anAddressThatIsAlreadyStoredIsNotReplaced() {
        val cache = cache(1_000)
        assertTrue(cache.retain("https://x/a.mp4", clip("a1.media", 10)))
        val second = clip("a2.media", 20)
        assertFalse(cache.retain("https://x/a.mp4", second))
        assertTrue(second.exists())
        assertEquals(10L, cache.find("https://x/a.mp4")?.length())
    }

    @Test fun theClipNobodyOpenedLongestLeavesFirstAndTheNewestStays() {
        val cache = cache(100)
        assertTrue(cache.retain("a", clip("a.media", 40)))
        assertTrue(cache.retain("b", clip("b.media", 40)))
        assertNotNull(cache.find("a"))
        assertTrue(cache.retain("c", clip("c.media", 40)))
        assertNull("b was opened least recently", cache.find("b"))
        assertNotNull(cache.find("a"))
        assertNotNull(cache.find("c"))
        assertTrue(cache.usedBytes() <= 100L)
    }

    @Test fun clearRemovesEverything() {
        val cache = cache(1_000)
        cache.retain("a", clip("a.media", 10))
        assertTrue(cache.clear())
        assertEquals(0L, cache.usedBytes())
        assertNull(cache.find("a"))
    }

    @Test fun theLimitHoldsEvenWhenEveryClipWasSavedMomentsAgo() {
        val cache = cache(100)
        assertTrue(cache.retain("a", clip("a.media", 60)))
        assertTrue(cache.retain("b", clip("b.media", 60)))
        assertTrue(cache.retain("c", clip("c.media", 60)))
        assertTrue("three fresh clips must not stack up over the budget", cache.usedBytes() <= 100L)
        assertNull(cache.find("a"))
        assertNull(cache.find("b"))
        assertNotNull(cache.find("c"))
    }

    @Test fun aClipTheReaderStillHoldsIsNotEvictedAndTheCacheMayExceedTheLimitOnlyByIt() {
        val cache = cache(100)
        assertTrue(cache.retain("a", clip("a.media", 60)))
        val held = checkNotNull(cache.borrow("a"))
        assertTrue(cache.retain("b", clip("b.media", 60)))
        assertTrue("a borrowed file is not removed to make room", held.exists())
        assertNotNull(cache.find("b"))
        cache.release("a")
        assertTrue(cache.retain("c", clip("c.media", 60)))
        assertFalse("once released it is an ordinary candidate again", held.exists())
        assertTrue(cache.usedBytes() <= 100L)
    }

    @Test fun clearLeavesAClipBeingPlayedAndRemovesItTheMomentThePlayerLetsGo() {
        val cache = cache(1_000)
        assertTrue(cache.retain("playing", clip("p.media", 10)))
        assertTrue(cache.retain("idle", clip("i.media", 10)))
        val held = checkNotNull(cache.borrow("playing"))
        assertTrue(cache.clear())
        assertTrue("the player is still reading it", held.exists())
        assertNull("an idle clip is gone at once", cache.find("idle"))
        assertNull("a clip marked for removal is not handed out again", cache.borrow("playing"))
        cache.release("playing")
        assertFalse(held.exists())
        assertEquals(0L, cache.usedBytes())
    }

    @Test fun clipStaysUntilEveryReaderHasReleasedIt() {
        val cache = cache(1_000)
        assertTrue(cache.retain("a", clip("a.media", 10)))
        val first = checkNotNull(cache.borrow("a"))
        checkNotNull(cache.borrow("a"))
        cache.clear()
        cache.release("a")
        assertTrue("one reader is still left", first.exists())
        cache.release("a")
        assertFalse(first.exists())
    }

    @Test fun aClipSavedAfterClearUnderTheSameAddressIsNotRemovedByTheOldMark() {
        val cache = cache(1_000)
        assertTrue(cache.retain("a", clip("a1.media", 10)))
        checkNotNull(cache.borrow("a"))
        cache.clear()
        cache.release("a")
        assertTrue(cache.retain("a", clip("a2.media", 20)))
        assertEquals(20L, cache.find("a")?.length())
        assertNotNull(cache.borrow("a"))
    }
}
