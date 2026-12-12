package com.solthariel.pawchan.workspace

import com.solthariel.pawchan.data.drafts.FileWorkspaceRepository
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadDeletionStore
import com.solthariel.pawchan.domain.workspace.DEAD_TAB_CONFIRM_MILLIS
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.StoredPost
import com.solthariel.pawchan.domain.workspace.StoredReply
import com.solthariel.pawchan.domain.workspace.ThreadEnding
import com.solthariel.pawchan.domain.workspace.ThreadEndingKind
import com.solthariel.pawchan.domain.workspace.ThreadSighting
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Patch 64: the daily pass marks tabs of threads that are gone, confirms them a day later, and never guesses. */
class DeadTabScanTest {
    @get:Rule val temporary = TemporaryFolder()

    private val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
    private val now = 5_000L * 24 * 60 * 60 * 1000
    private val markers = Markers()
    private val probed = mutableListOf<ThreadAddress>()
    private var listing: Map<ThreadAddress, Boolean>? = emptyMap()
    private var answer: ThreadSighting = ThreadSighting.Ended(ThreadEndingKind.DELETED)

    private fun thread(id: Long) = ThreadAddress(board, requireNotNull(ThreadId.parse(id)))

    private fun post(
        thread: ThreadAddress,
        id: Long,
    ) = BoardPost(
        PostAddress(thread, requireNotNull(PostId.parse(id))),
        PostContent(PostDocument(listOf(PostTextRun("text"))), PostMetadata(null, null, false)),
        emptyList(),
    )

    private fun scan(repository: FileWorkspaceRepository) =
        DeadTabScan(
            repository,
            { listing },
            { address ->
                probed += address
                answer
            },
            markers,
        )

    private fun repositoryWith(vararg tabs: OpenThread): FileWorkspaceRepository {
        val repository = FileWorkspaceRepository(temporary.newFolder())
        runBlocking { repository.update { it.copy(tabs = tabs.toList()) } }
        return repository
    }

    private fun endings(repository: FileWorkspaceRepository) =
        runBlocking { repository.load().tabs.associate { it.address.thread.value to it.ending } }

    @Test fun aThreadMissingFromTheCatalogAndFromTheServerGetsAnUnconfirmedMark() =
        runBlocking {
            val repository = repositoryWith(OpenThread(thread(1), "t"))
            scan(repository).run(emptySet(), now)
            assertEquals(ThreadEnding(ThreadEndingKind.DELETED, now, false), endings(repository)[1L])
            assertEquals(listOf(thread(1)), probed)
        }

    @Test fun theSecondPassAtLeastTwentyHoursLaterConfirmsAndAnEarlierOneDoesNot() =
        runBlocking {
            val repository = repositoryWith(OpenThread(thread(1), "t"))
            scan(repository).run(emptySet(), now)
            scan(repository).run(emptySet(), now + DEAD_TAB_CONFIRM_MILLIS - 1)
            assertEquals(false, endings(repository)[1L]?.confirmed)
            scan(repository).run(emptySet(), now + DEAD_TAB_CONFIRM_MILLIS)
            assertEquals(ThreadEnding(ThreadEndingKind.DELETED, now, true), endings(repository)[1L])
        }

    @Test fun aThreadStillListedIsAliveAndLosesItsMarkAndItsDeletionMarker() =
        runBlocking {
            val stale = OpenThread(thread(1), "t", ending = ThreadEnding(ThreadEndingKind.DELETED, now - 1, false))
            val repository = repositoryWith(stale)
            listing = mapOf(thread(1) to false)
            scan(repository).run(emptySet(), now)
            assertNull(endings(repository)[1L])
            assertEquals(listOf(thread(1)), markers.cleared)
            assertTrue(probed.isEmpty())
        }

    @Test fun aClosedThreadInTheCatalogIsMarkedClosedWithoutAnyDirectRequest() =
        runBlocking {
            val repository = repositoryWith(OpenThread(thread(1), "t"))
            listing = mapOf(thread(1) to true)
            scan(repository).run(emptySet(), now)
            assertEquals(ThreadEnding(ThreadEndingKind.CLOSED, now, false), endings(repository)[1L])
            assertTrue(probed.isEmpty())
        }

