package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.library.ThreadLibraryEntry
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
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
import com.solthariel.pawchan.domain.thread.ThreadRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteRolloverTest {
    private val old = thread(1000)
    private val next = thread(2000)

    @Test
    fun announcedRolloverMovesTheFavoriteToTheNewThread() {
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            var followed: ThreadAddress? = null
            val rollover =
                FavoriteRollover(
                    library,
                    threads(snapshot(next, "Факторио тред №13")),
                    onFollowed = { followed = it.address },
                )
            assertEquals(next, rollover.follow(finishedThread()))
            assertEquals(next, followed)
            assertEquals(listOf(next to true, old to false), library.changes)
        }
    }

    @Test
    fun unrelatedMissingOrNotFavoriteThreadsStayAsTheyAre() {
        runBlocking {
            val finished = finishedThread()
            val library = RecordingLibrary(setOf(old))
            assertNull(FavoriteRollover(library, threads(snapshot(next, "Котики"))).follow(finished))
            assertNull(FavoriteRollover(library, threads(null)).follow(finished))
            val notFavorite = RecordingLibrary(emptySet())
            assertNull(FavoriteRollover(notFavorite, threads(snapshot(next, "Факторио тред №13"))).follow(finished))
            assertTrue(library.changes.isEmpty() && notFavorite.changes.isEmpty())
        }
    }

    @Test
    fun rejectedCandidateIsNotLoadedAgain() {
        runBlocking {
            val loads = mutableListOf<ThreadAddress>()
            val rollover = FavoriteRollover(RecordingLibrary(setOf(old)), threads(snapshot(next, "Котики"), loads))
            val finished = finishedThread()
            assertNull(rollover.follow(finished))
            assertNull(rollover.follow(finished))
            assertEquals(listOf(next), loads)
        }
    }

    @Test
    fun earlyRolloverWaitsForTheBumpLimitOfTheBoard() {
        runBlocking {
            val posts = List(600) { plainPost(3000L + it) } + rolloverPost()
            val busy = snapshot(old, "Факторио тред №12", posts)
            val loads = mutableListOf<ThreadAddress>()
            val threads = threads(snapshot(next, "Факторио тред №13"), loads)
            var asked = 0
            val roomy =
                FavoriteRollover(
                    RecordingLibrary(setOf(old)),
                    threads,
                    bumpLimit = {
                        asked += 1
                        1000
                    },
                )
            assertNull(roomy.follow(busy))
            assertNull(roomy.follow(busy))
            assertEquals(1, asked)
            assertTrue(loads.isEmpty())
            val full = FavoriteRollover(RecordingLibrary(setOf(old)), threads, bumpLimit = { 500 })
            assertEquals(next, full.follow(busy))
        }
    }

    private fun thread(number: Long): ThreadAddress =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("vg"))),
            requireNotNull(ThreadId.parse(number)),
        )

    private fun rolloverPost(): BoardPost {
        val link = PostLink.Reference(requireNotNull(PostId.parse(next.thread.value)), next)
        return BoardPost(
            PostAddress(old, requireNotNull(PostId.parse(1500L))),
            PostContent(
                PostDocument(listOf(PostTextRun("ПЕРЕКАТ "), PostTextRun(">>2000", link = link))),
                PostMetadata(null, null, false),
            ),
            emptyList(),
        )
    }

    private fun plainPost(number: Long): BoardPost =
        BoardPost(
            PostAddress(old, requireNotNull(PostId.parse(number))),
            PostContent(PostDocument.plain("пост"), PostMetadata(null, null, false)),
            emptyList(),
        )

    private fun finishedThread(): ThreadSnapshot =
        snapshot(
            old,
            "Факторио тред №12",
            listOf(rolloverPost()),
            closed = true,
        )

    private fun snapshot(
        address: ThreadAddress,
        subject: String,
        posts: List<BoardPost> = emptyList(),
        closed: Boolean = false,
    ): ThreadSnapshot = ThreadSnapshot(address, subject, ThreadFlags(false, closed, false), posts)

    private fun threads(
        loaded: ThreadSnapshot?,
        loads: MutableList<ThreadAddress> = mutableListOf(),
    ): ThreadRepository =
        object : ThreadRepository {
            override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> {
                loads += address
                return loaded?.takeIf { it.address == address }?.let { DomainOutcome.Success(it) }
                    ?: DomainOutcome.Failure(DomainFailure.NotFound)
            }
        }

    private class RecordingLibrary(
        private val favorites: Set<ThreadAddress>,
    ) : ThreadLibraryRepository {
        val changes = mutableListOf<Pair<ThreadAddress, Boolean>>()

        override suspend fun recordVisit(
            address: ThreadAddress,
            subject: String?,
            visitedAtEpochMillis: Long,
        ): DomainOutcome<Unit> = DomainOutcome.Success(Unit)

        override suspend fun setFavorite(
            address: ThreadAddress,
            subject: String?,
            favorite: Boolean,
            updatedAtEpochMillis: Long,
        ): DomainOutcome<Unit> {
            changes += address to favorite
            return DomainOutcome.Success(Unit)
        }

        override suspend fun loadEntry(address: ThreadAddress): DomainOutcome<ThreadLibraryEntry?> =
            DomainOutcome.Success(ThreadLibraryEntry(address, null, 0L, address in favorites))

        override suspend fun loadEntries(): DomainOutcome<List<ThreadLibraryEntry>> = DomainOutcome.Success(emptyList())
    }
}
