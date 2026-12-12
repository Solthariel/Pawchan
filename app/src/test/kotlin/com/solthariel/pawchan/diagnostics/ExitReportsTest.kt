package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class ExitReportsTest {
    private val environment = CrashEnvironment("0.1.56", 56, "release", "14 (API 34)", "Pixel 8", "arm64-v8a")

    private fun record(
        time: Long,
        pid: Int,
        reason: ExitReason,
        trace: ByteArray? = null,
    ) = ExitRecord(time, pid, reason, "desc $pid") { trace }

    @Test fun theFirstRunOnlyRemembersWhereToStart() {
        val records = listOf(record(10, 1, ExitReason.ANR), record(20, 2, ExitReason.CRASH_NATIVE))
        val plan = planExits(records, null) { false }
        assertTrue(plan.reports.isEmpty())
        assertEquals(20L, plan.processedUntil)
    }

    @Test fun onlyNewNativeCrashesHangsAndUnreportedJavaCrashesBecomeReports() {
        val records =
            listOf(
                record(5, 1, ExitReason.ANR),
                record(30, 2, ExitReason.ANR),
                record(40, 3, ExitReason.CRASH_NATIVE),
                record(50, 4, ExitReason.CRASH),
                record(60, 5, ExitReason.CRASH),
                record(70, 6, ExitReason.OTHER),
            )
        val plan = planExits(records, 10L) { it == 4 }
        assertEquals(listOf(2, 3, 5), plan.reports.map { it.pid })
        assertEquals(70L, plan.processedUntil)
    }

    @Test fun anAnrReportMasksTheSystemTrace() {
        val trace = "\"main\" at https://2ch.hk/b/res/1.html".toByteArray()
        val parts = exitReportParts(record(1, 7, ExitReason.ANR, trace), environment, listOf("I/x: y"))
        val text = crashReportText(parts, ZoneOffset.UTC)
        assertEquals(CrashKind.ANR, parts.kind)
        assertTrue("--- System ANR trace ---" in text)
        assertTrue("https://2ch.hk/…" in text)
        assertTrue("I/x: y" in text)
    }

    @Test fun aNativeReportWithoutATraceSaysSo() {
        val parts = exitReportParts(record(1, 7, ExitReason.CRASH_NATIVE), environment, null)
        val text = crashReportText(parts, ZoneOffset.UTC)
        assertTrue(NATIVE_TRACE_UNAVAILABLE in text)
        assertTrue(LOG_UNAVAILABLE in text)
    }

    @Test fun aJavaExitIsMarkedAsOneTheHandlerMissed() {
        assertEquals(CrashKind.JAVA_EXIT, exitReportParts(record(1, 7, ExitReason.CRASH), environment, null).kind)
    }

    @Test fun aStreamIsReadOnlyUpToTheLimit() {
        assertEquals(10, readAtMost(ByteArray(100).inputStream(), 10).size)
        assertEquals(5, readAtMost(ByteArray(5).inputStream(), 10).size)
    }
}
