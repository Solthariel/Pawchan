package com.solthariel.pawchan.domain.filter

import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.PostTextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointCutTest {
    /** Cuts every whole-word match of [word], the way a phrase rule with point hiding does. */
    private fun cut(
        text: String,
        word: String,
    ): String {
        val pattern = Regex("(?<![\\p{L}\\p{N}_])${Regex.escape(word)}(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)
        val matches =
            pattern
                .findAll(text)
                .map { it.range }
                .toList()
        val ranges = pointCutRanges(text, matches)
        return text.filterIndexed { index, _ -> ranges.none { index in it } }
    }

    @Test fun oneSpaceRemainsWhereTheWordWasBetweenSpaces() {
        assertEquals("шла по шоссе", cut("шла саша по шоссе", "саша"))
        assertEquals("шла по шоссе", cut("шла по шоссе саша", "саша"))
        assertEquals("по шоссе", cut("саша по шоссе", "саша"))
    }

    @Test fun markFollowingTheWordLosesTheSpaceBeforeIt() {
        assertEquals("шла, по шоссе", cut("шла саша, по шоссе", "саша"))
        assertEquals("шла. Потом ушла", cut("шла саша. Потом ушла", "саша"))
    }

    @Test fun marksOnBothSidesOfTheWordMergeIntoOne() {
        assertEquals("слово, и", cut("слово, саша, и", "саша"))
        assertEquals("слово; и", cut("слово, саша; и", "саша"))
    }

    @Test fun aMatchOnHalfOfAnEmojiTakesTheWholeEmoji() {
        val text = "привет \uD83D\uDE00 пока"
        val high = text.indexOf('\uD83D')
        val ranges = pointCutRanges(text, listOf(high..high))
        assertEquals("привет пока", text.filterIndexed { index, _ -> ranges.none { index in it } })
    }

    @Test fun commaBeforeTheEndOfThePhraseGoesWithTheWord() {
        assertEquals("привет", cut("привет, саша", "саша"))
        assertEquals("привет!", cut("привет, саша!", "саша"))
        assertEquals("привет.", cut("привет, саша.", "саша"))
    }

    @Test fun markAfterTheWordAtTheStartOfALineGoesWithIt() {
        assertEquals("привет", cut("саша, привет", "саша"))
        assertEquals("!!!", cut("саша!!!", "саша"))
    }

    @Test fun emptyBracketsAndQuotesDisappearWithTheWord() {
        assertEquals("шла по шоссе", cut("шла (саша) по шоссе", "саша"))
        assertEquals("шла по шоссе", cut("шла «саша» по шоссе", "саша"))
    }

    @Test fun hyphenCompoundsLoseTheHyphenToo() {
        assertEquals("соня пришла", cut("саша-соня пришла", "саша"))
        assertEquals("иван пришёл", cut("иван-саша пришёл", "саша"))
    }

    @Test fun repeatedWordsAreCutOneAfterAnother() {
        assertEquals("по шоссе", cut("саша саша по шоссе", "саша"))
        assertEquals("шла по", cut("шла саша по саша", "саша"))
    }

    @Test fun aLineEmptiedByTheCutDisappearsWithItsBreak() {
        assertEquals("шла по шоссе", cut("саша\nшла по шоссе", "саша"))
        assertEquals("привет\nпока", cut("привет\nсаша\nпока", "саша"))
        assertEquals("привет", cut("привет\nсаша", "саша"))
    }

    @Test fun aCutAtTheTopTakesTheBlankLinesAfterItNotLeavingOneAtTheEdge() {
        assertEquals("привет", cut("кот\n\nпривет", "кот"))
        assertEquals("привет", cut("кот\n\n\nпривет", "кот"))
        assertEquals("привет", cut("кот  \n \nпривет", "кот"))
        assertEquals("  привет", cut("кот\n\n  привет", "кот"))
    }

    @Test fun aCutAtTheBottomTakesTheBlankLinesBeforeItNotLeavingOneAtTheEdge() {
        assertEquals("привет", cut("привет\n\nкот", "кот"))
        assertEquals("привет", cut("привет\n\n\nкот", "кот"))
        assertEquals("привет", cut("привет\nкот\n\n", "кот"))
        assertEquals("привет", cut("привет\n \nкот  ", "кот"))
    }

    @Test fun cutsAtBothEdgesLeaveTheTextWithoutBlankLinesAtEitherEnd() {
        assertEquals("привет", cut("кот\n\nпривет\n\nкот", "кот"))
        assertEquals("привет", cut("кот\n\nкот\n\nпривет\n\nкот\n\nкот", "кот"))
        assertEquals("", cut("кот\n\nкот", "кот"))
        assertEquals("", cut("\nкот\n", "кот"))
    }

    @Test fun blankLinesTheAuthorLeftInsideTheTextStayWhateverIsCutAtTheEdges() {
        assertEquals("а\n\nб", cut("кот\n\nа\n\nб\n\nкот", "кот"))
        assertEquals("а\n\nб", cut("а\n\nб\nкот", "кот"))
        assertEquals("а\n\n\nб", cut("а\n\nкот\n\nб", "кот"))
    }

    @Test fun textAtTheEdgesThatTheCutDidNotTouchKeepsItsBlankLines() {
        assertEquals("\nпривет\n\n", cut("\nпривет\n\n", "кот"))
        assertEquals("\nпривет пока\n", cut("\nпривет кот пока\n", "кот"))
    }

    @Test fun quoteMarkAtTheLineStartStays() {
        assertEquals("> пришла", cut("> саша пришла", "саша"))
    }

    @Test fun nothingMatchedMeansNothingCut() {
        assertTrue(pointCutRanges("шла по шоссе", emptyList()).isEmpty())
        assertEquals("шла по шоссе", cut("шла по шоссе", "саша"))
    }

    @Test fun cuttingEverythingLeavesAnEmptyText() {
        assertEquals("", cut("саша", "саша"))
    }

    @Test fun documentKeepsStylesAndNeverCutsLinksOrReferences() {
        val reference = PostLink.Reference(requireNotNull(PostId.parse(7)))
        val document =
            PostDocument(
                listOf(
                    PostTextRun(">>7", link = reference),
                    PostTextRun(" шла "),
                    PostTextRun("саша", styles = setOf(PostTextStyle.BOLD)),
                    PostTextRun(" по шоссе"),
                ),
            )
        val matches = listOf(0 until 3, 8 until 12)
        val cut = document.withoutMatches(matches)
        assertEquals(">>7 шла по шоссе", cut.plainText)
        assertEquals(reference, cut.runs.first().link)
        assertEquals(">>7", cut.runs.first().text)
        assertTrue(cut.runs.none { PostTextStyle.BOLD in it.styles })
    }

    @Test fun anUntouchedDocumentIsReturnedAsIs() {
        val document = PostDocument.plain("шла по шоссе")
        assertEquals(document, document.withoutMatches(emptyList()))
    }

    @Test fun matchesBeyondTheCapStayInTheTextAndTheFirstOnesInTheTextAreTheOnesCut() {
        val text = List(MAX_POINT_MATCHES + 50) { "кот" }.joinToString(" ")
        val matches = Regex("кот").findAll(text).map { it.range }.toList()
        val ranges = pointCutRanges(text, matches)
        val left = text.filterIndexed { index, _ -> ranges.none { index in it } }
        assertEquals(50, Regex("кот").findAll(left).count())
        assertTrue("the first word of the text is cut", ranges.any { 0 in it })
        assertTrue("the last word of the text is kept", ranges.none { text.length - 1 in it })
    }
}
