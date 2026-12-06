package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.library.ThreadLibraryEntry
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.library.rolloverKey
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RolloverAwareLibraryTest {
    private val address =
        ThreadAddress(
            BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("vg"))),
            requireNotNull(ThreadId.parse(42)),
        )

    @Test
    fun removingAndReaddingFavoriteDoesNotReactivateRollover() =
        runBlocking {
            val settings = Settings(address)
            val storage = Library(address, true)
            val library = RolloverAwareLibrary(storage, settings)
            assertTrue(library.setFavorite(address, null, false, 0L) is DomainOutcome.Success)
            assertTrue(
                settings.appSettings.value.behavior.client.reading.rolloverThreads
                    .isEmpty(),
            )
            assertTrue(library.setFavorite(address, null, true, 0L) is DomainOutcome.Success)
            assertEquals(true, storage.favorite)
            assertTrue(
                settings.appSettings.value.behavior.client.reading.rolloverThreads
                    .isEmpty(),
            )
        }

    @Test
    fun clearingStaleSelectionWhenReaddingUnfavorite() =
        runBlocking {
            val settings = Settings(address)
            val storage = Library(address, false)
            val library = RolloverAwareLibrary(storage, settings)
            assertTrue(library.setFavorite(address, null, true, 0L) is DomainOutcome.Success)
            assertTrue(
                settings.appSettings.value.behavior.client.reading.rolloverThreads
                    .isEmpty(),
            )
        }

    @Test
    fun failedCleanupRestoresFavoriteAndReportsFailure() =
        runBlocking {
            val settings = Settings(address, fail = true)
            val storage = Library(address, true)
            val library = RolloverAwareLibrary(storage, settings)
            assertTrue(library.setFavorite(address, null, false, 0L) is DomainOutcome.Failure)
            assertTrue(storage.favorite)
            assertTrue(address.rolloverKey() in settings.appSettings.value.behavior.client.reading.rolloverThreads)
        }

    @Test
    fun failedAddingFavoritePreservesSelection() =
        runBlocking {
            val settings = Settings(address, disabled = true)
            val storage = Library(address, false, failAdd = true)
            val library = RolloverAwareLibrary(storage, settings)
            assertTrue(library.setFavorite(address, null, true, 0L) is DomainOutcome.Failure)
            assertEquals(false, storage.favorite)
            val reading = settings.appSettings.value.behavior.client.reading
            assertTrue(address.rolloverKey() in reading.rolloverThreads)
            assertTrue(address.rolloverKey() in reading.disabledRolloverThreads)
        }

    @Test
    fun failedCleanupAfterAddingFavoriteRestoresPreviousState() =
        runBlocking {
            val settings = Settings(address, fail = true)
            val storage = Library(address, false)
            val library = RolloverAwareLibrary(storage, settings)
            assertTrue(library.setFavorite(address, null, true, 0L) is DomainOutcome.Failure)
            assertEquals(false, storage.favorite)
            assertTrue(address.rolloverKey() in settings.appSettings.value.behavior.client.reading.rolloverThreads)
        }

    private class Settings(
        address: ThreadAddress,
        private val fail: Boolean = false,
        disabled: Boolean = false,
    ) : AppSettingsRepository {
        override val appSettings =
            MutableStateFlow(
                AppSettings().let { app ->
                    val client = app.behavior.client
                    app.copy(
                        behavior =
                            app.behavior.copy(
                                client =
                                    client.copy(
                                        reading =
                                            client.reading.copy(
                                                rolloverThreads = setOf(address.rolloverKey()),
                                                disabledRolloverThreads =
                                                    if (disabled) setOf(address.rolloverKey()) else emptySet(),
                                            ),
                                    ),
                            ),
                    )
                },
            )

        override suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings): DomainOutcome<Unit> {
            if (fail) return DomainOutcome.Failure(DomainFailure.StorageUnavailable)
            appSettings.value = transform(appSettings.value)
            return DomainOutcome.Success(Unit)
        }
    }

    private class Library(
        private val address: ThreadAddress,
        var favorite: Boolean,
        private val failAdd: Boolean = false,
    ) : ThreadLibraryRepository {
        override suspend fun recordVisit(
            address: ThreadAddress,
            subject: String?,
            visitedAtEpochMillis: Long,
        ) = DomainOutcome.Success(Unit)

        override suspend fun setFavorite(
            address: ThreadAddress,
            subject: String?,
            favorite: Boolean,
            updatedAtEpochMillis: Long,
        ): DomainOutcome<Unit> {
            if (favorite && failAdd) return DomainOutcome.Failure(DomainFailure.StorageUnavailable)
            this.favorite = favorite
            return DomainOutcome.Success(Unit)
        }

        override suspend fun loadEntry(address: ThreadAddress): DomainOutcome<ThreadLibraryEntry?> =
            DomainOutcome.Success(ThreadLibraryEntry(this.address, null, 0, favorite))

        override suspend fun loadEntries(): DomainOutcome<List<ThreadLibraryEntry>> = DomainOutcome.Success(emptyList())
    }
}
