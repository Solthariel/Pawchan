package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.library.rolloverKey
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Удаление из избранного также снимает отметку автопереката. */
internal class RolloverAwareLibrary(
    private val delegate: ThreadLibraryRepository,
    private val settings: AppSettingsRepository,
) : ThreadLibraryRepository by delegate {
    private val mutex = Mutex()

    override suspend fun setFavorite(
        address: ThreadAddress,
        subject: String?,
        favorite: Boolean,
        updatedAtEpochMillis: Long,
    ): DomainOutcome<Unit> =
        mutex.withLock {
            val current = delegate.loadEntry(address)
            if (current is DomainOutcome.Failure) return@withLock current
            val wasFavorite = (current as DomainOutcome.Success).value?.favorite == true
            val result = delegate.setFavorite(address, subject, favorite, updatedAtEpochMillis)
            if (result is DomainOutcome.Failure || (favorite && wasFavorite)) return@withLock result
            // Clear stale selections on re-add, and remove selections on unfavorite.
            val cleanup = clearSelection(address)
            if (cleanup is DomainOutcome.Failure && favorite != wasFavorite) {
                delegate.setFavorite(address, subject, wasFavorite, updatedAtEpochMillis)
            }
            cleanup
        }

    /** Roll back only a favorite just added by rollover, without requiring another settings write. */
    suspend fun rollbackAddedFavorite(
        address: ThreadAddress,
        subject: String?,
        at: Long,
    ): DomainOutcome<Unit> =
        mutex.withLock {
            val reading =
                settings.appSettings
                    .first()
                    .behavior.client.reading
            if (address.rolloverKey() in reading.rolloverThreads) {
                DomainOutcome.Failure(DomainFailure.StorageUnavailable)
            } else {
                delegate.setFavorite(address, subject, false, at)
            }
        }

    private suspend fun clearSelection(address: ThreadAddress): DomainOutcome<Unit> =
        settings.updateAppSettings { app ->
            val client = app.behavior.client
            val reading = client.reading
            val key = address.rolloverKey()
            val next =
                reading.copy(
                    rolloverThreads = reading.rolloverThreads - key,
                    disabledRolloverThreads = reading.disabledRolloverThreads - key,
                )
            app.copy(behavior = app.behavior.copy(client = client.copy(reading = next)))
        }
}