    @Test fun aBoardThatCannotBeReadChangesNothingAndCostsNoRequests() =
        runBlocking {
            val before = ThreadEnding(ThreadEndingKind.DELETED, now - 1, false)
            val repository = repositoryWith(OpenThread(thread(1), "t", ending = before))
            listing = null
            scan(repository).run(emptySet(), now)
            assertEquals(before, endings(repository)[1L])
            assertTrue(probed.isEmpty())
        }

    @Test fun anUnclearAnswerLeavesTheMarkAsItWas() =
        runBlocking {
            val before = ThreadEnding(ThreadEndingKind.DELETED, now - 1, false)
            val repository = repositoryWith(OpenThread(thread(1), "t", ending = before))
            answer = ThreadSighting.Unknown
            scan(repository).run(emptySet(), now)
            assertEquals(before, endings(repository)[1L])
        }

    @Test fun favoritesUnreadRepliesAndOwnPostsAreNotEvenChecked() =
        runBlocking {
            val repository = repositoryWith(*(1L..4L).map { OpenThread(thread(it), "t$it") }.toTypedArray())
            repository.update {
                it.copy(
                    replies = listOf(StoredReply(post(thread(2), 20), null, unread = true)),
                    posts = listOf(StoredPost(post(thread(3), 30), null, own = true)),
                )
            }
            scan(repository).run(setOf(thread(1)), now)
            assertEquals(listOf(thread(4)), probed)
        }

    @Test fun onlyTwentyThreadsAreCheckedDirectlyAndMarkedOnesGoFirst() =
        runBlocking {
            val marked = OpenThread(thread(25), "t", ending = ThreadEnding(ThreadEndingKind.DELETED, now - 1, false))
            val repository = repositoryWith(*((1L..24L).map { OpenThread(thread(it), "t$it") } + marked).toTypedArray())
            scan(repository).run(emptySet(), now)
            assertEquals(PROBE_BUDGET, probed.size)
            assertEquals(thread(25), probed.first())
        }

    @Test fun deletionMarkersOfUnreferencedThreadsAreOnlyPrunedAfterThirtyDays() =
        runBlocking {
            val repository = repositoryWith(OpenThread(thread(1), "t"))
            scan(repository).run(setOf(thread(7)), now)
            val (kept, cutoff) = requireNotNull(markers.pruned)
            assertEquals(setOf(thread(1), thread(7)), kept)
            assertEquals(now - MARKER_TTL_MILLIS, cutoff)
        }

    @Test fun serverAnswersMapToSightingsAndOnlyANotFoundOrAFlagIsAnEnd() {
        fun snapshot(
            closed: Boolean,
            archived: Boolean,
        ) = DomainOutcome.Success(ThreadSnapshot(thread(1), null, ThreadFlags(false, closed, archived), emptyList()))

        fun failure(reason: DomainFailure) = sightingOf(DomainOutcome.Failure(reason))

        fun ended(kind: ThreadEndingKind) = ThreadSighting.Ended(kind)
        assertEquals(ended(ThreadEndingKind.DELETED), failure(DomainFailure.NotFound))
        assertEquals(ThreadSighting.Unknown, failure(DomainFailure.NetworkUnavailable))
        assertEquals(ThreadSighting.Unknown, failure(DomainFailure.UnsupportedSite))
        assertEquals(ended(ThreadEndingKind.ARCHIVED), sightingOf(snapshot(closed = true, archived = true)))
        assertEquals(ended(ThreadEndingKind.CLOSED), sightingOf(snapshot(closed = true, archived = false)))
        assertEquals(ThreadSighting.Alive, sightingOf(snapshot(closed = false, archived = false)))
    }

    private class Markers : ThreadDeletionStore {
        val cleared = mutableListOf<ThreadAddress>()
        var pruned: Pair<Set<ThreadAddress>, Long>? = null

        override suspend fun contains(address: ThreadAddress) = false

        override suspend fun markDeleted(address: ThreadAddress) = Unit

        override suspend fun clear(address: ThreadAddress) {
            cleared += address
        }

        override suspend fun prune(
            keep: Set<ThreadAddress>,
            olderThanMillis: Long,
        ) {
            pruned = keep to olderThanMillis
        }
    }
}
