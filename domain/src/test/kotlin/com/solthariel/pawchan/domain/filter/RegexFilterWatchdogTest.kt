package com.solthariel.pawchan.domain.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** Движок регулярных выражений нельзя прервать, поэтому зависший поиск бросают и больше не запускают. */
class RegexFilterWatchdogTest {
    @Test fun finishedSearchReturnsItsResultEvenWhenItFoundNothing() {
        assertEquals(listOf(1..2), RegexFilterWatchdog.search("watchdog-fast") { listOf(1..2) })
        assertEquals(emptyList<IntRange>(), RegexFilterWatchdog.search("watchdog-fast") { emptyList<IntRange>() })
        assertFalse(RegexFilterWatchdog.isRunaway("watchdog-fast"))
    }

    @Test fun runawaySearchIsAbandonedAndNotStartedAgain() {
        val runs = AtomicInteger()
        val slow = {
            runs.incrementAndGet()
            Thread.sleep(SLOW_SEARCH_MILLIS)
            listOf(0..0)
        }
        assertNull(RegexFilterWatchdog.search("watchdog-slow", SHORT_TIMEOUT_MILLIS, slow))
        assertTrue(RegexFilterWatchdog.isRunaway("watchdog-slow"))
        assertNull(RegexFilterWatchdog.search("watchdog-slow", SHORT_TIMEOUT_MILLIS, slow))
        assertEquals(1, runs.get())
        assertNotNull(RegexFilterWatchdog.search("watchdog-other") { listOf(0..0) })
    }

    @Test fun failureInsideTheEngineIsNoMatchAndDoesNotSwitchTheExpressionOff() {
        val failed: List<IntRange>? = RegexFilterWatchdog.search("watchdog-failure") { error("engine") }
        assertNull(failed)
        val overflowed: List<IntRange>? =
            RegexFilterWatchdog.search("watchdog-failure") { throw StackOverflowError("regex stack") }
        assertNull(overflowed)
        assertFalse(RegexFilterWatchdog.isRunaway("watchdog-failure"))
        assertEquals(listOf(3..4), RegexFilterWatchdog.search("watchdog-failure") { listOf(3..4) })
    }

    @Test fun ruleWhoseSearchRanAwayIsSwitchedOffUntilItsTextChanges() {
        val rule = builderRule(ContentFilterMode.JAVA_REGEX, listOf("зависший", "поиск"))
        val prepared = ContentFilterEngine(listOf(rule))
        assertNotNull(prepared.comment(builderBoard, "зависший"))
        RegexFilterWatchdog.search(rule.regexKey(), SHORT_TIMEOUT_MILLIS) {
            Thread.sleep(SLOW_SEARCH_MILLIS)
            emptyList<IntRange>()
        }
        assertEquals(
            "Выражение искало слишком долго и отключено до перезапуска. Упростите его",
            contentFilterValidationError(rule),
        )
        assertNull(contentFilterRecordValidationError(rule))
        assertNull(prepared.comment(builderBoard, "зависший"))
        assertNull(ContentFilterEngine(listOf(rule)).comment(builderBoard, "зависший"))
        val edited = rule.copy(condition = rule.condition.copy(values = listOf("зависший")))
        assertNull(contentFilterValidationError(edited))
        assertNotNull(ContentFilterEngine(listOf(edited)).comment(builderBoard, "зависший"))
    }
}

private const val SHORT_TIMEOUT_MILLIS = 50L
private const val SLOW_SEARCH_MILLIS = 5_000L
