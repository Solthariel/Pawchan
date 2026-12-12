package com.solthariel.pawchan.navigation.chrome

import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.FAST_SCROLL_BAR_WIDTH
import com.solthariel.pawchan.navigation.defaultThreadAddress
import com.solthariel.pawchan.threads.THREADS_ROW_START
import com.solthariel.pawchan.threads.THREAD_PREVIEW_RADIUS
import com.solthariel.pawchan.threads.THREAD_PREVIEW_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickThreadsListTest {
    private fun thread(id: Long) = QuickThread(defaultThreadAddress(id), "Тред $id")

    private fun ids(list: List<QuickThread>) = list.map { it.address.thread.value }

    @Test
    fun theFirstArrangementKeepsTheGivenOrderNewestFirst() {
        val order = QuickThreadsOrder()
        assertEquals(listOf(3L, 2L, 1L), ids(order.arrange(listOf(thread(3), thread(2), thread(1)))))
    }

    @Test
    fun aRefreshThatMovesAThreadToTheFrontDoesNotMoveItsIcon() {
        val order = QuickThreadsOrder()
        order.arrange(listOf(thread(3), thread(2), thread(1)))
        // «Страницы» ставят обновлённый тред первым, а значок остаётся на своём месте.
        assertEquals(listOf(3L, 2L, 1L), ids(order.arrange(listOf(thread(1), thread(3), thread(2)))))
        assertEquals(listOf(3L, 2L, 1L), ids(order.arrange(listOf(thread(2), thread(1), thread(3)))))
    }

    @Test
    fun aNewThreadStandsFirstAndTheOthersKeepTheirOrder() {
        val order = QuickThreadsOrder()
        order.arrange(listOf(thread(3), thread(2), thread(1)))
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(order.arrange(listOf(thread(4), thread(3), thread(2), thread(1)))))
    }

    @Test
    fun aClosedThreadIsForgottenAndComesBackAsNew() {
        val order = QuickThreadsOrder()
        order.arrange(listOf(thread(3), thread(2), thread(1)))
        assertEquals(listOf(3L, 1L), ids(order.arrange(listOf(thread(3), thread(1)))))
        assertEquals(listOf(2L, 3L, 1L), ids(order.arrange(listOf(thread(2), thread(3), thread(1)))))
    }

    @Test
    fun arrangingTheSameThreadsTwiceChangesNothing() {
        val order = QuickThreadsOrder()
        val latest = listOf(thread(5), thread(4), thread(3))
        val first = ids(order.arrange(latest))
        assertEquals(first, ids(order.arrange(latest)))
    }

    @Test
    fun withoutFavoritesFirstOnlyThePagesStandOnTheStrip() {
        val slots =
            quickThreadSlots(
                pages = listOf(thread(3), thread(2)),
                favorites = listOf(thread(9)),
                favoritesFirst = false,
                limit = 8,
                order = QuickThreadsOrder(),
            )
        assertEquals(listOf(3L, 2L), ids(slots))
    }

    @Test
    fun favoritesComeFirstAndThePagesFillTheRestWithoutRepeats() {
        val slots =
            quickThreadSlots(
                pages = listOf(thread(3), thread(2), thread(9)),
                favorites = listOf(thread(9), thread(8)),
                favoritesFirst = true,
                limit = 8,
                order = QuickThreadsOrder(),
            )
        assertEquals(listOf(9L, 8L, 3L, 2L), ids(slots))
    }

    @Test
    fun theStripNeverHoldsMoreThanTheLimit() {
        val pages = (1L..12L).map(::thread).reversed()
        val slots = quickThreadSlots(pages, emptyList(), false, 7, QuickThreadsOrder())
        assertEquals(7, slots.size)
        assertEquals((12L downTo 6L).toList(), ids(slots))
        assertTrue(quickThreadSlots(pages, emptyList(), false, 0, QuickThreadsOrder()).isEmpty())
        assertTrue(quickThreadSlots(pages, emptyList(), false, -3, QuickThreadsOrder()).isEmpty())
    }

    @Test
    fun theStripNeedsAtLeastTwoDifferentThreads() {
        assertFalse(quickThreadsWorthShowing(emptyList(), emptyList(), false))
        assertFalse(quickThreadsWorthShowing(listOf(thread(1)), emptyList(), false))
        assertFalse(quickThreadsWorthShowing(listOf(thread(1)), listOf(thread(1)), true))
        assertTrue(quickThreadsWorthShowing(listOf(thread(1), thread(2)), emptyList(), false))
        assertTrue(quickThreadsWorthShowing(listOf(thread(1)), listOf(thread(2)), true))
        // Избранное не считается, пока оно не включено в настройке.
        assertFalse(quickThreadsWorthShowing(listOf(thread(1)), listOf(thread(2)), false))
    }

    @Test
    fun theLimitCountsWholeCellsOfIconPlusGapAndStaysBetweenThreeAndTen() {
        // Ячейка 32dp + 11dp = 43dp: шесть ячеек занимают 258dp, семь 301dp.
        assertEquals(43.dp, QUICK_THREAD_CELL)
        assertEquals(6, quickThreadsLimit(258.dp))
        assertEquals(5, quickThreadsLimit(257.dp))
        assertEquals(7, quickThreadsLimit(301.dp))
        assertEquals(6, quickThreadsLimit(300.dp))
        assertEquals(10, quickThreadsLimit(2000.dp))
        assertEquals(3, quickThreadsLimit(40.dp))
        assertEquals(3, quickThreadsLimit(0.dp))
    }

    @Test
    fun theGapBetweenIconsIsOneConstantAndDoesNotDependOnTheRowWidth() {
        assertEquals(11.dp, QUICK_THREAD_GAP)
        assertEquals(QUICK_THREAD_SIZE + QUICK_THREAD_GAP, QUICK_THREAD_CELL)
        // Значки не растягиваются на всю строку: при любой ширине ряд заканчивается раньше конца, остаток пустой.
        for (width in 168..540 step 7) {
            val row = width.dp
            val limit = quickThreadsLimit(row)
            if (limit in 4..9) {
                assertTrue("width $width", QUICK_THREAD_CELL * limit <= row)
                assertTrue("width $width", QUICK_THREAD_CELL * (limit + 1) > row)
            }
        }
    }

    @Test
    fun iconsHaveTheSizeOfThePreviewInTheThreadList() {
        assertEquals(32.dp, THREAD_PREVIEW_SIZE)
        assertEquals(THREAD_PREVIEW_SIZE, QUICK_THREAD_SIZE)
        assertEquals(4.dp, THREAD_PREVIEW_RADIUS)
    }

    @Test
    fun theFirstIconStartsWhereThePreviewInTheThreadListStarts() {
        assertEquals(THREADS_ROW_START, QUICK_THREADS_START)
        assertEquals(16.dp, QUICK_THREADS_START)
        // Справа панель и так оканчивается на ширину рейки раньше края: в сумме выходит отступ списка.
        assertEquals(THREADS_ROW_START, QUICK_THREADS_END + FAST_SCROLL_BAR_WIDTH)
    }

    @Test
    fun theStripHoldsTheIconAndHalfTheNumberWithPaddingAboveAndNoneBelow() {
        assertEquals(4.dp, QUICK_THREADS_VERTICAL_PADDING)
        assertEquals(16.dp, QUICK_COUNT_SIZE)
        assertEquals(8.dp, QUICK_COUNT_OVERHANG)
        assertEquals(44.dp, QUICK_THREADS_STRIP_HEIGHT)
        val expected = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE + QUICK_COUNT_OVERHANG
        assertEquals(expected, QUICK_THREADS_STRIP_HEIGHT)
    }

    @Test
    fun onlyAnOpenPageThatIsNotOnTheScreenCanBeClosedFromTheMenu() {
        val pages = listOf(thread(3), thread(2))
        val onScreen = defaultThreadAddress(3)
        assertTrue(quickThreadClosable(pages, null, defaultThreadAddress(2)))
        assertTrue(quickThreadClosable(pages, onScreen, defaultThreadAddress(2)))
        // Тред на экране закрывается кнопкой «Назад», а избранное без вкладки закрывать нечем.
        assertFalse(quickThreadClosable(pages, onScreen, onScreen))
        assertFalse(quickThreadClosable(pages, null, defaultThreadAddress(9)))
        assertFalse(quickThreadClosable(emptyList(), null, defaultThreadAddress(2)))
    }

    @Test
    fun theBadgeCapsAtNinetyNinePlus() {
        assertEquals("1", quickThreadBadge(1))
        assertEquals("99", quickThreadBadge(99))
        assertEquals("99+", quickThreadBadge(100))
        assertEquals("99+", quickThreadBadge(4000))
    }

    @Test
    fun theStripSitsOnTheVisibleEdgeOfTheBarSoItAddsOnlyTheHeightWithoutTheEmptyTopGap() {
        assertEquals(0.dp, quickThreadsExtraInset(false))
        assertEquals(QUICK_THREADS_STRIP_HEIGHT - BOTTOM_BAR_TOP_GAP, quickThreadsExtraInset(true))
        assertEquals(36.dp, quickThreadsExtraInset(true))
    }
}
