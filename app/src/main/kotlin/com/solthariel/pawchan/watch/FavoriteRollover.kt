package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.boards.BoardDetailsRepository
import com.solthariel.pawchan.domain.library.RolloverCandidate
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.library.confirmsRollover
import com.solthariel.pawchan.domain.library.followsRollovers
import com.solthariel.pawchan.domain.library.rolloverCandidates
import com.solthariel.pawchan.domain.library.rolloverReady
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadRepository

/**
 * Автоперекат избранного: когда в избранном треде объявили перекат, новый тред встаёт в избранное вместо
 * старого, а старый остаётся в истории. Новый тред сначала загружается и проверяется; отвергнутые
 * кандидаты больше не загружаются, за раз проверяется не больше трёх.
 */
internal class FavoriteRollover(
    private val library: ThreadLibraryRepository,
    private val threads: ThreadRepository,
    private val bumpLimit: suspend (BoardAddress) -> Int? = { null },
    private val onFollowed: (ThreadSnapshot) -> Unit = {},
) {
    private val limits = HashMap<BoardAddress, Int?>()
    private val rejected = HashSet<ThreadAddress>()

    /** Адрес нового треда, если избранное перекатилось; null — перекатываться некуда или рано. */
    suspend fun follow(old: ThreadSnapshot): ThreadAddress? {
        val next = confirmedTarget(old)
        if (next != null) switchFavorite(old, next)
        return next?.address
    }

    private suspend fun confirmedTarget(old: ThreadSnapshot): ThreadSnapshot? {
        val found = if (old.address.board.followsRollovers()) rolloverCandidates(old) else emptyList()
        val fresh = found.filterNot { it.thread in rejected }
        val candidates = if (fresh.isNotEmpty() && isFavorite(old.address)) fresh else emptyList()
        val limit = if (candidates.isEmpty()) null else limitOf(old.address.board)
        return candidates.take(MAX_CHECKED_CANDIDATES).firstNotNullOfOrNull { candidate ->
            if (rolloverReady(old, candidate, limit)) confirmed(old, candidate) else null
        }
    }

    private suspend fun isFavorite(address: ThreadAddress): Boolean =
        when (val entry = library.loadEntry(address)) {
            is DomainOutcome.Success -> entry.value?.favorite == true
            is DomainOutcome.Failure -> false
        }

    /** Доска без известного лимита тоже запоминается, чтобы не спрашивать её при каждой проверке. */
    private suspend fun limitOf(board: BoardAddress): Int? {
        if (board !in limits) limits[board] = bumpLimit(board)
        return limits[board]
    }

    private suspend fun confirmed(
        old: ThreadSnapshot,
        candidate: RolloverCandidate,
    ): ThreadSnapshot? {
        val next =
            when (val loaded = threads.loadThread(candidate.thread)) {
                is DomainOutcome.Success -> loaded.value
                is DomainOutcome.Failure -> null
            }
        val accepted = next?.takeIf { confirmsRollover(old, it, candidate.byOriginalPoster) }
        if (next != null && accepted == null) rejected += candidate.thread
        return accepted
    }

    private suspend fun switchFavorite(
        old: ThreadSnapshot,
        next: ThreadSnapshot,
    ) {
        val now = System.currentTimeMillis()
        if (library.setFavorite(next.address, next.subject, true, now) is DomainOutcome.Success) {
            library.setFavorite(old.address, old.subject, false, now)
            onFollowed(next)
        }
    }

    private companion object {
        const val MAX_CHECKED_CANDIDATES = 3
    }
}

/** Бамп-лимит доски для автопереката; null — доска его не сообщила или не ответила. */
internal suspend fun BoardDetailsRepository.bumpLimit(board: BoardAddress): Int? =
    when (val loaded = loadInformation(board)) {
        is DomainOutcome.Success -> loaded.value.bumpLimit
        is DomainOutcome.Failure -> null
    }
