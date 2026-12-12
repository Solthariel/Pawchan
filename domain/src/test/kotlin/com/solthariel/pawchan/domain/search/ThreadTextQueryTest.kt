package com.solthariel.pawchan.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThreadTextQueryTest {
    @Test
    fun everyWordBecomesAQuotedPrefix() {
        assertEquals("\"Привет*\" \"мир*\"", threadTextMatchExpression("Привет, мир!"))
    }

    @Test
    fun searchOperatorsAreQuotedAwayNotInterpreted() {
        assertEquals("\"foo*\" \"OR*\" \"bar*\"", threadTextMatchExpression("\"foo\" OR bar*"))
        assertEquals("\"NEAR*\" \"3*\" \"x*\"", threadTextMatchExpression("NEAR/3 x"))
    }

    @Test
    fun aQueryWithoutALongEnoughWordFindsNothing() {
        assertNull(threadTextMatchExpression(""))
        assertNull(threadTextMatchExpression("   "))
        assertNull(threadTextMatchExpression("а"))
        assertNull(threadTextMatchExpression("!? - ,"))
        assertNull(threadTextMatchExpression("a b c"))
    }

    @Test
    fun oneLongWordIsEnoughEvenNextToShortOnes() {
        assertEquals("\"мир*\" \"п*\"", threadTextMatchExpression("мир п"))
    }

    @Test
    fun theNumberAndTheLengthOfWordsAreCapped() {
        val many = (1..12).joinToString(" ") { "слово$it" }
        assertEquals(8, threadTextMatchExpression(many)?.split(" ")?.size)
        val long = "я".repeat(100)
        assertEquals("\"${"я".repeat(40)}*\"", threadTextMatchExpression(long))
    }

    @Test
    fun digitsAndMixedScriptsAreWords() {
        assertEquals("\"2ch*\" \"тред42*\"", threadTextMatchExpression("2ch тред42"))
    }
}
