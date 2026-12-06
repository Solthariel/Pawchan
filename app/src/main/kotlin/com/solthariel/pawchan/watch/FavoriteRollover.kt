package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.boards.BoardDetailsRepository
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.library.confirmsRollover
import com.solthariel.pawchan.domain.library.followsRollovers
import com.solthariel.pawchan.domain.library.rolloverCandidates
import com.solthariel.pawchan.domain.library.rolloverKey
import com.solthariel.pawchan.domain.library.rolloverReady
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import com.solthariel.pawchan.domain.settings.ReadingPreferences
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.library.RolloverAwareLibrary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Перекатывает только отмеченное избранное при однозначном подтверждении. */
internal class FavoriteRollover(
    private val library: ThreadLibraryRepository,
    private val threads: ThreadRepository,
    private val bumpLimit: suspend (BoardAddress) -> Int? = { null },
    private val settings: AppSettingsRepository? = null,
    private val onFollowed: (ThreadSnapshot) -> Unit = {},
) {
    // Network checks may run in parallel; only the final transfer is serialized.
    suspend fun follow(old: ThreadSnapshot): ThreadAddress? {
        val store = settings ?: return null
        val allowed = old.address.board.followsRollovers() && enabled(store, old.address) && isFavorite(old.address)
        val next = if (allowed) findNext(old) else null
        return next?.let {
            transferMutex.withLock {
                if (enabled(store, old.address) && isFavorite(old.address)) transfer(store, old, it) else null
            }
        }
    }

    private suspend fun findNext(old: ThreadSnapshot): ThreadSnapshot? {
        val candidates = rolloverCandidates(old)
        if (candidates.isEmpty() || !rolloverReady(old, bumpLimit(old.address.board))) return null
        val confirmed = mutableListOf<ThreadSnapshot>()
        var valid = true
        for (candidate in candidates) {
            when (val loaded = threads.loadThread(candidate)) {
                is DomainOutcome.Success -> if (confirmsRollover(old, loaded.value)) confirmed += loaded.value
                is DomainOutcome.Failure -> if (loaded.reason != DomainFailure.NotFound) valid = false
            }
            if (!valid || confirmed.size > 1) {
                valid = false
                break
            }
        }
        return if (valid) confirmed.singleOrNull() else null
    }

    private suspend fun transfer(
        store: AppSettingsRepository,
        old: ThreadSnapshot,
        next: ThreadSnapshot,
    ): ThreadAddress? {
        val oldReading =
            store.appSettings
                .first()
                .behavior.client.reading
        return when (val entry = library.loadEntry(next.address)) {
            is DomainOutcome.Success -> transferFavorite(store, old, next, oldReading, entry.value?.favorite == true)
            is DomainOutcome.Failure -> null
        }
    }

    private suspend fun transferFavorite(
        store: AppSettingsRepository,
        old: ThreadSnapshot,
        next: ThreadSnapshot,
        oldReading: ReadingPreferences,
        wasFavorite: Boolean,
    ): ThreadAddress? {
        val now = System.currentTimeMillis()
        if (library.setFavorite(next.address, next.subject, true, now) is DomainOutcome.Failure) return null
        var moved = false
        var keepOld = true
        val update =
            store.updateAppSettings { app ->
                val client = app.behavior.client
                val reading = client.reading
                val oldKey = old.address.rolloverKey()
                val newKey = next.address.rolloverKey()
                moved = reading.followRollovers && oldKey in reading.rolloverThreads &&
                    oldKey !in reading.disabledRolloverThreads
                keepOld = reading.keepOldRolloverFavorite
                if (!moved) {
                    app
                } else {
                    // An explicit earlier "off" for the new thread survives: the chain stops there.
                    val updated =
                        reading.copy(
                            rolloverThreads = reading.rolloverThreads - oldKey + newKey,
                            disabledRolloverThreads = reading.disabledRolloverThreads - oldKey,
                        )
                    app.copy(behavior = app.behavior.copy(client = client.copy(reading = updated)))
                }
            }
        return when {
            update is DomainOutcome.Failure || !moved -> {
                if (!wasFavorite) rollbackAddedFavorite(next, now)
                null
            }

            !keepOld && library.setFavorite(old.address, old.subject, false, now) is DomainOutcome.Failure -> {
                val restored = rollbackSelection(store, old.address, next.address, oldReading)
                if (restored && !wasFavorite) rollbackAddedFavorite(next, now)
                null
            }

            else -> {
                onFollowed(next)
                next.address
            }
        }
    }

    private suspend fun rollbackSelection(
        store: AppSettingsRepository,
        old: ThreadAddress,
        next: ThreadAddress,
        before: ReadingPreferences,
    ): Boolean {
        var restored = false
        val result =
            store.updateAppSettings { app ->
                val client = app.behavior.client
                val reading = client.reading
                val oldKey = old.rolloverKey()
                val newKey = next.rolloverKey()
                // A disabled flag the transfer did not set means the user touched the new thread meanwhile.
                val userTouchedNew =
                    newKey in reading.disabledRolloverThreads && newKey !in before.disabledRolloverThreads
                // Never overwrite a later user change to the new or old thread.
                restored = oldKey !in reading.rolloverThreads && newKey in reading.rolloverThreads && !userTouchedNew
                if (!restored) {
                    app
                } else {
                    // The transfer never clears disabled flags, so only the selection needs restoring.
                    val nextThreads =
                        if (newKey in before.rolloverThreads) {
                            reading.rolloverThreads + oldKey
                        } else {
                            reading.rolloverThreads - newKey + oldKey
                        }
                    val updated = reading.copy(rolloverThreads = nextThreads)
                    app.copy(behavior = app.behavior.copy(client = client.copy(reading = updated)))
                }
            }
        return result is DomainOutcome.Success && restored
    }

    private suspend fun rollbackAddedFavorite(
        next: ThreadSnapshot,
        now: Long,
    ) {
        if (library is RolloverAwareLibrary) {
            library.rollbackAddedFavorite(next.address, next.subject, now)
        } else {
            library.setFavorite(next.address, next.subject, false, now)
        }
    }

    private suspend fun enabled(
        store: AppSettingsRepository,
        address: ThreadAddress,
    ): Boolean {
        val value =
            store.appSettings
                .first()
                .behavior.client.reading
        val key = address.rolloverKey()
        return value.followRollovers && key in value.rolloverThreads && key !in value.disabledRolloverThreads
    }

    private suspend fun isFavorite(address: ThreadAddress): Boolean =
        when (val entry = library.loadEntry(address)) {
            is DomainOutcome.Success -> entry.value?.favorite == true
            is DomainOutcome.Failure -> false
        }

    private companion object {
        val transferMutex = Mutex()
    }
}

internal suspend fun BoardDetailsRepository.bumpLimit(board: BoardAddress): Int? =
    when (val loaded = loadInformation(board)) {
        is DomainOutcome.Success -> loaded.value.bumpLimit
        is DomainOutcome.Failure -> null
    }
