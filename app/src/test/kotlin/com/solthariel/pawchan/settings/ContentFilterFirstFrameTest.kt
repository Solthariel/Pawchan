package com.solthariel.pawchan.settings

import com.solthariel.pawchan.navigation.defaultBoardAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentFilterFirstFrameTest {
    private val rules = listOf("кот", "пёс").map { newContentFilterRule(defaultBoardAddress(), it) }

    @Test
    fun theScreenHasItsRulesOnTheFirstFrame() {
        assertEquals(rules, firstFrameRules(rules, ""))
        assertEquals(rules, firstFrameRules(rules, "  "))
    }

    @Test
    fun aSearchStartsEmptyAndIsFilledInTheBackground() {
        assertTrue(firstFrameRules(rules, "кот").isEmpty())
        assertEquals(rules, rules.filter { it.matchesRuleSearch("") })
    }
}
