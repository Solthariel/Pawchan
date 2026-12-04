package com.solthariel.pawchan.domain.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ContentFilterValidationTest {
    @Test fun onlyCurrentModesExecute() {
        for (mode in ContentFilterMode.entries) {
            val rule = builderRule(mode)
            val current = mode.isCurrentFilterMode
            assertEquals(current, contentFilterValidationError(rule) == null)
            assertEquals(current, ContentFilterEngine(listOf(rule)).comment(builderBoard, "кот") != null)
        }
        val expected =
            listOf(
                ContentFilterMode.PHRASE,
                ContentFilterMode.ANY_TERM,
                ContentFilterMode.ALL_TERMS,
                ContentFilterMode.JAVA_REGEX,
            )
        assertEquals(expected, ContentFilterMode.entries.filter { it.isCurrentFilterMode })
    }

    @Test fun removedRegexRecordsStayRejectedNextToTheNewExpressionMode() {
        assertEquals(
            "Старый формат правил больше не поддерживается",
            contentFilterValidationError(builderRule(ContentFilterMode.REGEX)),
        )
        assertNull(contentFilterValidationError(builderRule(ContentFilterMode.JAVA_REGEX)))
    }

    @Test fun emptyAndOversizeInputsAreRejectedWithoutTruncating() {
        val rule = builderRule()
        for (terms in listOf(emptyList(), listOf("  "), List(129) { "x" }, listOf("x".repeat(32769)))) {
            assertNotNull(contentFilterValidationError(rule.copy(condition = rule.condition.copy(values = terms))))
        }
        assertNotNull(
            contentFilterValidationError(rule.copy(options = rule.options.copy(exceptions = List(129) { "x" }))),
        )
        assertNotNull(
            contentFilterValidationError(
                rule.copy(options = rule.options.copy(exceptions = listOf("x".repeat(32769)))),
            ),
        )
    }

    @Test fun phraseRequiresOneTermAndBuilderRequiresAtLeastOnePostKind() {
        val rule = builderRule(terms = listOf("кот", "собака"))
        assertNotNull(contentFilterValidationError(rule))
        assertNotNull(
            contentFilterValidationError(
                builderRule().copy(targets = ContentFilterTargets(threads = false, comments = false)),
            ),
        )
        assertNull(
            contentFilterValidationError(builderRule(ContentFilterMode.ALL_TERMS, listOf("кот", "собака"))),
        )
    }
}
