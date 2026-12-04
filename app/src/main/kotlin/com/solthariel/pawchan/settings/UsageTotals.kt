package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.statistics.UsageDay
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.usageTotals
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun usagePeriodTotals(
    days: List<UsageDay>,
    period: Int,
    today: LocalDate,
): Map<UsageMetric, Long> {
    val lower =
        when (period) {
            0 -> today.toEpochDay()
            1 -> today.withDayOfMonth(1).toEpochDay()
            else -> Long.MIN_VALUE
        }
    return usageTotals(days, lower, today.toEpochDay())
}

/** Первый день, за который есть данные, датой для строки меню ⋮; null — данных ещё нет. */
internal fun usageFirstDay(days: List<UsageDay>): String? =
    days.minOfOrNull { it.epochDay }?.let { LocalDate.ofEpochDay(it).format(USAGE_DATE_FORMAT) }

private val USAGE_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy")
