package com.solthariel.pawchan

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.WebUrl
import com.solthariel.pawchan.thread.EXTERNAL_TAG
import com.solthariel.pawchan.thread.PostLinkOpener
import com.solthariel.pawchan.thread.RichPostTextUi
import com.solthariel.pawchan.thread.richPostLinkAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PostWebLinkTest {
    private fun annotated(
        url: String,
        label: String = "link",
    ): AnnotatedString =
        buildAnnotatedString {
            pushStringAnnotation(EXTERNAL_TAG, url)
            append(label)
            pop()
        }

    @Test
    fun httpRunIsAnnotatedAsAClickableLinkWithTheTypedAddress() {
        val web = requireNotNull(WebUrl.parse("http://example.test/a"))
        val run = PostTextRun("http://example.test/a", link = PostLink.Web(web))
        val text = RichPostTextUi.create(PostDocument(listOf(run))).initialText
        val annotation = text.getStringAnnotations(EXTERNAL_TAG, 0, text.length).single()

        assertEquals("http://example.test/a", annotation.item)
    }

    @Test
    fun longPressFindsABrowserLinkButNeverAnUnsafeOne() {
        val found = richPostLinkAt(annotated("http://example.test/a"), 1)

        assertEquals("http://example.test/a", (found as? PostLink.Web)?.url?.value)
        assertNull(richPostLinkAt(annotated("javascript:alert(1)"), 1))
        assertNull(richPostLinkAt(annotated("intent://x#Intent;end"), 1))
    }

    @Test
    fun tappingAnHttpLinkOpensTheBrowserWithExactlyTheTypedAddress() {
        val opened = mutableListOf<String>()
        val opener = PostLinkOpener(null, null, null, null, null) { opened += it }

        opener.open("http://example.test/a?b=1")

        assertEquals(listOf("http://example.test/a?b=1"), opened)
    }
}
