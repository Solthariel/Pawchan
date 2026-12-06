package com.solthariel.pawchan.domain.library

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadRolloverTest {
    private val old = thread("vg", 1000)
    private val next = thread("vg", 2000)

    @Test
    fun findsReferenceAndFullMirrorUrlWithoutTriggerWord() {
        val external = PostLink.External(requireNotNull(RemoteUrl.parse("https://2ch.su/vg/res/2000.html")))
        val urlPost =
            BoardPost(
                PostAddress(old, requireNotNull(PostId.parse(1030))),
                PostContent(
                    PostDocument(listOf(PostTextRun("Чистокот "), PostTextRun(external.url.value, link = external))),
                    PostMetadata(null, null, false),
                ),
                emptyList(),
            )
        val snapshot = snapshot(old, listOf(post(old, 1020, "что угодно", next), urlPost))
        val candidate = rolloverCandidates(snapshot).single()
        assertEquals(next, candidate)
    }

    @Test
    fun ignoresOtherHostsBoardsOlderAndDeletedLinks() {
        val external = PostLink.External(requireNotNull(RemoteUrl.parse("https://evil.example/vg/res/2000.html")))
        val bad =
            BoardPost(
                PostAddress(old, requireNotNull(PostId.parse(1030))),
                PostContent(PostDocument(listOf(PostTextRun("x", link = external))), PostMetadata(null, null, false)),
                emptyList(),
            )
        val posts = listOf(post(old, 1010, "x", thread("vg", 900)), post(old, 1020, "x", thread("v", 3000)), bad)
        assertTrue(rolloverCandidates(snapshot(old, posts)).isEmpty())
        assertFalse(thread("b", 1).board.followsRollovers())
        assertTrue(old.board.followsRollovers())
    }

    @Test
    fun waitsForKnownBumpLimit() {
        val source = snapshot(old, listOf(post(old, 1010, "x", next)))
        assertFalse(rolloverReady(source, null))
        assertFalse(rolloverReady(source, 2))
        assertTrue(rolloverReady(source, 1))
    }

    @Test
    fun requiresBothExactNormalizedTitleAndBacklinkFromOpeningPost() {
        val previous = snapshot(old, emptyList(), subject = "Тред о юниорском фигурном катании № 177")
        val nextOp = post(next, 2000, "Предыдущий ", old)
        val matching = snapshot(next, listOf(nextOp), subject = "Тред о юниорском фигурном катании № 178")
        assertTrue(confirmsRollover(previous, matching))
        assertFalse(confirmsRollover(previous, snapshot(next, listOf(nextOp), subject = "Другая тема № 178")))
        val withoutBacklink = snapshot(next, listOf(post(next, 2000, "Привет")), subject = matching.subject.orEmpty())
        assertFalse(confirmsRollover(previous, withoutBacklink))
        assertFalse(
            confirmsRollover(
                previous,
                snapshot(next, listOf(post(next, 2001, "ссылка", old)), subject = matching.subject.orEmpty()),
            ),
        )
        assertTrue(sameTopic("Chromium Thread #27", "chromium thread #28"))
        assertFalse(sameTopic("", ""))
        assertFalse(sameTopic("Тред 2020 года №1", "Тред 2021 года №2"))
    }

    private fun thread(
        board: String,
        number: Long,
    ): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse(board))),
            requireNotNull(ThreadId.parse(number)),
        )

    private fun post(
        thread: ThreadAddress,
        number: Long,
        text: String,
        link: ThreadAddress? = null,
        op: Boolean = false,
    ): BoardPost {
        val reference = link?.let { PostLink.Reference(requireNotNull(PostId.parse(it.thread.value)), it) }
        val runs = listOfNotNull(PostTextRun(text), reference?.let { PostTextRun(">>${it.post.value}", link = it) })
        return BoardPost(
            PostAddress(thread, requireNotNull(PostId.parse(number))),
            PostContent(PostDocument(runs), PostMetadata(null, null, false, originalPoster = op)),
            emptyList(),
        )
    }

    private fun snapshot(
        address: ThreadAddress,
        posts: List<BoardPost>,
        subject: String = "Тред",
        closed: Boolean = false,
    ): ThreadSnapshot = ThreadSnapshot(address, subject, ThreadFlags(false, closed, false), posts)
}
