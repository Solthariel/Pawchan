package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.MediaAttachment
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.ReadingReturnPoint
import com.solthariel.pawchan.domain.workspace.StoredReply
import com.solthariel.pawchan.domain.workspace.ThreadCopy
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import com.solthariel.pawchan.domain.workspace.markRead
import com.solthariel.pawchan.domain.workspace.storePost
import com.solthariel.pawchan.domain.workspace.withArhivachLink
import com.solthariel.pawchan.domain.workspace.withHiddenThread
import com.solthariel.pawchan.domain.workspace.withReadingPosition
import com.solthariel.pawchan.domain.workspace.withRepliesDismissed
import com.solthariel.pawchan.domain.workspace.withRoutes
import com.solthariel.pawchan.domain.workspace.withSeen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

/** Patch 63: the journal replays to the state that was written, whoever wrote it and however often it compacted. */
class WorkspaceJournalFuzzTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun randomChangesMatchAReferenceAcrossInstancesAndCompactions() =
        runBlocking {
            repeat(SEEDS) { seed ->
                val directory = temporary.newFolder()
                val limits = WorkspaceLimits(journalBytes = 2_048)
                val writers = List(2) { FileWorkspaceRepository(directory, limits) }
                val random = Random(seed)
                var model = WorkspaceState()
                repeat(STEPS) { step ->
                    val change = randomChange(random)
                    model = change(model)
                    assertSameOnDisk(model, writers[random.nextInt(writers.size)].update(change))
                    if (step % CHECK_EVERY == 0) assertSameOnDisk(model, reloaded(directory))
                }
                assertSameOnDisk(model, reloaded(directory))
            }
        }

    @Test fun splicesRebuildRandomLists() {
        val random = Random(SEEDS)
        repeat(LIST_CASES) {
            val old = List(random.nextInt(LIST_SIZE)) { random.nextInt(LIST_VALUES) }
            val new = List(random.nextInt(LIST_SIZE)) { random.nextInt(LIST_VALUES) }
            val rebuilt = old.toMutableList()
            listSplices(old, new).forEach { splice ->
                rebuilt.subList(splice.at, splice.at + splice.removed).clear()
                rebuilt.addAll(splice.at, splice.inserted)
            }
            assertEquals(new, rebuilt)
        }
    }

    @Test fun movingOneElementToTheEndRewritesOnlyThatElement() {
        val old = (1..500).toList()
        val new = old.filterNot { it == 120 } + 120
        assertEquals(listOf(120), listSplices(old, new).flatMap { it.inserted })
    }

    @Test fun oneChangeInALongListRewritesOneElement() {
        val old = (1..20_000).toList()
        val new = old.map { if (it == 7_000) -it else it }
        val splice = listSplices(old, new).single()
        assertEquals(6_999, splice.at)
        assertEquals(listOf(-7_000), splice.inserted)
    }

    @Test fun reopeningATabAmongFiveHundredAppendsASmallRecord() =
        runBlocking {
            val directory = temporary.newFolder()
            val repository = FileWorkspaceRepository(directory)
            val tabs = (1..500L).map { number -> OpenThread(journalThread(number), "t$number") }
            repository.update { it.copy(tabs = tabs) }
            val journal = File(directory, "workspace.log")
            val before = journal.length()
            val reopened = OpenThread(journalThread(120), "t120", 5, 30)
            repository.update { state ->
                state.copy(tabs = state.tabs.filterNot { it.address == reopened.address } + reopened)
            }
            assertTrue(journal.length() - before < SMALL_RECORD_BYTES)
            assertEquals(reopened, FileWorkspaceRepository(directory).load().tabs.last())
        }

    private fun randomChange(random: Random): (WorkspaceState) -> WorkspaceState {
        val thread = journalThread(random.nextLong(1, THREADS))
        val post = journalPost(thread, random.nextLong(1, POSTS))
        val number = random.nextInt(1, POSTS.toInt())
        val flag = random.nextBoolean()
        return if (flag) {
            ListChange(random.nextInt(LIST_CHANGES), thread, post, number)::applyTo
        } else {
            MarkChange(random.nextInt(MARK_CHANGES), thread, number.toLong(), random.nextBoolean())::applyTo
        }
    }
}

