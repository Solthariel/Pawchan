package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.QuickThreads
import org.junit.Assert.assertEquals
import org.junit.Test

/** Строка «Что в полоске»: только избранное, последние страницы, избранное и затем страницы. */
class QuickThreadsSourceTest {
    @Test
    fun theThreeChoicesMapToTheStoredFlagsAndBack() {
        val onlyFavorites = QuickThreads(enabled = true).withSourceIndex(0)
        val pages = QuickThreads(enabled = true).withSourceIndex(1)
        val favoritesThenPages = QuickThreads(enabled = true).withSourceIndex(2)

        assertEquals(QuickThreads(enabled = true, favoritesFirst = false, favoritesOnly = true), onlyFavorites)
        assertEquals(QuickThreads(enabled = true, favoritesFirst = false, favoritesOnly = false), pages)
        assertEquals(QuickThreads(enabled = true, favoritesFirst = true, favoritesOnly = false), favoritesThenPages)
        assertEquals(listOf(0, 1, 2), listOf(onlyFavorites, pages, favoritesThenPages).map { it.sourceIndex() })
    }

    @Test
    fun anOldStoredChoiceKeepsItsRow() {
        assertEquals(1, QuickThreads(enabled = true, favoritesFirst = false).sourceIndex())
        assertEquals(2, QuickThreads(enabled = true, favoritesFirst = true).sourceIndex())
    }

    @Test
    fun changingTheChoiceKeepsTheSwitch() {
        assertEquals(false, QuickThreads(enabled = false, favoritesOnly = true).withSourceIndex(1).enabled)
    }
}
