package com.solthariel.pawchan.domain.statistics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostCountTest {
    @Test fun commandMustBeASeparateToken() {
        listOf("/postcount", ">>237685217\n/postcount", "text /postcount more").forEach {
            assertTrue(hasPostCountCommand(it))
        }
        listOf("https://example.org/postcount", "/postcounter", "abc/postcount").forEach {
            assertFalse(hasPostCountCommand(it))
        }
    }

    @Test fun includesEveryMetricAndAllDaysWithoutChangingTheTypedPost() {
        val text = ">>237685217\n/postcount"
        val days =
            listOf(
                UsageDay(1, mapOf(UsageMetric.POSTS_SENT to 3)),
                UsageDay(50, mapOf(UsageMetric.POSTS_SENT to 4, UsageMetric.VIDEOS_OPENED to 8)),
            )
        val expanded = appendPostCount(text, days)
        assertTrue(expanded.startsWith(text + "\n\n"))
        assertTrue(expanded.contains("Отправлено постов: 7"))
        assertTrue(expanded.contains("Открыто видео: 8"))
        assertEquals(UsageMetric.entries.size + 4, expanded.lines().size)
        UsageMetric.entries.forEach { assertTrue(expanded.contains(it.usageLabel() + ":")) }
    }

    @Test fun emptyStatisticsContainsZeros() {
        val text = appendPostCount("/postcount", emptyList())
        UsageMetric.entries.forEach { assertTrue(text.contains(it.usageLabel() + ": 0")) }
    }

    @Test fun onlyTheEverydayCountersRemain() {
        val expected =
            listOf(
                "Открыто тредов",
                "Отправлено постов",
                "Создано тредов",
                "Получено ответов",
                "Открыто изображений",
                "Открыто видео",
                "Скачано файлов",
                "Отправлено жалоб",
                "Время в приложении",
            )
        assertEquals(expected, UsageMetric.entries.map { it.usageLabel() })
    }

    @Test fun timeInTheAppIsPrintedAsHoursAndMinutes() {
        assertEquals("0 мин", usageDuration(59))
        assertEquals("59 мин", usageDuration(3_599))
        assertEquals("1 ч 0 мин", usageDuration(3_600))
        assertEquals("26 ч 5 мин", usageDuration(93_900))
        assertEquals("7", usageValueText(UsageMetric.POSTS_SENT, 7))
        val days = listOf(UsageDay(1, mapOf(UsageMetric.TIME_IN_APP to 3_900L)))
        assertTrue(appendPostCount("/postcount", days).contains("Время в приложении: 1 ч 5 мин"))
    }
}
