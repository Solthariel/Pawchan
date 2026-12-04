package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.statistics.UsageDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Строка «Первые данные» в меню статистики называет самый ранний сохранённый день. */
class UsageFirstDayTest {
    @Test fun theEarliestSavedDayIsPrintedAsADate() {
        val days =
            listOf(
                UsageDay(LocalDate.of(2026, 12, 3).toEpochDay(), emptyMap()),
                UsageDay(LocalDate.of(2026, 11, 28).toEpochDay(), emptyMap()),
            )
        assertEquals("28.11.2026", usageFirstDay(days))
    }

    @Test fun withoutSavedDaysThereIsNoDate() {
        assertNull(usageFirstDay(emptyList()))
    }
}
