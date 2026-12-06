package com.solthariel.pawchan.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ComponentVersionRowsTest {
    @Test fun versionIsEverythingAfterTheLastSpace() {
        val rows = componentVersionRows("Gradle 9.6.1\nCompose BOM 2026.09.00\nmpv-android 2026-09-17")
        assertEquals(listOf("Gradle" to "9.6.1", "Compose BOM" to "2026.09.00", "mpv-android" to "2026-09-17"), rows)
    }

    @Test fun blankLinesAreSkippedAndALineWithoutVersionKeepsItsName() {
        val rows = componentVersionRows("\n  Kotlin 2.2.10  \n\nOkHttp\n")
        assertEquals(listOf("Kotlin" to "2.2.10", "OkHttp" to ""), rows)
    }
}
