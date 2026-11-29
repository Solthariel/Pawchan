package com.solthariel.pawchan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.solthariel.pawchan.domain.statistics.UsageDay
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.settings.UsagePeriodOptions
import com.solthariel.pawchan.settings.UsageStatisticsPager
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class UsageStatisticsSwipeRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun swipesAndButtonsChangeTheSamePeriod() {
        lateinit var pager: PagerState
        val today = LocalDate.of(2026, 10, 16)
        val metric = UsageMetric.POSTS_SENT
        val days =
            listOf(
                UsageDay(today.toEpochDay(), mapOf(metric to 2L)),
                UsageDay(today.minusDays(1).toEpochDay(), mapOf(metric to 3L)),
                UsageDay(today.minusMonths(1).toEpochDay(), mapOf(metric to 5L)),
            )
        compose.setContent {
            MaterialTheme {
                pager = rememberPagerState(pageCount = { 3 })
                val scope = rememberCoroutineScope()
                Column {
                    UsagePeriodOptions(pager.currentPage) { scope.launch { pager.animateScrollToPage(it) } }
                    UsageStatisticsPager(pager, days, today)
                }
            }
        }
        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithTag("usage-statistics-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, pager.currentPage) }
        compose.onNodeWithText("Месяц").assertIsSelected()
        compose.onNodeWithText("5").assertIsDisplayed()
        compose.onNodeWithTag("usage-statistics-pager").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(2, pager.currentPage) }
        compose.onNodeWithText("Всё время").assertIsSelected()
        compose.onNodeWithText("10").assertIsDisplayed()
        compose.onNodeWithTag("usage-statistics-pager").performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(1, pager.currentPage) }
        compose.onNodeWithText("Сегодня").performClick()
        compose.runOnIdle { assertEquals(0, pager.currentPage) }
        compose.onNodeWithText("Сегодня").assertIsSelected()
    }
}
