package com.solthariel.pawchan

import com.solthariel.pawchan.thread.ThreadPostChanges
import com.solthariel.pawchan.thread.ThreadPostVisibility
import com.solthariel.pawchan.thread.ThreadSearchFlag
import com.solthariel.pawchan.thread.compactPostDate
import com.solthariel.pawchan.thread.matchesThreadSearch
import com.solthariel.pawchan.thread.parseThreadSearch
import com.solthariel.pawchan.thread.visiblePostIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadSearchQueryTest {
    @Test fun ordinarySearchIncludesNamesIdsAndBody() {
        val post = toolsPost(123, "Привет мир", author = "Длинное Имя")
        assertTrue(matchesThreadSearch(post, parseThreadSearch("привет 123"), null))
        assertTrue(matchesThreadSearch(post, parseThreadSearch("длинное"), null))
        assertFalse(matchesThreadSearch(post, parseThreadSearch("другое"), null))
    }

    @Test fun theInstantListOfAnEmptyQueryMatchesTheRealSearch() {
        val visible = toolsPost(1, "Первый")
        val raw = toolsPost(2, "Второй")
        val hidden = raw.copy(metadata = raw.metadata.copy(visibility = ThreadPostVisibility(hidden = true)))
        val posts = listOf(visible, hidden, toolsPost(3, "Третий"))
        val searched = posts.filter { matchesThreadSearch(it, emptyList(), null) }.map { it.id }
        assertEquals(searched, visiblePostIds(posts))
        assertEquals(listOf(1L, 3L), visiblePostIds(posts))
    }

    @Test fun phrasesAndExclusionsWorkTogether() {
        val post = toolsPost(1, "Привет большой мир")
        assertTrue(matchesThreadSearch(post, parseThreadSearch("\"большой мир\" -чужой"), null))
        assertFalse(matchesThreadSearch(post, parseThreadSearch("привет -большой"), null))
    }

    @Test fun advancedFlagsAreActuallyApplied() {
        val post = toolsPost(1, changes = ThreadPostChanges(own = true, new = true, originalPoster = true))
        for (flag in listOf(
            ThreadSearchFlag.MY,
            ThreadSearchFlag.NEW,
            ThreadSearchFlag.OP,
        )) {
            assertTrue(matchesThreadSearch(post, emptyList(), flag))
        }
        assertFalse(matchesThreadSearch(post, emptyList(), ThreadSearchFlag.DELETED))
        assertTrue(matchesThreadSearch(post, parseThreadSearch(":m :-d"), null))
        assertFalse(matchesThreadSearch(post, parseThreadSearch(":-m"), null))
    }

    @Test
    fun hiddenPostsDoNotMatchEvenEmptyQueryOrMatchingFlag() {
        val raw = toolsPost(1, changes = ThreadPostChanges(own = true))
        val hidden = raw.copy(metadata = raw.metadata.copy(visibility = ThreadPostVisibility(hidden = true)))
        assertFalse(matchesThreadSearch(hidden, emptyList(), null))
        assertFalse(matchesThreadSearch(hidden, emptyList(), ThreadSearchFlag.MY))
        assertTrue(matchesThreadSearch(raw, emptyList(), ThreadSearchFlag.MY))
    }

    @Test fun dateIsCompactWithoutDroppingSeconds() {
        assertEquals("05.10 09:08:06", compactPostDate("05/10/26 Пнд 09:08:06"))
    }

    @Test fun everyFlagHasAUniqueTokenAndATranslatableTitle() {
        val flags = ThreadSearchFlag.entries
        assertEquals(flags.size, flags.map { it.token }.toSet().size)
        assertEquals(flags.size, flags.map { it.title }.toSet().size)
        assertTrue(flags.all { it.title != 0 })
    }

    @Test fun flagTokensInTheQueryResolveToTheirFlag() {
        for (flag in ThreadSearchFlag.entries) {
            assertEquals(flag, parseThreadSearch(":" + flag.token).single().flag)
        }
        assertNull(parseThreadSearch(":zzz").single().flag)
    }
}
