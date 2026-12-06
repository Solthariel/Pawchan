package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.library.ThreadLibraryEntry
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.library.rolloverKey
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
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.library.RolloverAwareLibrary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoriteRolloverTest {
    private val old = thread(1000)
    private val next = thread(2000)

    @Test
    fun matchingRolloverMovesTrackingAndFavorite() =
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old)
            var followed: ThreadAddress? = null
            val rollover =
                FavoriteRollover(
                    library,
                    threads(continuation()),
                    bumpLimit = { 1 },
                    settings = settings,
                    onFollowed = { followed = it.address },
                )
            assertEquals(next, rollover.follow(finishedThread()))
            assertEquals(next, followed)
            assertEquals(listOf(next to true, old to false), library.changes)
            val reading = settings.appSettings.value.behavior.client.reading
            assertEquals(setOf(next.rolloverKey()), reading.rolloverThreads)
        }

    @Test
    fun keepOldLeavesOldFavoriteButMovesTracking() =
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old, keepOld = true)
            val rollover = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertEquals(next, rollover.follow(finishedThread()))
            assertEquals(listOf(next to true), library.changes)
            assertEquals(setOf(next.rolloverKey()), settings.appSettings.value.behavior.client.reading.rolloverThreads)
        }

    @Test
    fun disabledOrNotFavoriteOrUnknownLimitCannotRollover() =
        runBlocking {
            val disabled = TestSettings(old, enabled = false)
            val library = RecordingLibrary(setOf(old))
            val rollover = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = disabled)
            assertNull(rollover.follow(finishedThread()))
            val noLimit = FavoriteRollover(library, threads(continuation()), settings = TestSettings(old))
            assertNull(noLimit.follow(finishedThread()))
            assertNull(
                FavoriteRollover(RecordingLibrary(emptySet()), threads(continuation()), bumpLimit = {
                    1
                }, settings = TestSettings(old)).follow(finishedThread()),
            )
            assertTrue(library.changes.isEmpty())
        }

    @Test
    fun changedTitleOrMissingBacklinkNeverRollover() =
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old)
            val wrongTitle = snapshot(next, "Котики", listOf(backlinkPost()))
            val noBacklink = snapshot(next, "Факторио тред №13")
            val wrongTitleRollover =
                FavoriteRollover(library, threads(wrongTitle), bumpLimit = { 1 }, settings = settings)
            assertNull(wrongTitleRollover.follow(finishedThread()))
            val noBacklinkRollover =
                FavoriteRollover(library, threads(noBacklink), bumpLimit = { 1 }, settings = settings)
            assertNull(noBacklinkRollover.follow(finishedThread()))
            assertTrue(library.changes.isEmpty())
        }

    @Test
    fun ambiguousContinuationsDoNotMoveFavorite() =
        runBlocking {
            val alternative = thread(3000)
            val oldPost = rolloverPost()
            val alternativeLink = PostLink.Reference(requireNotNull(PostId.parse(3000)), alternative)
            val secondPost =
                BoardPost(
                    PostAddress(old, requireNotNull(PostId.parse(1501))),
                    PostContent(
                        PostDocument(listOf(PostTextRun(">>3000", link = alternativeLink))),
                        PostMetadata(null, null, false),
                    ),
                    emptyList(),
                )
            val back = PostLink.Reference(requireNotNull(PostId.parse(1000)), old)
            val alternativeOp =
                BoardPost(
                    PostAddress(alternative, requireNotNull(PostId.parse(3000))),
                    PostContent(
                        PostDocument(listOf(PostTextRun(">>1000", link = back))),
                        PostMetadata(null, null, false),
                    ),
                    emptyList(),
                )
            val candidates = listOf(continuation(), snapshot(alternative, "Факторио тред №14", listOf(alternativeOp)))
            val repository =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
                        candidates.firstOrNull { it.address == address }?.let { DomainOutcome.Success(it) }
                            ?: DomainOutcome.Failure(DomainFailure.NotFound)
                }
            val library = RecordingLibrary(setOf(old))
            val rollover = FavoriteRollover(library, repository, bumpLimit = { 1 }, settings = TestSettings(old))
            assertNull(rollover.follow(snapshot(old, "Факторио тред №12", listOf(oldPost, secondPost))))
            assertTrue(library.changes.isEmpty())
        }

    @Test
    fun deletedCandidatesAndMoreThanTwentyFiveReferencesDoNotBlockValidRollover() =
        runBlocking {
            val refs =
                (3000L..3030L).mapIndexed { index, number ->
                    val target = thread(number)
                    val link = PostLink.Reference(requireNotNull(PostId.parse(number)), target)
                    BoardPost(
                        PostAddress(old, requireNotNull(PostId.parse(1100L + index))),
                        PostContent(
                            PostDocument(listOf(PostTextRun(">>$number", link = link))),
                            PostMetadata(null, null, false),
                        ),
                        emptyList(),
                    )
                } + rolloverPost()
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old)
            val runner = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertEquals(next, runner.follow(snapshot(old, "Факторио тред №12", refs)))
        }

    @Test
    fun temporaryCandidateFailurePreventsUnsafeChoice() =
        runBlocking {
            val other = thread(3000)
            val link = PostLink.Reference(requireNotNull(PostId.parse(3000)), other)
            val extra =
                BoardPost(
                    PostAddress(old, requireNotNull(PostId.parse(1501))),
                    PostContent(
                        PostDocument(listOf(PostTextRun(">>3000", link = link))),
                        PostMetadata(null, null, false),
                    ),
                    emptyList(),
                )
            val repository =
                object : ThreadRepository {
                    override suspend fun loadThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot> =
                        if (address == next) {
                            DomainOutcome.Success(continuation())
                        } else {
                            DomainOutcome.Failure(DomainFailure.NetworkTimeout)
                        }
                }
            val library = RecordingLibrary(setOf(old))
            val runner = FavoriteRollover(library, repository, bumpLimit = { 1 }, settings = TestSettings(old))
            assertNull(runner.follow(snapshot(old, "Факторио тред №12", listOf(rolloverPost(), extra))))
            assertTrue(library.changes.isEmpty())
        }

    @Test
    fun previouslyDisabledNewThreadKeepsItsDisabledFlag() =
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old, previouslyDisabled = setOf(next))
            val runner = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertEquals(next, runner.follow(finishedThread()))
            val reading = settings.appSettings.value.behavior.client.reading
            assertEquals(setOf(next.rolloverKey()), reading.rolloverThreads)
            assertEquals(setOf(next.rolloverKey()), reading.disabledRolloverThreads)
        }

    @Test
    fun previouslyDisabledFavoriteRemainsDisabledWithRealLibraryDecorator() =
        runBlocking {
            val raw = RecordingLibrary(setOf(old, next))
            val settings = TestSettings(old, previouslyDisabled = setOf(next))
            val wrapped = RolloverAwareLibrary(raw, settings)
            val runner = FavoriteRollover(wrapped, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertEquals(next, runner.follow(finishedThread()))
            val reading = settings.appSettings.value.behavior.client.reading
            assertEquals(setOf(next.rolloverKey()), reading.rolloverThreads)
            assertEquals(setOf(next.rolloverKey()), reading.disabledRolloverThreads)
            assertEquals(setOf(next), raw.favorites)
        }

    @Test
    fun failedRemovalWithPreviouslyDisabledNewRestoresBothSelections() =
        runBlocking {
            val library = RecordingLibrary(setOf(old), failRemove = old)
            val settings = TestSettings(old, previouslyDisabled = setOf(next))
            val runner = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertNull(runner.follow(finishedThread()))
            val reading = settings.appSettings.value.behavior.client.reading
            assertEquals(setOf(old.rolloverKey(), next.rolloverKey()), reading.rolloverThreads)
            assertEquals(setOf(next.rolloverKey()), reading.disabledRolloverThreads)
            assertEquals(setOf(old), library.favorites)
        }

    @Test
    fun failedRemovingOldRestoresSelectionAndNewFavorite() =
        runBlocking {
            val library = RecordingLibrary(setOf(old), failRemove = old)
            val settings = TestSettings(old)
            var notified = false
            val runner =
                FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings) {
                    notified = true
                }
            assertNull(runner.follow(finishedThread()))
            assertEquals(setOf(old.rolloverKey()), settings.appSettings.value.behavior.client.reading.rolloverThreads)
            assertEquals(setOf(old), library.favorites)
            assertEquals(false, notified)
        }

    @Test
    fun failedSettingsSaveRollsBackNewFavorite() =
        runBlocking {
            val library = RecordingLibrary(setOf(old))
            val settings = TestSettings(old, failUpdates = true)
            val runner = FavoriteRollover(library, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertNull(runner.follow(finishedThread()))
            assertEquals(setOf(old), library.favorites)
        }

    @Test
    fun failedTransferSaveRollsBackUsingRealLibraryDecorator() =
        runBlocking {
            val raw = RecordingLibrary(setOf(old))
            val settings = TestSettings(old, failOnUpdate = 2)
            val wrapped = RolloverAwareLibrary(raw, settings)
            val runner = FavoriteRollover(wrapped, threads(continuation()), bumpLimit = { 1 }, settings = settings)
            assertNull(runner.follow(finishedThread()))
            assertEquals(setOf(old), raw.favorites)
            assertEquals(setOf(old.rolloverKey()), settings.appSettings.value.behavior.client.reading.rolloverThreads)
        }

    private fun continuation() = snapshot(next, "Факторио тред №13", listOf(backlinkPost()))

    private fun backlinkPost(): BoardPost {
        val link = PostLink.Reference(requireNotNull(PostId.parse(old.thread.value)), old)
        return BoardPost(
            PostAddress(next, requireNotNull(PostId.parse(next.thread.value))),
            PostContent(PostDocument(listOf(PostTextRun(">>1000", link = link))), PostMetadata(null, null, false)),
            emptyList(),
        )
    }

    private class TestSettings(
        address: ThreadAddress,
        enabled: Boolean = true,
        keepOld: Boolean = false,
        previouslyDisabled: Set<ThreadAddress> = emptySet(),
        private val failUpdates: Boolean = false,
        private val failOnUpdate: Int? = null,
    ) : AppSettingsRepository {
        private var writes = 0
        override val appSettings =
            MutableStateFlow(
                AppSettings().let { app ->
                    val client = app.behavior.client
                    val disabled = previouslyDisabled.map { it.rolloverKey() }.toSet()
                    app.copy(
                        behavior =
                            app.behavior.copy(
                                client =
                                    client.copy(
                                        reading =
                                            client.reading.copy(
                                                followRollovers = enabled,
                                                rolloverThreads = setOf(address.rolloverKey()) + disabled,
                                                disabledRolloverThreads = disabled,
                                                keepOldRolloverFavorite = keepOld,
                                            ),
                                    ),
                            ),
                    )
                },
            )

        override suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings): DomainOutcome<Unit> {
            writes += 1
            if (failUpdates || writes == failOnUpdate) return DomainOutcome.Failure(DomainFailure.StorageUnavailable)
            appSettings.value = transform(appSettings.value)
            return DomainOutcome.Success(Unit)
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
        initialFavorites: Set<ThreadAddress>,
        private val failRemove: ThreadAddress? = null,
    ) : ThreadLibraryRepository {
        val favorites = initialFavorites.toMutableSet()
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
            if (!favorite && address == failRemove) return DomainOutcome.Failure(DomainFailure.StorageUnavailable)
            changes += address to favorite
            if (favorite) favorites.add(address) else favorites.remove(address)
            return DomainOutcome.Success(Unit)
        }

        override suspend fun loadEntry(address: ThreadAddress): DomainOutcome<ThreadLibraryEntry?> =
            DomainOutcome.Success(ThreadLibraryEntry(address, null, 0L, address in favorites))

        override suspend fun loadEntries(): DomainOutcome<List<ThreadLibraryEntry>> = DomainOutcome.Success(emptyList())
    }
}
