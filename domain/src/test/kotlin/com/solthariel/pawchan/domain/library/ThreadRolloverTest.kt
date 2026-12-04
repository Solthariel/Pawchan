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
    private val rival = thread("vg", 1500)

    @Test
    fun finishedThreadFollowsTheAnnouncedRollover() {
        val snapshot = snapshot(old, listOf(post(old, 1010, "ПЕРЕКАТ ", next)), closed = true)
        val best = rolloverCandidates(snapshot).single()
        assertEquals(next, best.thread)
        assertTrue(rolloverReady(snapshot, best, bumpLimit = 500))
    }

    @Test
    fun earlyRolloverNeedsTheOpOrTwoDifferentPosts() {
        val filler = List(200) { post(old, 1100L + it, "пост") }
        val single = snapshot(old, filler + post(old, 1400, "перекат ", next))
        assertFalse(rolloverReady(single, rolloverCandidates(single).single(), bumpLimit = 500))
        val byOp = snapshot(old, filler + post(old, 1400, "перекат ", next, op = true))
        assertTrue(rolloverReady(byOp, rolloverCandidates(byOp).single(), bumpLimit = 500))
        val twice = snapshot(old, filler + post(old, 1400, "перекат ", next) + post(old, 1401, "Перекатываемся ", next))
        assertTrue(rolloverReady(twice, rolloverCandidates(twice).single(), bumpLimit = 500))
        assertTrue(rolloverReady(single, rolloverCandidates(single).single(), bumpLimit = 150))
    }

    @Test
    fun competingRolloversPreferTheOpThenMoreMentionsThenTheEarliest() {
        val first = post(old, 1010, "перекат ", rival)
        val earliest = snapshot(old, listOf(first, post(old, 1020, "перекат ", next)))
        assertEquals(listOf(rival, next), rolloverCandidates(earliest).map { it.thread })
        val op = snapshot(old, listOf(first, post(old, 1020, "перекат ", next, op = true)))
        assertEquals(next, rolloverCandidates(op).first().thread)
        val crowd = snapshot(old, listOf(first, post(old, 1020, "перекат ", next), post(old, 1030, "перекат ", next)))
        assertEquals(next, rolloverCandidates(crowd).first().thread)
    }

    @Test
    fun onlyNewerThreadsOfTheSameBoardOutsideBAreTargets() {
        val posts =
            listOf(
                post(old, 1010, "перекат ", thread("vg", 900)),
                post(old, 1020, "перекат ", thread("v", 3000)),
                post(old, 1030, "просто ссылка ", next),
            )
        assertTrue(rolloverCandidates(snapshot(old, posts)).isEmpty())
        assertFalse(thread("b", 1).board.followsRollovers())
        assertTrue(old.board.followsRollovers())
    }

    @Test
    fun newThreadMustContinueTheOldOne() {
        val previous = snapshot(old, emptyList(), subject = "Факторио тред №12")
        val sameTopic = snapshot(next, listOf(post(next, 2000, "Новый тред")), subject = "Факторио тред №13")
        val linksBack = snapshot(next, listOf(post(next, 2000, "Прошлый ", old)), subject = "Другое")
        val unrelated = snapshot(next, listOf(post(next, 2000, "Привет")), subject = "Котики")
        val closed = snapshot(next, emptyList(), subject = "Факторио тред №13", closed = true)
        assertTrue(confirmsRollover(previous, sameTopic, byOriginalPoster = false))
        assertTrue(confirmsRollover(previous, linksBack, byOriginalPoster = false))
        assertFalse(confirmsRollover(previous, unrelated, byOriginalPoster = false))
        assertTrue(confirmsRollover(previous, unrelated, byOriginalPoster = true))
        assertFalse(confirmsRollover(previous, closed, byOriginalPoster = true))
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
