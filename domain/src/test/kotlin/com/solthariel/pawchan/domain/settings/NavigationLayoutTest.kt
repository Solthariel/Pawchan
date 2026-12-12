package com.solthariel.pawchan.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationLayoutTest {
    @Test
    fun threadsKeepTheCurrentOrderByDefault() {
        assertEquals(
            listOf(
                ThreadsHubItem.PAGES,
                ThreadsHubItem.FAVORITES,
                ThreadsHubItem.REPLIES,
                ThreadsHubItem.HISTORY,
                ThreadsHubItem.COPIES,
                ThreadsHubItem.DOWNLOADS,
            ),
            NavigationPreferences().normalized().layout.threads,
        )
        assertEquals(emptySet<ThreadsHubItem>(), NavigationPreferences().normalized().layout.threadsInMenu)
    }

    @Test
    fun brokenOrderKeepsEveryItemOnceAndOnlyTabsCanBeHidden() {
        val layout =
            NavigationLayout(
                threads = parseThreadsHubItems("downloads,pages,downloads,unknown"),
                threadsInMenu = setOf(ThreadsHubItem.PAGES, ThreadsHubItem.HISTORY, ThreadsHubItem.COPIES),
            ).normalized()
        assertEquals(
            listOf(
                ThreadsHubItem.DOWNLOADS,
                ThreadsHubItem.PAGES,
                ThreadsHubItem.FAVORITES,
                ThreadsHubItem.REPLIES,
                ThreadsHubItem.HISTORY,
                ThreadsHubItem.COPIES,
            ),
            layout.threads,
        )
        assertEquals(setOf(ThreadsHubItem.PAGES, ThreadsHubItem.HISTORY), layout.threadsInMenu)
    }

    @Test
    fun storedValueRoundTrips() {
        val order = ThreadsHubItem.entries.reversed()
        assertEquals(order, parseThreadsHubItems(order.threadsHubValue()))
        assertEquals(emptyList<ThreadsHubItem>(), parseThreadsHubItems(""))
    }

    @Test
    fun quickThreadsAreOffByDefaultAndNormalizingKeepsTheChoice() {
        assertEquals(QuickThreads(enabled = false, favoritesFirst = false), NavigationLayout().quickThreads)
        val chosen = QuickThreads(enabled = true, favoritesFirst = true)
        assertEquals(chosen, NavigationLayout(quickThreads = chosen).normalized().quickThreads)
    }

    @Test
    fun quickThreadsFavoritesOnlyIsOffByDefaultAndSurvivesNormalizing() {
        assertEquals(false, NavigationLayout().quickThreads.favoritesOnly)
        val chosen = QuickThreads(enabled = true, favoritesFirst = false, favoritesOnly = true)
        assertEquals(chosen, NavigationLayout(quickThreads = chosen).normalized().quickThreads)
    }
}
