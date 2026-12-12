package com.solthariel.pawchan.workspace

import com.solthariel.pawchan.domain.boards.BoardDirectoryEntry
import com.solthariel.pawchan.domain.boards.BoardDirectoryRepository
import com.solthariel.pawchan.domain.catalog.CatalogRepository
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadRecheck
import com.solthariel.pawchan.domain.workspace.ThreadEndingKind
import com.solthariel.pawchan.domain.workspace.ThreadSighting

internal fun CatalogRepository.asBoardListing(): BoardListing =
    BoardListing { board ->
        (loadCatalog(board) as? DomainOutcome.Success)?.value?.threads?.associate { it.address to it.flags.closed }
    }

internal fun ThreadRecheck.asThreadProbe(): ThreadProbe = ThreadProbe { address -> sightingOf(recheckThread(address)) }

/** 404 и архив это конец треда; любая другая ошибка (сеть, 5xx, защита) ничего не говорит о треде. */
internal fun sightingOf(outcome: DomainOutcome<ThreadSnapshot>): ThreadSighting =
    when {
        outcome is DomainOutcome.Success -> sightingOf(outcome.value.flags)
        outcome == DomainOutcome.Failure(DomainFailure.NotFound) -> ThreadSighting.Ended(ThreadEndingKind.DELETED)
        else -> ThreadSighting.Unknown
    }

private fun sightingOf(flags: ThreadFlags): ThreadSighting =
    when {
        flags.archived -> ThreadSighting.Ended(ThreadEndingKind.ARCHIVED)
        flags.closed -> ThreadSighting.Ended(ThreadEndingKind.CLOSED)
        else -> ThreadSighting.Alive
    }

/** Избранные адреса; null, если библиотека не прочиталась: тогда ничего не закрываем и не проверяем. */
internal suspend fun ThreadLibraryRepository.favoriteAddresses(): Set<ThreadAddress>? =
    (loadFavorites() as? DomainOutcome.Success)?.value?.mapTo(HashSet()) { it.address }

/** Каталогу досок 2ch нужен справочник только для запоминания скорости доски; в фоне он не нужен. */
internal object NoBoardDirectory : BoardDirectoryRepository {
    override suspend fun loadBoards(forceRefresh: Boolean) = DomainOutcome.Success(emptyList<BoardDirectoryEntry>())
}
