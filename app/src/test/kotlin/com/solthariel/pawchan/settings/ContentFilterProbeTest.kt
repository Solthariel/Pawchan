package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.filter.ContentFilterConditionSpec
import com.solthariel.pawchan.domain.filter.ContentFilterMode
import com.solthariel.pawchan.domain.filter.ContentFilterOptions
import com.solthariel.pawchan.navigation.defaultBoardAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentFilterProbeTest {
    @Test fun probeDoesNotJoinTwoCopiesOfTheTextAndInventAPhrase() {
        val rule = newContentFilterRule(defaultBoardAddress(), "собака\nкот")
        assertFalse(filterProbeResult(rule, "кот собака").matched)
    }

    @Test
    fun literalProbeReportsTheActualSourceAndNotRegexInterpretation() {
        val rule =
            newContentFilterRule(defaultBoardAddress()).copy(
                condition = ContentFilterConditionSpec(ContentFilterMode.PHRASE, listOf("ГОЛОВА")),
            )
        val result = filterProbeResult(rule, "Денег много; ГОЛОВА, дай немного!")
        assertTrue(result.matched)
        assertTrue(result.caption.contains("«ГОЛОВА»"))
        assertEquals(1, result.preview.spanStyles.size)
    }

    @Test
    fun differentWordFormsDoNotProduceAnInventedMatchingFragment() {
        val rule = newContentFilterRule(defaultBoardAddress(), "голова дай денег")
        val result = filterProbeResult(rule, "головы дайте деньги")
        assertFalse(result.matched)
        assertEquals("Пост останется видимым", result.caption)
        assertTrue(result.preview.spanStyles.isEmpty())
    }

    private fun pointRule(word: String) =
        newContentFilterRule(defaultBoardAddress(), word).copy(options = ContentFilterOptions(pointHiding = true))

    @Test
    fun pointRuleProbeSaysWhatIsCutAndWhatIsLeft() {
        val result = filterProbeResult(pointRule("саша"), "шла саша по шоссе")
        assertTrue(result.matched)
        assertEquals("Будет вырезано: «саша»", result.caption)
        assertEquals("Останется: «шла по шоссе»", result.detail)
    }

    @Test
    fun pointRuleProbeCutsAWholeLinkAndEmptiesAPostOfOnlyTheMatch() {
        val link = filterProbeResult(pointRule("саша"), "см http://a.example/саша тут")
        assertEquals("Будет вырезано: «http://a.example/саша»", link.caption)
        assertEquals("Останется: «см тут»", link.detail)
        val empty = filterProbeResult(pointRule("саша"), "саша")
        assertEquals("Ничего не останется: пост будет без текста", empty.detail)
    }

    @Test
    fun pointRuleProbeLeavesAReferenceAndSaysNothingIsCut() {
        val result = filterProbeResult(pointRule("7"), "см >>7")
        assertFalse(result.matched)
        assertEquals("Ничего не будет вырезано", result.caption)
    }
}
