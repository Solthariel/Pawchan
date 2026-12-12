package com.solthariel.pawchan.ffmpeg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OrphanedVideoTempsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun leftoverDownloadsFromAKilledProcessAreDeleted() {
        val cache = temporary.newFolder("cache")
        val left = File(cache, "neko-ffmpeg-123.media").apply { writeText("partial") }
        left.setLastModified(STARTED - HOUR)
        assertEquals(1, deleteOrphanedVideoTemps(cache, STARTED))
        assertFalse(left.exists())
    }

    @Test fun aFileOfAVideoOpenedSinceStartupIsKept() {
        val cache = temporary.newFolder("cache")
        val live = File(cache, "neko-ffmpeg-456.media").apply { writeText("playing") }
        live.setLastModified(STARTED + HOUR)
        assertEquals(0, deleteOrphanedVideoTemps(cache, STARTED))
        assertTrue(live.exists())
    }

    @Test fun onlyTheDownloadNamePatternIsTouched() {
        val cache = temporary.newFolder("cache")
        val others =
            listOf(
                File(cache, "keep.txt"),
                File(cache, "neko-ffmpeg-1.txt"),
                File(cache, "other-neko-ffmpeg-1.media"),
                File(cache, "123.media"),
            ).onEach {
                it.writeText("keep")
                it.setLastModified(STARTED - HOUR)
            }
        val folder = File(cache, "neko-ffmpeg-dir.media").apply { mkdirs() }
        assertEquals(0, deleteOrphanedVideoTemps(cache, STARTED))
        assertTrue(others.all(File::exists))
        assertTrue(folder.isDirectory)
    }

    @Test fun missingFolderIsAlreadyClean() {
        assertEquals(0, deleteOrphanedVideoTemps(File(temporary.root, "missing"), STARTED))
    }

    private companion object {
        const val STARTED = 1_800_000_000_000L
        const val HOUR = 3_600_000L
    }
}
