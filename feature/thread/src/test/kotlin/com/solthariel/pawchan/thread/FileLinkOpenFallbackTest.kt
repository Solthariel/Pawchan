package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileLinkOpenFallbackTest {
    private val thread =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
            requireNotNull(ThreadId.parse(10L)),
        )
    private val found = FileLinkOutcome.Preview(PostLink.Reference(requireNotNull(PostId.parse(15L)), thread))

    @Test fun withTheRouterTheFoundPostOpensInThePreview() {
        val previews = mutableListOf<PostLink.Reference>()
        val moves = mutableListOf<Pair<ThreadAddress, Long?>>()
        found.openPost({ previews += it }, { address, post -> moves += address to post })
        assertEquals(listOf(found.reference), previews)
        assertTrue(moves.isEmpty())
    }

    @Test fun withoutTheRouterTheFoundPostOpensItsThreadAtThePost() {
        val moves = mutableListOf<Pair<ThreadAddress, Long?>>()
        found.openPost(null) { address, post -> moves += address to post }
        assertEquals(listOf(thread to 15L), moves)
    }

    @Test fun withoutAnyWayToOpenNothingHappensAndNothingFails() {
        found.openPost(null, null)
    }
}
