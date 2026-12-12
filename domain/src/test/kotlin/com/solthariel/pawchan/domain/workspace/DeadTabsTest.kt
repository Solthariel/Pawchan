package com.solthariel.pawchan.domain.workspace

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Patch 64: closing the tabs of dead threads; every protection and every boundary is pinned here. */
class DeadTabsTest {
    private val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
    private val now = 1_000L * DAY

    private fun thread(id: Long) = ThreadAddress(board, requireNotNull(ThreadId.parse(id)))

    private fun post(
        thread: ThreadAddress,
        id: Long,
    ) = BoardPost(
        PostAddress(thread, requireNotNull(PostId.parse(id))),
        PostContent(PostDocument(listOf(PostTextRun("text"))), PostMetadata(null, null, false)),
        emptyList(),
    )

    private fun dead(
        id: Long,
        kind: ThreadEndingKind = ThreadEndingKind.DELETED,
        since: Long = now - 10 * DAY,
        confirmed: Boolean = true,
        visited: Long = 0L,
    ) = OpenThread(thread(id), "t$id", visitedAt = visited, ending = ThreadEnding(kind, since, confirmed))

    private fun closed(
        state: WorkspaceState,
        level: AutoCloseTabs = AutoCloseTabs.CLOSED,
        keep: Set<ThreadAddress> = emptySet(),
    ) = state.withoutDeadTabs(level, keep, now).tabs.map { it.address.thread.value }

    @Test fun nothingIsClosedWhenTheSettingIsOff() {
        val state = WorkspaceState(tabs = listOf(dead(1), dead(2, ThreadEndingKind.ARCHIVED)))
        assertSame(state, state.withoutDeadTabs(AutoCloseTabs.OFF, emptySet(), now))
    }

    @Test fun onlyConfirmedEndingsAreClosed() {
        val state = WorkspaceState(tabs = listOf(dead(1, confirmed = false), dead(2), OpenThread(thread(3), "alive")))
        assertEquals(listOf(1L, 3L), closed(state))
    }

    @Test fun levelsAreNestedAndEachClosesItsOwnKinds() {
        val tabs =
            listOf(
                dead(1, ThreadEndingKind.DELETED),
                dead(2, ThreadEndingKind.ARCHIVED),
                dead(3, ThreadEndingKind.CLOSED),
            )
        val state = WorkspaceState(tabs = tabs)
        assertEquals(listOf(1L, 2L, 3L), closed(state, AutoCloseTabs.OFF))
        assertEquals(listOf(2L, 3L), closed(state, AutoCloseTabs.DELETED))
        assertEquals(listOf(3L), closed(state, AutoCloseTabs.ARCHIVED))
        assertEquals(emptyList<Long>(), closed(state, AutoCloseTabs.CLOSED))
    }

    @Test fun deletedWaitsThreeDaysAndFlaggedWaitsSevenFromTheLaterOfEndingAndVisit() {
        val exactly = WorkspaceState(tabs = listOf(dead(1, since = now - 3 * DAY), dead(2, since = now - 3 * DAY + 1)))
        assertEquals(listOf(2L), closed(exactly))
        val flagged =
            WorkspaceState(
                tabs =
                    listOf(
                        dead(3, ThreadEndingKind.ARCHIVED, since = now - 7 * DAY),
                        dead(4, ThreadEndingKind.CLOSED, since = now - 7 * DAY + 1),
                    ),
            )
        assertEquals(listOf(4L), closed(flagged))
        val read = WorkspaceState(tabs = listOf(dead(5, since = now - 30 * DAY, visited = now - 3 * DAY + 1)))
        assertEquals(listOf(5L), closed(read))
    }

    @Test fun favoritesCurrentUnreadRepliesAndOwnPostsAreNeverClosed() {
        val state =
            WorkspaceState(
                tabs = (1L..6L).map { dead(it) },
                replies =
                    listOf(
                        StoredReply(post(thread(2), 20), null, unread = true),
                        StoredReply(post(thread(4), 40), null, unread = false),
                    ),
                posts = listOf(StoredPost(post(thread(3), 30), null, own = true)),
            )
        assertEquals(listOf(1L, 2L, 3L, 5L), closed(state, keep = setOf(thread(1), thread(5))))
    }

    @Test fun orderAndEverythingElseStayTheSame() {
        val tabs = listOf(OpenThread(thread(7), "a"), dead(1), OpenThread(thread(6), "b"), dead(2))
        val state = WorkspaceState(tabs = tabs).withRoutes(last = "boards")
        val after = state.withoutDeadTabs(AutoCloseTabs.CLOSED, emptySet(), now)
        assertEquals(listOf(7L, 6L), after.tabs.map { it.address.thread.value })
        assertEquals(state.copy(tabs = after.tabs), after)
    }

    @Test fun repeatingTheSweepChangesNothingMore() {
        val state = WorkspaceState(tabs = listOf(dead(1), OpenThread(thread(2), "alive")))
        val once = state.withoutDeadTabs(AutoCloseTabs.CLOSED, emptySet(), now)
        assertSame(once, once.withoutDeadTabs(AutoCloseTabs.CLOSED, emptySet(), now))
    }

    @Test fun sightingsMoveTheMarkThroughFirstSecondAndNever() {
        val ended = ThreadSighting.Ended(ThreadEndingKind.DELETED)
        val first = null.after(ended, now)
        assertEquals(ThreadEnding(ThreadEndingKind.DELETED, now, false), first)
        assertEquals(first, first.after(ended, now + DEAD_TAB_CONFIRM_MILLIS - 1))
        val second = first.after(ended, now + DEAD_TAB_CONFIRM_MILLIS)
        assertEquals(ThreadEnding(ThreadEndingKind.DELETED, now, true), second)
        assertEquals(second, second.after(ended, now + 100 * DAY))
        assertEquals(first, first.after(ThreadSighting.Unknown, now + 100 * DAY))
        assertNull(second.after(ThreadSighting.Alive, now + 100 * DAY))
        val other = first.after(ThreadSighting.Ended(ThreadEndingKind.ARCHIVED), now + 2 * DAY)
        assertEquals(ThreadEnding(ThreadEndingKind.ARCHIVED, now + 2 * DAY, false), other)
    }

    @Test fun endingsReachOnlyTheTabsThatStillExist() {
        val tab = OpenThread(thread(1), "t")
        val mark = ThreadEnding(ThreadEndingKind.DELETED, now)
        val state = WorkspaceState(tabs = listOf(tab))
        val updated = state.withEndings(mapOf(thread(1) to mark, thread(8) to mark))
        assertEquals(mark, updated.tabs.single().ending)
        assertSame(state, state.withEndings(mapOf(thread(8) to mark, thread(1) to null)))
    }

    @Test fun visitStampIsWrittenOncePerHourAndNeverForForeignThreads() {
        val state = WorkspaceState(tabs = listOf(OpenThread(thread(1), "t")))
        val stamped = state.withTabVisited(thread(1), now)
        assertEquals(now, stamped.tabs.single().visitedAt)
        assertSame(stamped, stamped.withTabVisited(thread(1), now + TAB_VISIT_STEP_MILLIS - 1))
        val later = stamped.withTabVisited(thread(1), now + TAB_VISIT_STEP_MILLIS)
        assertEquals(now + TAB_VISIT_STEP_MILLIS, later.tabs.single().visitedAt)
        assertSame(state, state.withTabVisited(thread(2), now))
    }
}

private const val DAY = 24L * 60 * 60 * 1000
