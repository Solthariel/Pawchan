package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.AttachmentId
import com.solthariel.pawchan.domain.model.AttachmentSource
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.MediaAttachment
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ThreadPreviewLoaderTest {
    @Test fun usesOpeningPostOnlyAndDoesNotFetchWhenCached() =
        runTest {
            val address = address(1)
            val history = TestHistory(snapshot(address, listOf(file("op")), listOf(file("reply"))))
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        return DomainOutcome.Failure(DomainFailure.NotFound)
                    }
                }
            val loader = ThreadPreviewLoader(history, remote)
            val result = requireNotNull(loader.load(address))
            assertEquals(listOf("op"), result.attachments.map { it.id })
            assertEquals(
                address,
                result.attachments
                    .first()
                    .source.origin
                    ?.threadAddress,
            )
            assertEquals(
                1L,
                result.attachments
                    .first()
                    .source.ownerPostId,
            )
            assertEquals(result, loader.load(address))
            assertEquals(0, calls)
            assertEquals(1, history.reads)
        }

    @Test fun fetchesWhenNotCachedAndDoesNotCacheFailures() =
        runTest {
            val address = address(2)
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        return if (calls == 1) {
                            DomainOutcome.Failure(DomainFailure.NotFound)
                        } else {
                            DomainOutcome.Success(snapshot(address, listOf(file("first")), emptyList()))
                        }
                    }
                }
            val loader = ThreadPreviewLoader(null, remote)
            assertNull(loader.load(address))
            assertEquals(listOf("first"), loader.load(address)?.attachments?.map { it.id })
            assertEquals(listOf("first"), loader.load(address)?.attachments?.map { it.id })
            assertEquals(2, calls)
        }

    @Test fun visibleLoadsAreLimitedToTwoAtOnce() =
        runTest {
            var active = 0
            var peak = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        active++
                        peak = maxOf(peak, active)
                        try {
                            delay(100)
                            return DomainOutcome.Success(snapshot(address, emptyList(), emptyList()))
                        } finally {
                            active--
                        }
                    }
                }
            val loader = ThreadPreviewLoader(null, remote)
            (1L..5L).map { async { loader.load(address(it)) } }.awaitAll()
            assertEquals(2, peak)
            assertEquals(0, active)
        }

    @Test fun sameThreadIsFetchedOnlyOnceWhenRequestedConcurrently() =
        runTest {
            val address = address(7)
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        delay(100)
                        return DomainOutcome.Success(snapshot(address, listOf(file("one")), emptyList()))
                    }
                }
            val loader = ThreadPreviewLoader(null, remote)
            val results = (1..4).map { async { loader.load(address) } }.awaitAll()
            assertEquals(1, calls)
            assertEquals(listOf("one"), results.last()?.attachments?.map { it.id })
        }

    @Test fun openingPostIsChosenByIdNotListPosition() =
        runTest {
            val address = address(8)
            val original = snapshot(address, listOf(file("op")), listOf(file("reply")))
            val reversed = original.withPosts(original.posts.reversed())
            val result = ThreadPreviewLoader(TestHistory(reversed), null).load(address)
            assertEquals(listOf("op"), result?.attachments?.map { it.id })
        }

    @Test fun incompleteCachedHistoryFallsBackToRemoteOpeningPost() =
        runTest {
            val address = address(9)
            val full = snapshot(address, listOf(file("op")), listOf(file("reply")))
            val incomplete = full.withPosts(full.posts.drop(1))
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        return DomainOutcome.Success(full)
                    }
                }
            val result = ThreadPreviewLoader(TestHistory(incomplete), remote).load(address)
            assertEquals(listOf("op"), result?.attachments?.map { it.id })
            assertEquals(1, calls)
        }

    @Test fun missingOpeningPostDoesNotShowReplyOrCacheAnEmptyResult() =
        runTest {
            val address = address(10)
            val full = snapshot(address, listOf(file("op")), listOf(file("reply")))
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        return DomainOutcome.Success(if (calls == 1) full.withPosts(full.posts.drop(1)) else full)
                    }
                }
            val loader = ThreadPreviewLoader(null, remote)
            assertNull(loader.load(address))
            assertEquals(listOf("op"), loader.load(address)?.attachments?.map { it.id })
            assertEquals(2, calls)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun quicklyCancelledRowDoesNotStartRemoteRequest() =
        runTest {
            var calls = 0
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        calls++
                        return DomainOutcome.Failure(DomainFailure.NotFound)
                    }
                }
            val loader = ThreadPreviewLoader(null, remote)
            val job = launch { loader.load(address(11)) }
            runCurrent()
            job.cancelAndJoin()
            assertEquals(0, calls)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun cancellingAfterNetworkStartPropagatesCancellation() =
        runTest {
            var started = false
            var cancelled = false
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                        started = true
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    }
                }
            val job = launch { ThreadPreviewLoader(null, remote).load(address(12)) }
            advanceTimeBy(500)
            runCurrent()
            assertEquals(true, started)
            job.cancelAndJoin()
            assertEquals(true, cancelled)
        }

    @Test fun historyForAnotherThreadIsNotUsedAsPreview() =
        runTest {
            val requested = address(13)
            val incorrect = snapshot(address(14), listOf(file("wrong")), emptyList())
            val correct = snapshot(requested, listOf(file("right")), emptyList())
            val remote =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress) = DomainOutcome.Success(correct)
                }
            val loaded = ThreadPreviewLoader(TestHistory(incorrect), remote).load(requested)
            assertEquals(listOf("right"), loaded?.attachments?.map { it.id })
        }

    @Test fun loadersOfTwoScreensShareWhatWasFound() =
        runTest {
            val address = address(20)
            val cache = ThreadPreviewCache()
            val threads = TestHistory(snapshot(address, listOf(file("op")), emptyList()))
            val history = TestHistory(snapshot(address, listOf(file("other")), emptyList()))
            val found = ThreadPreviewLoader(threads, null, cache).load(address)
            val second = ThreadPreviewLoader(history, null, cache)
            assertSame(found, second.peek(address))
            assertSame(found, second.load(address))
            assertEquals(0, history.reads)
        }

    @Test fun clearingTheSharedCacheMakesTheNextLoadLookAgain() =
        runTest {
            val address = address(21)
            val cache = ThreadPreviewCache()
            val history = TestHistory(snapshot(address, listOf(file("op")), emptyList()))
            val loader = ThreadPreviewLoader(history, null, cache)
            loader.load(address)
            cache.clear()
            assertNull(loader.peek(address))
            assertEquals(listOf("op"), loader.load(address)?.attachments?.map { it.id })
            assertEquals(2, history.reads)
        }

    @Test fun aRowThatIsStillOnScreenOutlivesNewerOnesInAFullCache() =
        runTest {
            val everyThread =
                object : ThreadHistoryRepository {
                    override suspend fun load(address: ThreadAddress) =
                        snapshot(address, listOf(file("op${address.thread.value}")), emptyList())

                    override suspend fun save(snapshot: ThreadSnapshot) = Unit

                    override suspend fun erase(address: ThreadAddress) = Unit
                }
            val loader = ThreadPreviewLoader(everyThread, null, ThreadPreviewCache(limit = 2))
            loader.load(address(30))
            loader.load(address(31))
            assertNotNull(loader.peek(address(30)))
            loader.load(address(32))
            assertNotNull("the row that was just looked at stays", loader.peek(address(30)))
            assertNull("the one nobody asked for goes", loader.peek(address(31)))
        }

    private class TestHistory(
        private val item: ThreadSnapshot,
    ) : ThreadHistoryRepository {
        var reads = 0

        override suspend fun load(address: ThreadAddress): ThreadSnapshot? {
            reads++
            return item
        }

        override suspend fun save(snapshot: ThreadSnapshot) = Unit

        override suspend fun erase(address: ThreadAddress) = Unit
    }

    private fun address(id: Long): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
            requireNotNull(ThreadId.parse(id)),
        )

    private fun file(id: String): MediaAttachment =
        MediaAttachment(
            requireNotNull(AttachmentId.parse(id)),
            "$id.jpg",
            AttachmentSource(requireNotNull(RemoteUrl.parse("https://2ch.su/$id.jpg")), null),
            null,
            MediaKind.IMAGE,
        )

    private fun snapshot(
        address: ThreadAddress,
        op: List<MediaAttachment>,
        reply: List<MediaAttachment>,
    ): ThreadSnapshot {
        fun post(
            id: Long,
            attachments: List<MediaAttachment>,
        ) = BoardPost(
            PostAddress(address, requireNotNull(PostId.parse(id))),
            PostContent(PostDocument.plain(""), PostMetadata(null, null, false)),
            attachments,
        )
        return ThreadSnapshot(
            address,
            null,
            ThreadFlags(false, false, false),
            listOf(post(address.thread.value, op), post(address.thread.value + 1, reply)),
        )
    }
}
