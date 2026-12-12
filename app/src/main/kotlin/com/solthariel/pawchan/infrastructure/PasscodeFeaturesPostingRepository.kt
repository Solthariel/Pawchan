package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.domain.boards.PostingAccessRepository
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.posting.PostingRepository
import com.solthariel.pawchan.domain.posting.PostingRules
import kotlinx.coroutines.flow.first

/**
 * С пасскодом бот @monkey работает на любой доске 2ch, а не только в /b/: форма показывает кнопку и там.
 * Кнопка выключена, пока пасскода нет, и на других сайтах.
 */
internal class PasscodeFeaturesPostingRepository(
    private val delegate: PostingRepository,
    private val access: PostingAccessRepository,
) : PostingRepository by delegate {
    override suspend fun loadRules(board: BoardAddress): PostingOutcome<PostingRules> {
        val outcome = delegate.loadRules(board)
        val rules = (outcome as? PostingOutcome.Success)?.value ?: return outcome
        val unlocked = board.site.value == DVACH_SITE && access.hasPostingAccess.first()
        return if (unlocked) {
            PostingOutcome.Success(rules.copy(features = rules.features.copy(monkey = true)))
        } else {
            outcome
        }
    }
}

private const val DVACH_SITE = "dvach"
