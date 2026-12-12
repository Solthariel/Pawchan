package com.solthariel.pawchan.domain.filter

import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.PostTextStyle
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.WebUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostDocumentCutTest {
    private fun web(address: String) = PostTextRun(address, link = PostLink.Web(checkNotNull(WebUrl.parse(address))))

    private fun secure(address: String): PostTextRun {
        val url = checkNotNull(RemoteUrl.parse(address))
        return PostTextRun(address, link = PostLink.External(url))
    }

    private fun matches(
        document: PostDocument,
        word: String,
    ): List<IntRange> = Regex(Regex.escape(word)).findAll(document.plainText).map { it.range }.toList()

    @Test fun aMatchInsideAWebLinkRemovesTheWholeLink() {
        val link = web("http://a.example/саша/x")
        val document = PostDocument(listOf(PostTextRun("шла "), link, PostTextRun(" по шоссе")))
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("шла по шоссе", cut.plainText)
        assertTrue(cut.runs.none { it.link != null })
    }

    @Test fun aMatchInsideAnHttpsLinkRemovesTheWholeLinkToo() {
        val link = secure("https://a.example/саша")
        val document = PostDocument(listOf(PostTextRun("шла "), link, PostTextRun(" по шоссе")))
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("шла по шоссе", cut.plainText)
        assertTrue(cut.runs.none { it.link != null })
    }

    @Test fun aMatchThatStartsInTextAndEndsInALinkRemovesTheLinkToTheEnd() {
        val document = PostDocument(listOf(PostTextRun("шла по "), web("http://a.example/x")))
        val cut = document.withoutMatches(listOf(4..10))
        assertEquals("шла", cut.plainText)
    }

    @Test fun otherLinksAndStylesStayWhenOneLinkGoes() {
        val document =
            PostDocument(
                listOf(
                    web("http://a.example/саша"),
                    PostTextRun(" и "),
                    secure("https://b.example/x"),
                    PostTextRun(" жирно", styles = setOf(PostTextStyle.BOLD)),
                ),
            )
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("и https://b.example/x жирно", cut.plainText)
        assertEquals(1, cut.runs.count { it.link != null })
        val lastRun = cut.runs.last()
        assertTrue(PostTextStyle.BOLD in lastRun.styles)
    }

    @Test fun aLinkOnItsOwnLineAtAnEdgeLeavesNoBlankLineAtThatEdge() {
        val document =
            PostDocument(
                listOf(
                    web("http://a.example/саша"),
                    PostTextRun("\n\nшла по шоссе\n\n"),
                    secure("https://b.example/саша"),
                ),
            )
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("шла по шоссе", cut.plainText)
        assertTrue(cut.runs.none { it.link != null })
    }

    @Test fun aLinkInTheMiddleOfTheTextKeepsTheAuthorsBlankLinesAroundIt() {
        val document = PostDocument(listOf(PostTextRun("а\n\n"), web("http://a.example/саша"), PostTextRun("\n\nб")))
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("а\n\n\nб", cut.plainText)
    }

    @Test fun aLinkWithoutAMatchIsLeftWhole() {
        val document = PostDocument(listOf(PostTextRun("саша "), web("http://a.example/x")))
        val cut = document.withoutMatches(matches(document, "саша"))
        assertEquals("http://a.example/x", cut.plainText)
        assertEquals(document.runs[1], cut.runs.single())
    }

    @Test fun referencesAndServerMarkedAnswersAreNeverCut() {
        val reference = PostLink.Reference(requireNotNull(PostId.parse(7)))
        val document =
            PostDocument(
                listOf(
                    PostTextRun("шла саша "),
                    PostTextRun(">>7", link = reference),
                    PostTextRun(" и саша ответил", monkeyBlock = 1),
                ),
            )
        val cut = document.withoutMatches(matches(document, "саша") + matches(document, ">>7"))
        assertEquals("шла >>7 и саша ответил", cut.plainText)
        assertEquals(reference, cut.runs[1].link)
        assertEquals(1, cut.runs.last().monkeyBlock)
    }

    @Test fun thePlanGrowsAMatchOverItsLinkAndSkipsAMatchInsideAKeptRange() {
        val text = "шла саша http://a.example/саша >>7"
        val link = 9..29
        val reference = 31..33
        val plan = pointCutPlan(text, listOf(4..7, 26..29, 32..32), links = listOf(link), kept = listOf(reference))
        assertEquals(listOf(4..7, 9..29), plan.found)
        assertEquals("шла >>7", text.filterIndexed { index, _ -> plan.deleted.none { index in it } })
    }

    @Test fun thePlanWithNothingToCutIsEmpty() {
        val plan = pointCutPlan("шла по шоссе", emptyList())
        assertTrue(plan.found.isEmpty())
        assertTrue(plan.deleted.isEmpty())
    }

    @Test fun matchesPastTheCapAreNeitherCutNorReportedAsCut() {
        val text = List(MAX_POINT_MATCHES + 20) { "кот" }.joinToString(" ")
        val matches = Regex("кот").findAll(text).map { it.range }.toList()
        val plan = pointCutPlan(text, matches)
        assertEquals(MAX_POINT_MATCHES, plan.found.size)
        assertEquals(matches.take(MAX_POINT_MATCHES), plan.found)
        val left = text.filterIndexed { index, _ -> plan.deleted.none { index in it } }
        assertEquals(20, Regex("кот").findAll(left).count())
    }
}
