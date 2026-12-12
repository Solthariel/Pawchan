package com.solthariel.pawchan

import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.thread.FileLinkOutcome
import com.solthariel.pawchan.thread.FilePostLookup
import com.solthariel.pawchan.thread.PostLinkTarget
import com.solthariel.pawchan.thread.openInPreview
import com.solthariel.pawchan.thread.outcome
import com.solthariel.pawchan.thread.previewReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PostLinkActionsTest {
    private val thread = defaultThreadAddress(100)

    private fun reference(post: Long) = PostLink.Reference(requireNotNull(PostId.parse(post)), thread)

    @Test fun aPostLinkPreviewsThatPost() {
        assertEquals(reference(105), PostLinkTarget("u", thread, postId = 105).previewReference())
    }

    @Test fun aThreadLinkPreviewsItsOpeningPost() {
        assertEquals(reference(100), PostLinkTarget("u", thread).previewReference())
        assertEquals(reference(100), PostLinkTarget("u", thread, postId = 100).previewReference())
    }

    @Test fun aLinkWithoutAThreadHasNothingToPreview() {
        assertNull(PostLinkTarget("https://example.org").previewReference())
    }

    @Test fun theMenuRowOpensAnOverlayAndDoesNotNavigateWhenThereIsARouter() {
        val previews = mutableListOf<PostLink.Reference>()
        var navigated = 0
        PostLinkTarget("u", thread, postId = 105).openInPreview({ previews += it }) { navigated++ }
        assertEquals(listOf(reference(105)), previews)
        assertEquals(0, navigated)
    }

    @Test fun withoutARouterTheMenuRowStillLeadsToTheThread() {
        var navigated = 0
        PostLinkTarget("u", thread, postId = 105).openInPreview(null) { navigated++ }
        assertEquals(1, navigated)
    }

    @Test fun aLinkWithNothingToPreviewFallsBackToNavigation() {
        val previews = mutableListOf<PostLink.Reference>()
        var navigated = 0
        PostLinkTarget("u").openInPreview({ previews += it }) { navigated++ }
        assertEquals(emptyList<PostLink.Reference>(), previews)
        assertEquals(1, navigated)
    }

    @Test fun aFoundFilePostIsPreviewedLikeAReference() {
        assertEquals(FileLinkOutcome.Preview(reference(7)), FilePostLookup.Found(7).outcome(thread))
        assertEquals(FileLinkOutcome.Preview(reference(100)), FilePostLookup.Found(100).outcome(thread))
    }

    @Test fun aMissingFilePostOnlyTellsSo() {
        assertEquals(FileLinkOutcome.Missing, FilePostLookup.Missing.outcome(thread))
    }

    @Test fun aThreadThatCouldNotBeLoadedStillOpensAsAThread() {
        assertEquals(FileLinkOutcome.OpenThread(thread), FilePostLookup.Unavailable.outcome(thread))
    }
}
