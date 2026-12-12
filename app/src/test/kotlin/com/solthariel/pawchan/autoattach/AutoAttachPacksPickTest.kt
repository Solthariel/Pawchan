package com.solthariel.pawchan.autoattach

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoAttachPacksPickTest {
    private val files = listOf(AutoFile("1.png", 10L, "b"), AutoFile("1.png", 10L, "a"), AutoFile("2.png", 5L, "a"))

    private fun next(cursor: AutoCursor): AutoPick =
        requireNotNull(pickAutoFile(files, AutoAttachOrder.BY_DATE, cursor, AutoAttachEnd.RESTART) { 0 })

    @Test
    fun packsShareOneOrderAndKeepTheirNames() {
        val first = next(AutoCursor())
        val second = next(first.after)
        val third = next(second.after)
        assertEquals(listOf("a/2.png", "a/1.png", "b/1.png"), listOf(first, second, third).map { it.file.key })
    }

    @Test
    fun aShuffledLapNeverRepeatsAFileOfAnotherPackWithTheSameName() {
        var cursor = AutoCursor()
        val seen = mutableListOf<String>()
        repeat(files.size) {
            val pick = requireNotNull(pickAutoFile(files, AutoAttachOrder.SHUFFLE, cursor, AutoAttachEnd.STOP) { 0 })
            seen += pick.file.key
            cursor = pick.after
        }
        assertEquals(files.map { it.key }.toSet(), seen.toSet())
    }

    @Test
    fun theKeyOfASetDoesNotDependOnTheOrderPacksWereSwitchedOn() {
        assertEquals(packsKey(setOf("b", "a")), packsKey(setOf("a", "b")))
    }

    @Test
    fun namesEqualByNumberStillBothComeInTurn() {
        val twins = listOf(AutoFile("img1.png", 1L, "a"), AutoFile("img01.png", 1L, "a"))
        val first = requireNotNull(pickAutoFile(twins, AutoAttachOrder.BY_NAME, AutoCursor(), AutoAttachEnd.STOP) { 0 })
        val second = pickAutoFile(twins, AutoAttachOrder.BY_NAME, first.after, AutoAttachEnd.STOP) { 0 }
        assertEquals(setOf("img1.png", "img01.png"), setOf(first.file.name, second?.file?.name))
    }
}
