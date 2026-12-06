package com.solthariel.pawchan.domain.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Режим «Регулярное выражение»: синтаксис Java с флагами m и i, как на regex101. */
class RegexFilterTest {
    private fun regexRule(
        vararg expressions: String,
        exceptions: List<String> = emptyList(),
    ) = builderRule(ContentFilterMode.JAVA_REGEX, expressions.toList(), exceptions = exceptions)

    private fun ranges(
        rule: ContentFilterRule,
        text: String,
    ): List<IntRange>? = ContentFilterEngine(listOf(rule)).commentMatch(builderBoard, text)?.ranges

    @Test fun lineAnchorsWorkForEveryLineAndCaseIsIgnoredForCyrillic() {
        assertEquals(listOf(4..6), ranges(regexRule("^кот$"), "пёс\nКОТ\nлис"))
        assertNull(ranges(regexRule("^кот$"), "пёс и кот"))
    }

    @Test fun everyLineIsItsOwnExpressionAndAnyOfThemHides() {
        val rule = regexRule("соба(ка|ки)", "к[оа]т")
        assertEquals(listOf(4..9), ranges(rule, "Вот СОБАКИ тут"))
        assertEquals(listOf(0..2), ranges(rule, "Кат"))
        assertEquals(listOf(0..5, 7..9), ranges(rule, "собака кот"))
        assertNull(ranges(rule, "пёс"))
    }

    @Test fun commasAndQuantifiersBelongToTheExpression() {
        assertEquals(listOf(3..8), ranges(regexRule("(ха){3,}"), "ну хаХАха и что"))
        assertEquals(listOf(0..16), ranges(regexRule("купи.{0,20}дёшево"), "КУПИ слона ДЁШЕВО"))
        assertNull(contentFilterValidationError(regexRule(*Array(MAX_FILTER_VALUES) { "к{1,2}$it" })))
        assertNotNull(contentFilterValidationError(regexRule(*Array(MAX_FILTER_VALUES + 1) { "к$it" })))
    }

    @Test fun expressionThatAlsoMatchesNothingDoesNotHideEveryPost() {
        assertNull(ranges(regexRule("а*"), "ббб"))
        assertEquals(listOf(1..2), ranges(regexRule("а*"), "бааб"))
        assertNull(ranges(regexRule("^\\s*$"), "а\n\nб"))
    }

    @Test fun lookaroundsGiveWordBoundariesForAnyAlphabet() {
        assertEquals(listOf(5..7), ranges(regexRule("(?<![а-яё])кот(?![а-яё])"), "скот КОТ"))
    }

    @Test fun exceptionsStayLiteralWholeWords() {
        val rule = regexRule("к.т", exceptions = listOf("приют, найден хозяин"))
        assertNotNull(ranges(rule, "У меня кот"))
        assertNull(ranges(rule, "Кот ищет приют"))
        assertNull(ranges(rule, "Кит — найден хозяин"))
        assertNotNull(ranges(rule, "кот в приюте"))
    }

    @Test fun originalPostIsOneTextWithTheSubjectAsItsFirstLine() {
        val engine = ContentFilterEngine(listOf(regexRule("^котики$")))
        val subject = checkNotNull(engine.threadMatch(builderBoard, "Котики", "текст"))
        assertEquals(FilterMatchField.SUBJECT, subject.field)
        assertEquals(listOf(0..5), subject.ranges)
        val body = checkNotNull(engine.threadMatch(builderBoard, "тема", "раз\nкотики"))
        assertEquals(FilterMatchField.ORIGINAL_POST, body.field)
        assertEquals(listOf(4..9), body.ranges)
        assertNull(engine.threadMatch(builderBoard, "тема", "раз котики"))
    }

    @Test fun brokenOrEmptyExpressionIsRejectedAndNeverRuns() {
        for (broken in listOf("кот(", "[а-", "*кот", "(?<имя")) {
            assertEquals("Ошибка в регулярном выражении", contentFilterValidationError(regexRule("кот", broken)))
            assertNull(ranges(regexRule("кот", broken), "кот"))
        }
        for (empty in listOf(emptyList(), listOf(""), listOf("  ", "\n"))) {
            val rule = builderRule(ContentFilterMode.JAVA_REGEX, empty)
            assertEquals("Условие пустое", contentFilterValidationError(rule))
            assertNull(ranges(rule, "кот"))
        }
    }

    @Test
    fun validRegexIsActuallyAppliedToPostText() {
        val engine = ContentFilterEngine(listOf(regexRule("кот[а-я]+", "собака")))
        assertTrue(engine.comment(builderBoard, "котёнок и собака") != null)
        assertNull(engine.comment(builderBoard, "дом"))
    }
}
