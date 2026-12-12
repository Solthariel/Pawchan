package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CrashCaptureTest {
    @get:Rule val folder = TemporaryFolder()
    private val environment = CrashEnvironment("0.1.56", 56, "release", "14 (API 34)", "Pixel 8", "arm64-v8a")

    @Test fun theReportIsWrittenAndTheCrashGoesOnToTheSystem() {
        val store = CrashReportStore(File(folder.root, "reports"))
        var passed: Throwable? = null
        val capture =
            CrashCapture(
                store,
                { environment },
                Thread.UncaughtExceptionHandler { _, error -> passed = error },
                { 4242 },
                { listOf("I/Pawchan: started") },
            ) { 1_000L }
        val error = IllegalStateException("boom https://2ch.hk/b/res/1.html")
        capture.uncaughtException(Thread.currentThread(), error)
        val report = store.reports().single()
        assertEquals(CrashKind.JAVA, report.kind)
        assertEquals(4242, report.pid)
        val text = store.read(report).orEmpty()
        assertTrue("IllegalStateException: boom https://2ch.hk/…" in text)
        assertTrue("I/Pawchan: started" in text)
        assertSame(error, passed)
    }

    @Test fun aFailingStillPassesTheCrashOn() {
        val blocker = File(folder.root, "blocker").apply { writeText("file") }
        var passed = 0
        val capture =
            CrashCapture(
                CrashReportStore(File(blocker, "inside")),
                { environment },
                Thread.UncaughtExceptionHandler { _, _ -> passed++ },
                { 1 },
                { throw IllegalStateException("no log") },
            )
        capture.uncaughtException(Thread.currentThread(), RuntimeException("x"))
        assertEquals(1, passed)
    }
}
