package com.solthariel.pawchan.threads

import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.MediaAttachment
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.media.PostMediaDisplay
import com.solthariel.pawchan.media.toMediaAttachmentUi
import com.solthariel.pawchan.media.withMediaOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Только строки в композиции запрашивают ОП, не более двух одновременных загрузок. */
internal class ThreadPreviewLoader(
    private val history: ThreadHistoryRepository?,
    private val remote: ThreadRepository?,
) {
    private val permits = Semaphore(PREVIEW_CONCURRENCY)
    private val locks = Array(PREVIEW_LOCK_COUNT) { Mutex() }
    private val loaded = LinkedHashMap<ThreadAddress, PostMediaDisplay>()

    /** What is already loaded, without waiting: a row that returns to the screen shows it in its first frame. */
    fun peek(address: ThreadAddress): PostMediaDisplay? = synchronized(loaded) { loaded[address] }

    suspend fun load(address: ThreadAddress): PostMediaDisplay? =
        locks[Math.floorMod(address.hashCode(), locks.size)].withLock {
            permits.withPermit {
                synchronized(loaded) { loaded[address] }?.let { return@withPermit it }
                val cached = history?.load(address)?.takeIf { it.address == address && it.openingPost() != null }
                val snapshot = cached ?: loadRemote(address) ?: return@withPermit null
                val opening = snapshot.takeIf { it.address == address }?.openingPost() ?: return@withPermit null
                val display = withContext(Dispatchers.Default) { opening.previewDisplay(address) }
                synchronized(loaded) {
                    loaded[address] = display
                    while (loaded.size > PREVIEW_CACHE_SIZE) loaded.remove(loaded.keys.first())
                }
                display
            }
        }

    private suspend fun loadRemote(address: ThreadAddress): ThreadSnapshot? {
        val repository = remote ?: return null
        // Короткоживущая строка при быстром пролистывании не запускает сетевой запрос треда.
        delay(REMOTE_PREVIEW_DELAY_MS)
        return (repository.loadThread(address) as? DomainOutcome.Success)?.value
    }
}

private fun ThreadSnapshot.openingPost(): BoardPost? =
    posts.firstOrNull { it.address.thread == address && it.address.post.value == address.thread.value }

private fun BoardPost.previewDisplay(address: ThreadAddress): PostMediaDisplay =
    PostMediaDisplay(
        attachments
            .map(MediaAttachment::toMediaAttachmentUi)
            .withMediaOwner(address.thread.value, threadAddress = address),
    )

private const val PREVIEW_CONCURRENCY = 2
private const val PREVIEW_LOCK_COUNT = 32
private const val PREVIEW_CACHE_SIZE = 200
private const val REMOTE_PREVIEW_DELAY_MS = 500L
