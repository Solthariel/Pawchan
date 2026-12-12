package com.solthariel.pawchan.infrastructure

import com.solthariel.pawchan.domain.boards.PostingAccessRepository
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.posting.EmojiCaptchaStep
import com.solthariel.pawchan.domain.posting.NewThreadDraft
import com.solthariel.pawchan.domain.posting.PostingCaptchaState
import com.solthariel.pawchan.domain.posting.PostingFailure
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.posting.PostingProgressObserver
import com.solthariel.pawchan.domain.posting.PostingRepository
import com.solthariel.pawchan.domain.posting.PostingRules
import com.solthariel.pawchan.domain.posting.ReplyDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasscodeFeaturesPostingRepositoryTest {
    private val biz = requireNotNull(BoardId.parse("biz"))

    private fun board(site: String) = BoardAddress(requireNotNull(SiteId.parse(site)), biz)

    private fun repository(passcode: Boolean) = PasscodeFeaturesPostingRepository(Rules, access(passcode))

    private fun access(passcode: Boolean) = Access(flowOf(passcode))

    @Test fun passcodeUnlocksTheBotOnAnotherBoardOf2ch() =
        runTest {
            val rules = repository(passcode = true).loadRules(board("dvach")) as PostingOutcome.Success
            assertTrue(rules.value.features.monkey)
        }

    @Test fun withoutPasscodeTheBotStaysOffThere() =
        runTest {
            val rules = repository(passcode = false).loadRules(board("dvach")) as PostingOutcome.Success
            assertFalse(rules.value.features.monkey)
        }

    @Test fun otherSitesNeverGetTheBotButton() =
        runTest {
            val rules = repository(passcode = true).loadRules(board("fourchan")) as PostingOutcome.Success
            assertFalse(rules.value.features.monkey)
        }

    @Test fun failuresPassThroughUntouched() =
        runTest {
            val failing = PasscodeFeaturesPostingRepository(Broken, access(true))
            assertTrue(failing.loadRules(board("dvach")) is PostingOutcome.Failure)
        }

    private class Access(
        override val hasPostingAccess: Flow<Boolean>,
    ) : PostingAccessRepository

    private object Rules : Stub() {
        override suspend fun loadRules(board: BoardAddress) = PostingOutcome.Success(PostingRules())
    }

    private object Broken : Stub() {
        override suspend fun loadRules(board: BoardAddress) = PostingOutcome.Failure(PostingFailure.InvalidResponse)
    }

    private abstract class Stub : PostingRepository {
        override suspend fun loadCaptcha(
            board: BoardAddress,
            thread: ThreadId?,
        ): PostingOutcome<PostingCaptchaState> = error("not used")

        override suspend fun selectEmoji(
            challengeId: String,
            emojiNumber: Int,
        ): PostingOutcome<EmojiCaptchaStep> = error("not used")

        override suspend fun submitReply(
            address: ThreadAddress,
            draft: ReplyDraft,
            observer: PostingProgressObserver,
        ): PostingOutcome<PostId> = error("not used")

        override suspend fun createThread(
            board: BoardAddress,
            draft: NewThreadDraft,
            observer: PostingProgressObserver,
        ): PostingOutcome<ThreadAddress> = error("not used")
    }
}
