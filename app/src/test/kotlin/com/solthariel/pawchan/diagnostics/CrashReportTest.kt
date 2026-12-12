package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class CrashReportTest {
    private val environment = CrashEnvironment("0.1.56", 56, "release", "14 (API 34)", "Google Pixel 8", "arm64-v8a")

    @Test fun theHeaderNamesVersionPhoneProcessAndThread() {
        val parts = CrashReportParts(CrashKind.JAVA, 0L, 4242, environment, thread = "main")
        val lines = crashReportText(parts, ZoneOffset.UTC).lines()
        assertEquals("Pawchan crash report v1", lines[0])
        assertEquals("Kind: java", lines[1])
        assertEquals("Time: 1970-01-01 00:00:00.000 +00:00", lines[2])
        assertEquals("App: 0.1.56 (56) release", lines[3])
        assertEquals("Device: Google Pixel 8, ABI: arm64-v8a", lines[5])
        assertEquals("Process: 4242, thread: main", lines[6])
    }

    @Test fun theStackKeepsClassesAndFramesAndMasksMessagesAndCauses() {
        val error = IllegalStateException("boom https://2ch.hk/b/res/1.html", java.io.IOException("cookie: a=b"))
        val text = crashStackText(error)
        assertTrue(text.startsWith("java.lang.IllegalStateException: boom https://2ch.hk/…\n"))
        assertTrue("\tat com.solthariel.pawchan" in text)
        assertTrue("Caused by: java.io.IOException: cookie: ***" in text)
    }

    @Test fun aCircularCauseDoesNotLoop() {
        val first = RuntimeException("a")
        val second = RuntimeException("b", first)
        first.initCause(second)
        assertTrue("CIRCULAR REFERENCE" in crashStackText(first))
    }

    @Test fun aLogKeepsItsEndAndAStackKeepsItsStart() {
        assertEquals(LOG_UNAVAILABLE, logSection("Log", null).body)
        val log = logSection("Log", List(2000) { "x".repeat(50) })
        assertTrue(log.body.startsWith("\n[cut]\n"))
        assertTrue(log.body.length <= MAX_SECTION_CHARS + 8)
        val stack = headSection("Stack", "s".repeat(MAX_SECTION_CHARS + 10))
        assertTrue(stack.body.endsWith("[cut]\n"))
        assertEquals("short", headSection("Stack", "short").body)
    }

    @Test fun theJournalHasTheSameHeaderAsAReport() {
        val text = journalText(0L, environment, listOf("I/Pawchan: https://2ch.hk/b/res/5.html"), ZoneOffset.UTC)
        assertTrue(text.startsWith("Pawchan log v1\nTime: 1970-01-01"))
        assertTrue("I/Pawchan: https://2ch.hk/…" in text)
    }
}
