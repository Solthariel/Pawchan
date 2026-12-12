package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.ZoneOffset

/** Patch 71: the report list label is "time · kind", and the log command is built from the process id only. */
class CrashReportLabelTest {
    private fun report(kind: CrashKind) = CrashReportFile(File("crash-1-2-java.txt"), 1_000_000_000_000L, 2, kind)

    @Test fun theLabelHasTheLocalTimeAndTheKindWord() {
        val label = crashReportLabel(report(CrashKind.ANR), ZoneOffset.UTC) { id -> "kind$id" }
        assertEquals("09.09 01:46 · kind${kindLabel(CrashKind.ANR)}", label)
    }

    @Test fun aJavaCrashAndALostJavaCrashShareOneWord() {
        assertEquals(kindLabel(CrashKind.JAVA), kindLabel(CrashKind.JAVA_EXIT))
    }

    @Test fun theLogcatCommandReadsOnlyTheGivenProcess() {
        val command = logcatCommand(4242, 400)
        assertEquals("--pid=4242", command.last())
        assertEquals("400", command[command.indexOf("-t") + 1])
    }
}
