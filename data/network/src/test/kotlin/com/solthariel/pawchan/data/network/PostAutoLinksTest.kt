package com.solthariel.pawchan.data.network

import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostAutoLinksTest {
    private fun links(document: PostDocument): List<Pair<String, String>> =
        document.runs.mapNotNull { run -> (run.link as? PostLink.External)?.let { run.text to it.url.value } }

    private fun webLinks(document: PostDocument): List<Pair<String, String>> =
        document.runs.mapNotNull { run -> (run.link as? PostLink.Web)?.let { run.text to it.url.value } }

    @Test
    fun fourChanTextWithABareAddressBecomesClickable() {
        val document = parseFourChanDocument("see https://example.com/a?b=1 now")

        assertEquals(listOf("https://example.com/a?b=1" to "https://example.com/a?b=1"), links(document))
        assertEquals("see https://example.com/a?b=1 now", document.plainText)
    }

    @Test
    fun wordBreaksInsideAnAddressDoNotCutTheLink() {
        val document = parseFourChanDocument("<a>x</a> https://exam<wbr>ple.com/very<wbr/>long end")

        assertEquals(listOf("https://example.com/verylong" to "https://example.com/verylong"), links(document))
        assertEquals("x https://example.com/verylong end", document.plainText)
    }

    @Test
    fun bracketsInsideTheAddressStayAndSurroundingOnesDoNot() {
        val wiki = parseFourChanDocument("(see https://en.wikipedia.org/wiki/Foo_(bar)).")
        val surrounded = parseFourChanDocument("[https://example.com/a],")

        assertEquals(listOf("https://en.wikipedia.org/wiki/Foo_(bar)"), links(wiki).map { it.first })
        assertEquals(listOf("https://example.com/a"), links(surrounded).map { it.first })
        assertEquals("(see https://en.wikipedia.org/wiki/Foo_(bar)).", wiki.plainText)
    }

    @Test
    fun uppercaseSchemeIsLinkedWithALowercaseScheme() {
        val document = parseFourChanDocument("HTTPS://Example.com/X")

        assertEquals(listOf("HTTPS://Example.com/X" to "https://Example.com/X"), links(document))
    }

    @Test
    fun wwwAndTelegramNeedAWordBoundaryOnFourChan() {
        val document = parseFourChanDocument("foowww.example.com a.t.me/x xt.me/y www.example.org t.me/chan")

        assertEquals(
            listOf("www.example.org" to "https://www.example.org", "t.me/chan" to "https://t.me/chan"),
            links(document),
        )
        assertEquals("foowww.example.com a.t.me/x xt.me/y www.example.org t.me/chan", document.plainText)
    }

    @Test
    fun fourChanKeepsTheTextExactlyWhenAnAddressIsGluedToAWord() {
        val document = parseFourChanDocument("словоhttps://x.com")

        assertEquals("словоhttps://x.com", document.plainText)
        assertEquals(listOf("https://x.com"), links(document).map { it.first })
    }

    @Test
    fun anAnchorIsNotLinkedTwice() {
        val document = parseFourChanDocument("<a href=\"https://a.example/\">https://a.example/</a>")

        assertEquals(listOf("https://a.example/" to "https://a.example/"), links(document))
        assertEquals(1, document.runs.size)
    }

    @Test
    fun httpAddressBecomesABrowserLinkAndIsNeverUpgraded() {
        val document = parseFourChanDocument("old http://example.com/a?b=1, and HTTP://Example.com/X")

        assertEquals(emptyList<Pair<String, String>>(), links(document))
        assertEquals(
            listOf(
                "http://example.com/a?b=1" to "http://example.com/a?b=1",
                "HTTP://Example.com/X" to "http://Example.com/X",
            ),
            webLinks(document),
        )
        assertEquals("old http://example.com/a?b=1, and HTTP://Example.com/X", document.plainText)
    }

    @Test
    fun httpAnchorsAreBrowserLinksOnBothSources() {
        val html = "<a href=\"http://old.example/x\">text</a>"
        val bare = PostDocumentParser.parseDvach("http://x.example")

        assertEquals(listOf("text" to "http://old.example/x"), webLinks(parseFourChanDocument(html)))
        assertEquals(listOf("text" to "http://old.example/x"), webLinks(PostDocumentParser.parseDvach(html)))
        assertEquals(listOf("http://x.example" to "http://x.example"), webLinks(bare))
    }

    @Test
    fun unsafeOrForeignSchemesNeverBecomeLinks() {
        listOf(
            "javascript:alert(1)",
            "intent://x#Intent;scheme=http;end",
            "file:///etc/passwd",
            "ftp://example.com",
            "http://",
        ).forEach { href ->
            val html = "<a href=\"$href\">x</a>"
            listOf(parseFourChanDocument(html), PostDocumentParser.parseDvach(html)).forEach { document ->
                assertEquals(href, emptyList<Pair<String, String>>(), links(document) + webLinks(document))
            }
        }
    }

    @Test
    fun addressesWithoutAHostAreNotLinks() {
        val document = parseFourChanDocument("https://. www., t.me/ https:// ")

        assertEquals(emptyList<Pair<String, String>>(), links(document))
    }

    @Test
    fun dvachStillSeparatesAGluedAddressAndGetsTheSameBracketRules() {
        val wiki = "https://en.wikipedia.org/wiki/Foo_(bar)"
        val document = PostDocumentParser.parseDvach("<p>Двачаt.me/x. Смотри $wiki.</p>")

        assertEquals("Двача t.me/x. Смотри $wiki.\n", document.plainText)
        assertEquals(listOf("t.me/x" to "https://t.me/x", wiki to wiki), links(document))
    }

    @Test
    fun bothSourcesFindTheSameAddressesInTheSameText() {
        listOf(
            "https://example.com/a_(b)_c",
            "(https://example.com/x)",
            "см. www.example.com, там",
            "HTTPS://EXAMPLE.COM/Q.",
            "t.me/chan!",
        ).forEach { text ->
            assertTrue(text, links(parseFourChanDocument(text)).isNotEmpty())
            assertEquals(text, links(parseFourChanDocument(text)), links(PostDocumentParser.parseDvach(text)))
        }
    }

    @Test fun anchorWithAnUpperCaseHttpsSchemeStaysAnExternalLink() {
        val link = PostAutoLinks.link("HTTPS://2ch.hk/b/res/1.html") as PostLink.External
        assertEquals("https://2ch.hk/b/res/1.html", link.url.value)
        assertTrue(PostAutoLinks.link("HTTP://example.test/") is PostLink.Web)
    }
}
