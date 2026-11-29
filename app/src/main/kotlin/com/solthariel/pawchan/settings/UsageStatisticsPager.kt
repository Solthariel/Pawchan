package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.solthariel.pawchan.domain.statistics.UsageDay
import java.time.LocalDate

@Composable
internal fun UsageStatisticsPager(
    pager: PagerState,
    days: List<UsageDay>,
    today: LocalDate,
) {
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("usage-statistics-pager")) { page ->
        val values = remember(days, page, today) { usagePeriodTotals(days, page, today) }
        UsageStatisticsList(values, Modifier.fillMaxSize())
    }
}
