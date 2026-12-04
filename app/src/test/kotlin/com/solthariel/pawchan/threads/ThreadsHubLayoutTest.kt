package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.BottomBarButton
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.settings.withBottomBarOrder
import com.solthariel.pawchan.settings.withThreadsTabs
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadsHubLayoutTest {
    @Test
    fun defaultTabsAreTheFourListsAndTheMenuHoldsCopiesAndDownloads() {
        assertEquals(
            listOf(ThreadsHubItem.PAGES, ThreadsHubItem.FAVORITES, ThreadsHubItem.REPLIES, ThreadsHubItem.HISTORY),
            threadsTabs(NavigationLayout()),
        )
        assertEquals(listOf(ThreadsHubItem.COPIES, ThreadsHubItem.DOWNLOADS), threadsMenuItems(NavigationLayout()))
    }

    @Test
    fun tabsFollowTheChosenOrderAndHiddenHistoryMovesToTheMenu() {
        val layout =
            NavigationLayout(
                threads = listOf(ThreadsHubItem.REPLIES, ThreadsHubItem.DOWNLOADS, ThreadsHubItem.HISTORY),
                threadsInMenu = setOf(ThreadsHubItem.HISTORY, ThreadsHubItem.COPIES),
            )
        assertEquals(
            listOf(ThreadsHubItem.REPLIES, ThreadsHubItem.PAGES, ThreadsHubItem.FAVORITES),
            threadsTabs(layout),
        )
        assertEquals(
            listOf(ThreadsHubItem.HISTORY, ThreadsHubItem.COPIES, ThreadsHubItem.DOWNLOADS),
            threadsMenuItems(layout),
        )
    }

    @Test
    fun hidingEveryTabStillLeavesThePages() {
        val layout = NavigationLayout(threadsInMenu = ThreadsHubItem.entries.toSet())
        assertEquals(listOf(ThreadsHubItem.PAGES), threadsTabs(layout))
        assertEquals(
            listOf(
                ThreadsHubItem.FAVORITES,
                ThreadsHubItem.REPLIES,
                ThreadsHubItem.HISTORY,
                ThreadsHubItem.COPIES,
                ThreadsHubItem.DOWNLOADS,
            ),
            threadsMenuItems(layout),
        )
    }

    @Test
    fun everyHiddenTabIsOfferedInTheMenuInTheChosenOrder() {
        val layout =
            NavigationLayout(
                threads = listOf(ThreadsHubItem.REPLIES, ThreadsHubItem.PAGES, ThreadsHubItem.FAVORITES),
                threadsInMenu = setOf(ThreadsHubItem.FAVORITES, ThreadsHubItem.REPLIES),
            )
        assertEquals(listOf(ThreadsHubItem.PAGES, ThreadsHubItem.HISTORY), threadsTabs(layout))
        assertEquals(
            listOf(ThreadsHubItem.REPLIES, ThreadsHubItem.FAVORITES, ThreadsHubItem.COPIES, ThreadsHubItem.DOWNLOADS),
            threadsMenuItems(layout),
        )
    }

    @Test
    fun hiddenListOpenedFromTheMenuBecomesTheLastTemporaryTab() {
        val layout = NavigationLayout(threadsInMenu = setOf(ThreadsHubItem.FAVORITES, ThreadsHubItem.HISTORY))
        val visible = listOf(ThreadsHubItem.PAGES, ThreadsHubItem.REPLIES)
        assertEquals(visible + ThreadsHubItem.FAVORITES, threadsTabsWith(layout, ThreadsHubItem.FAVORITES))
        assertEquals(visible, threadsTabsWith(layout, null))
        // Видимая вкладка не дублируется, а у «Истории», копий и загрузок свои экраны.
        assertEquals(visible, threadsTabsWith(layout, ThreadsHubItem.PAGES))
        assertEquals(visible, threadsTabsWith(layout, ThreadsHubItem.HISTORY))
        assertEquals(visible, threadsTabsWith(layout, ThreadsHubItem.COPIES))
    }

    @Test
    fun onlyTheFirstThreeTabsAreThreadLists() {
        assertEquals(
            listOf(ThreadsSection.PAGES, ThreadsSection.FAVORITES, ThreadsSection.REPLIES, null, null, null),
            ThreadsHubItem.entries.map { it.section() },
        )
    }

    @Test
    fun savingTabsKeepsTheBottomBarOrder() {
        val bar = BottomBarButton.entries.reversed()
        val chosen =
            NavigationLayout(threads = listOf(ThreadsHubItem.HISTORY), threadsInMenu = setOf(ThreadsHubItem.PAGES))
        val settings = AppSettings().withBottomBarOrder(bar).withThreadsTabs(chosen)
        val saved = settings.behavior.client.reading.navigation.layout
        assertEquals(bar, saved.bottomBar)
        assertEquals(ThreadsHubItem.HISTORY, saved.threads.first())
        assertEquals(setOf(ThreadsHubItem.PAGES), saved.threadsInMenu)
    }
}
