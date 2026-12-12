package com.solthariel.pawchan.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardInformationLineTest {
    @Test
    fun theLabelEndsAtTheFirstColon() {
        assertEquals("Имя по умолчанию:" to "Аноним", splitInformationLine("Имя по умолчанию: Аноним"))
        assertEquals("Лимит:" to "a: b", splitInformationLine("Лимит: a: b"))
    }

    @Test
    fun theFullWidthColonOfTheJapaneseStringsSplitsToo() {
        assertEquals("デフォルト名：" to "匿名", splitInformationLine("デフォルト名：匿名"))
    }

    @Test
    fun aLineWithoutALabelOrWithoutAValueStaysWhole() {
        assertNull(splitInformationLine("Темы включены"))
        assertNull(splitInformationLine(": значение"))
        assertNull(splitInformationLine("Метка:"))
    }
}
