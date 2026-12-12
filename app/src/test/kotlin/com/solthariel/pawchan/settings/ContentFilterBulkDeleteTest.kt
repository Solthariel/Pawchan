package com.solthariel.pawchan.settings

import com.solthariel.pawchan.navigation.defaultBoardAddress
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentFilterBulkDeleteTest {
    private val rules = listOf("кот", "пёс", "рыба").map { newContentFilterRule(defaultBoardAddress(), it) }

    @Test
    fun onlyTheSelectedRulesGoAndTheOrderOfTheRestStays() {
        val left = rules.withoutIds(setOf(rules[0].id, rules[2].id))
        assertEquals(listOf(rules[1]), left)
    }

    @Test
    fun anEmptySelectionAndUnknownIdsChangeNothing() {
        assertEquals(rules, rules.withoutIds(emptySet()))
        assertEquals(rules, rules.withoutIds(setOf("нет такого")))
    }
}
