package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CrashReportStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun store() = CrashReportStore(File(folder.root, "reports"))

    @Test fun aReportIsWrittenReadAndListedNewestFirst() {
        val store = store()
        store.write(CrashKind.JAVA, 1_000L, 10, "first")
        store.write(CrashKind.ANR, 2_000L, 11, "second")
        val list = store.reports()
        assertEquals(listOf(2_000L, 1_000L), list.map { it.timeMillis })
        assertEquals(listOf(CrashKind.ANR, CrashKind.JAVA), list.map { it.kind })
        assertEquals("first", store.read(list[1]))
        assertTrue(store.hasReportFor(10))
        assertFalse(store.hasReportFor(12))
    }

    @Test fun onlyTheLatestTenAreKept() {
        val store = store()
        for (time in 1..12) store.write(CrashKind.JAVA, time.toLong(), time, "r$time")
        assertEquals((12 downTo 3).map { it.toLong() }, store.reports().map { it.timeMillis })
    }

    @Test fun foreignAndTemporaryFilesAreNotReports() {
        val store = store()
        store.write(CrashKind.JAVA, 5L, 1, "x")
        File(store.directory, "crash-9-9-java.txt.tmp").writeText("half")
        File(store.directory, "notes.txt").writeText("mine")
        File(store.directory, ".shown").writeText("5")
        assertEquals(listOf(5L), store.reports().map { it.timeMillis })
    }

    @Test fun deletingOneOrAllRemovesOnlyReports() {
        val store = store()
        store.write(CrashKind.JAVA, 1L, 1, "a")
        store.write(CrashKind.JAVA, 2L, 2, "b")
        store.delete(store.reports().first())
        assertEquals(1, store.reports().size)
        File(store.directory, "notes.txt").writeText("mine")
        store.deleteAll()
        assertTrue(store.reports().isEmpty())
        assertTrue(File(store.directory, "notes.txt").exists())
    }

    @Test fun aHugeReportFitsTheByteLimitAlsoInMultibyteText() {
        assertTrue(fitBytes("a".repeat(1000), 100).size <= 100)
        val cyrillic = fitBytes("ж".repeat(500), 100)
        assertTrue(cyrillic.size <= 100)
        assertTrue(cyrillic.toString(Charsets.UTF_8).endsWith("[cut]\n"))
        assertEquals("short", fitBytes("short", 100).toString(Charsets.UTF_8))
    }

    @Test fun anUnwritableDirectoryGivesNullInsteadOfAnException() {
        val blocker = File(folder.root, "blocker").apply { writeText("file") }
        assertNull(CrashReportStore(File(blocker, "inside")).write(CrashKind.JAVA, 1L, 1, "x"))
        assertNotNull(store().write(CrashKind.JAVA, 1L, 1, "x"))
    }

    @Test fun reportsAreShownOnceByTheirTime() {
        val store = store()
        store.write(CrashKind.JAVA, 100L, 1, "a")
        store.write(CrashKind.JAVA, 200L, 2, "b")
        val stamps = CrashReportStamps(store.directory)
        assertEquals(listOf(200L, 100L), store.reports().notShown(stamps.shownUntil()).map { it.timeMillis })
        stamps.rememberShown(200L)
        assertTrue(store.reports().notShown(stamps.shownUntil()).isEmpty())
        assertNull(stamps.processedExitsUntil())
        stamps.rememberExits(300L)
        assertEquals(300L, stamps.processedExitsUntil())
    }
}
