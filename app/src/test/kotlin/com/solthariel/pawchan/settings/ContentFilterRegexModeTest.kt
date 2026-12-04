package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.filter.ContentFilterConditionSpec
import com.solthariel.pawchan.domain.filter.ContentFilterMode
import com.solthariel.pawchan.domain.filter.contentFilterValidationError
import com.solthariel.pawchan.navigation.defaultBoardAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Режим «Регулярное выражение» в редакторе автоскрытия. */
class ContentFilterRegexModeTest {
    private val base = newContentFilterRule(defaultBoardAddress(), "кот")

    private fun regexRule(vararg expressions: String) =
        base.copy(condition = ContentFilterConditionSpec(ContentFilterMode.JAVA_REGEX, expressions.toList()))

    @Test fun everyLineOfTheFieldIsOneExpressionWithItsCommasAndSpaces() {
        val draft = ContentFilterDraft(base)
        draft.selectMode(ContentFilterMode.JAVA_REGEX)
        draft.text = "  ^кот$  \n\n(ха){3,}, но не это\n"
        val rule = draft.rule(base)
        assertEquals(ContentFilterMode.JAVA_REGEX, rule.mode)
        assertEquals(listOf("^кот$", "(ха){3,}, но не это"), rule.values)
        assertNull(contentFilterValidationError(rule))
        assertEquals("^кот$\n(ха){3,}, но не это", ContentFilterDraft(rule).text)
    }

    @Test fun modeHasItsOwnLabelAndHintAndStaysOutOfTheRowOfLiteralModes() {
        assertEquals("Регулярное выражение", filterModeLabel(ContentFilterMode.JAVA_REGEX))
        assertTrue(filterModeHint(ContentFilterMode.JAVA_REGEX.name).startsWith("Выражение Java с флагами m и i."))
        assertEquals("Неподдерживаемый формат", filterModeLabel(ContentFilterMode.REGEX))
        assertFalse(ContentFilterMode.JAVA_REGEX in FILTER_EDITOR_MODES)
    }

    @Test fun probeHighlightsWhatTheExpressionsFound() {
        val result = filterProbeResult(regexRule("соба(ка|ки)", "^кот$"), "Вот СОБАКИ тут\nкот")
        assertTrue(result.matched)
        assertEquals("Пост будет скрыт. Найдено: «СОБАКИ», «кот»", result.caption)
        assertEquals(2, result.preview.spanStyles.size)
        assertFalse(filterProbeResult(regexRule("^кот$"), "котик").matched)
    }

    @Test fun brokenExpressionMakesTheProbeUnavailableInsteadOfSayingThePostStaysVisible() {
        val broken = regexRule("кот(")
        assertEquals("Ошибка в регулярном выражении", contentFilterValidationError(broken))
        val result = filterProbeResult(broken, "кот")
        assertFalse(result.matched)
        assertEquals("Проверка недоступна: исправьте условие", result.caption)
        assertTrue(result.preview.spanStyles.isEmpty())
    }

    @Test fun emptyExpressionIsShownInsideTheFieldAsInOtherModes() {
        assertEquals("Условие пустое", contentFilterValidationError(regexRule()))
        assertTrue(filterEmptyErrorIsInline("Условие пустое", ""))
    }
}