/** Списочные правки, как их делает приложение: вкладки, позиции, свои посты, ответы, копии. */
private class ListChange(
    val kind: Int,
    val thread: ThreadAddress,
    val post: BoardPost,
    val number: Int,
) {
    fun applyTo(state: WorkspaceState): WorkspaceState =
        when (kind) {
            0 -> state.copy(tabs = state.tabs.filterNot { it.address == thread } + OpenThread(thread, "t$number"))
            1 -> state.copy(tabs = state.tabs.filterNot { it.address == thread })
            2 -> state.withReadingPosition(thread, post.address.post.value, number)
            3 -> state.copy(tabs = state.tabs.shuffled(Random(number)))
            4 -> state.storePost(post, "title $number", own = number % 2 == 0)
            5 -> withReply(state, post)
            6 -> state.markRead(everyThirdReply(state, number))
            7 -> state.copy(replies = keptReplies(state, number))
            8 -> state.copy(copies = withoutCopy(state, thread) + journalCopy(thread, 2, number.toLong()))
            else -> state.copy(copies = withoutCopy(state, thread))
        }
}

/** Пометки и маршруты: просмотренные, скрытые, Архивач, точки возврата, вложения. */
private class MarkChange(
    val kind: Int,
    val thread: ThreadAddress,
    val number: Long,
    val flag: Boolean,
) {
    fun applyTo(state: WorkspaceState): WorkspaceState =
        when (kind) {
            0 -> state.withSeen(thread, number)
            1 -> state.withHiddenThread(thread, flag)
            2 -> state.withRepliesDismissed(thread, flag)
            3 -> state.withArhivachLink(thread, "https://arhivach.example/$number")
            4 -> state.withRoutes(last = if (flag) "thread/$number" else null, reading = "r$number")
            5 -> withReturn(state, thread, ReadingReturnPoint(number, 1))
            6 -> withReturn(state, thread, null)
            else -> withMedia(state, journalMedia("https://2ch.hk/b/src/$number.png"))
        }
}

private fun everyThirdReply(
    state: WorkspaceState,
    number: Int,
): Set<PostAddress> =
    state.replies
        .filterIndexed { index, _ -> index % 3 == number % 3 }
        .map { it.post.address }
        .toSet()

private fun withoutCopy(
    state: WorkspaceState,
    thread: ThreadAddress,
): List<ThreadCopy> = state.copies.filterNot { it.snapshot.address == thread }

private fun withReturn(
    state: WorkspaceState,
    thread: ThreadAddress,
    point: ReadingReturnPoint?,
): WorkspaceState {
    val returns = state.marks.readingReturns - thread
    val updated = if (point == null) returns else returns + (thread to point)
    return state.copy(marks = state.marks.copy(readingReturns = updated))
}

private fun keptReplies(
    state: WorkspaceState,
    number: Int,
): List<StoredReply> = state.replies.filterIndexed { index, _ -> (index + number) % 4 != 0 }

private fun withReply(
    state: WorkspaceState,
    post: BoardPost,
): WorkspaceState {
    val others = state.replies.filterNot { it.post.address == post.address }
    return state.copy(replies = others + StoredReply(post, null))
}

private fun withMedia(
    state: WorkspaceState,
    media: MediaAttachment,
): WorkspaceState = if (media in state.media) state else state.copy(media = state.media + media)

private suspend fun reloaded(directory: File): WorkspaceState = FileWorkspaceRepository(directory).load()

private const val SEEDS = 3
private const val STEPS = 200
private const val CHECK_EVERY = 25
private const val THREADS = 12L
private const val POSTS = 40L
private const val LIST_CHANGES = 10
private const val MARK_CHANGES = 8
private const val LIST_CASES = 3_000
private const val LIST_SIZE = 12
private const val LIST_VALUES = 6
private const val SMALL_RECORD_BYTES = 1_024
