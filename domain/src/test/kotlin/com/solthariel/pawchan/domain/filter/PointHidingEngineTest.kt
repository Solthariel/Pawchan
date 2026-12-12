package com.solthariel.pawchan.domain.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PointHidingEngineTest {
    private fun pointRule(
        mode: ContentFilterMode = ContentFilterMode.PHRASE,
        terms: List<String> = listOf("кот"),
        exceptions: List<String> = emptyList(),
        targets: ContentFilterTargets = ContentFilterTargets(),
    ): ContentFilterRule {
        val base = builderRule(mode, terms, exceptions = exceptions)
        return base.copy(targets = targets, options = base.options.copy(pointHiding = true))
    }

    private fun engine(rule: ContentFilterRule) = ContentFilterEngine(listOf(rule))

    @Test fun aPointRuleNeverHidesAPostOrAThread() {
        val engine = engine(pointRule())
        assertNull(engine.comment(builderBoard, "кот пришёл"))
        assertNull(engine.thread(builderBoard, "кот", "кот пришёл"))
    }

    @Test fun anOrdinaryRuleStillHidesAndReportsNoPoints() {
        val ordinary = ContentFilterEngine(listOf(builderRule()))
        assertNotNull(ordinary.comment(builderBoard, "кот пришёл"))
        assertTrue(ordinary.pointRanges(builderBoard, "кот пришёл", openingPost = false).isEmpty())
    }

    @Test fun everyMatchOfAPhraseIsReported() {
        val ranges = engine(pointRule()).pointRanges(builderBoard, "кот и Кот и котик", openingPost = false)
        assertEquals(listOf(0 until 3, 6 until 9), ranges)
    }

    @Test fun anyTermReportsMatchesOfAllTermsInTextOrder() {
        val rule = pointRule(ContentFilterMode.ANY_TERM, listOf("кот, пёс"))
        val ranges = engine(rule).pointRanges(builderBoard, "кот пёс кот", false)
        assertEquals(listOf(0 until 3, 4 until 7, 8 until 11), ranges)
    }

    @Test fun anExceptionKeepsTheWholeTextUncut() {
        val rule = pointRule(exceptions = listOf("пёс"))
        assertTrue(engine(rule).pointRanges(builderBoard, "кот и пёс", openingPost = false).isEmpty())
    }

    @Test fun regexReportsEveryNonEmptyMatch() {
        val rule = pointRule(ContentFilterMode.JAVA_REGEX, listOf("к[оа]т"))
        assertEquals(listOf(0 until 3, 4 until 7), engine(rule).pointRanges(builderBoard, "кот кат", false))
    }

    @Test fun scopeDecidesWhichPostIsCut() {
        val opOnly = engine(pointRule(targets = ContentFilterTargets(threads = true, comments = false)))
        assertEquals(1, opOnly.pointRanges(builderBoard, "кот", openingPost = true).size)
        assertTrue(opOnly.pointRanges(builderBoard, "кот", openingPost = false).isEmpty())
        val commentsOnly = engine(pointRule(targets = ContentFilterTargets(threads = false, comments = true)))
        assertTrue(commentsOnly.pointRanges(builderBoard, "кот", openingPost = true).isEmpty())
        assertEquals(1, commentsOnly.pointRanges(builderBoard, "кот", openingPost = false).size)
    }

    @Test fun theModeThatNeedsEveryWordCannotCutAndIsRejectedAsARule() {
        val rule = pointRule(ContentFilterMode.ALL_TERMS, listOf("кот", "пёс"))
        assertNotNull(contentFilterRecordValidationError(rule))
        assertTrue(engine(rule).pointRanges(builderBoard, "кот пёс", openingPost = false).isEmpty())
    }

    @Test fun manyMatchesAreCappedSoOnePostCannotStallTheScreen() {
        val text = List(MAX_POINT_MATCHES * 2) { "кот" }.joinToString(" ")
        assertEquals(MAX_POINT_MATCHES, engine(pointRule()).pointRanges(builderBoard, text, openingPost = false).size)
    }

    @Test fun everyRuleKeepsItsOwnMatchesSoACallerCanTellWhichOneCut() {
        val cat = pointRule().copy(id = "cat")
        val dog = pointRule(terms = listOf("пёс")).copy(id = "dog")
        val match = checkNotNull(ContentFilterEngine(listOf(cat, dog)).pointMatch(builderBoard, "пёс и кот", false))
        assertEquals(listOf("cat", "dog"), match.hits.map { it.rule.id })
        assertEquals(listOf(6 until 9), match.hits[0].ranges)
        assertEquals(listOf(0 until 3), match.hits[1].ranges)
        assertEquals(listOf(0 until 3, 6 until 9), match.ranges)
        assertEquals("cat", match.rule.id)
    }
}
