package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.solthariel.pawchan.core.ui.FastScrollGesture
import com.solthariel.pawchan.domain.model.AttachmentId
import com.solthariel.pawchan.domain.model.AttachmentSource
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.MediaAttachment
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoader
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.navigation.defaultThreadAddress
import com.solthariel.pawchan.threads.LocalThreadPreviews
import com.solthariel.pawchan.threads.ThreadPreviewContext
import com.solthariel.pawchan.threads.ThreadPreviewLoader
import com.solthariel.pawchan.threads.ThreadRow
import com.solthariel.pawchan.threads.ThreadRowMode
import com.solthariel.pawchan.threads.ThreadRowUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** A row that comes back on screen (tab switch, scrolling back) must not blink through its placeholder. */
class ThreadPreviewRevisitRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val thumbnails =
        ThumbnailLoader(ApplicationProvider.getApplicationContext(), OkHttpClient(), diskEnabled = false)
    private val entered = CountDownLatch(BLOCKERS)

    @After fun close() {
        scope.cancel()
        compose.runOnIdle { thumbnails.close() }
    }

    @Test fun peekKnowsOnlyWhatWasAlreadyLoaded() {
        val warm = defaultThreadAddress(1)
        val loader = ThreadPreviewLoader(history(warm), null)
        assertNull(loader.peek(warm))
        runBlocking { loader.load(warm) }
        assertNotNull(loader.peek(warm))
        assertNull(loader.peek(defaultThreadAddress(2)))
    }

    @Test fun aReturningRowShowsItsPreviewInTheFirstFrameEvenWhileLoadingIsBusy() {
        val warm = defaultThreadAddress(1)
        val loader = ThreadPreviewLoader(history(warm), null)
        runBlocking { loader.load(warm) }
        val others = (2L..SEARCH_LIMIT).map { defaultThreadAddress(it) }.filter { slot(it) != slot(warm) }
        val busy = others.distinctBy { slot(it) }.take(BLOCKERS)
        busy.forEach { scope.launch { loader.load(it) } }
        assertTrue("both loading slots must be taken", entered.await(LATCH_SECONDS, TimeUnit.SECONDS))
        val context = ThreadPreviewContext(loader, ThumbnailLoading(thumbnails, FastScrollGesture())) {}
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalThreadPreviews provides context) {
                    ThreadRow(ThreadRowUi(warm, "Тестовый тред"), false, {}, {}, ThreadRowMode(selecting = false))
                }
            }
        }
        compose.onNodeWithTag("thread-preview-image", useUnmergedTree = true).assertExists()
    }

    private fun history(warm: ThreadAddress): ThreadHistoryRepository {
        val snapshot = snapshot(warm)
        return object : ThreadHistoryRepository {
            override suspend fun load(address: ThreadAddress) =
                if (address == warm) {
                    snapshot
                } else {
                    entered.countDown()
                    awaitCancellation()
                }

            override suspend fun save(snapshot: ThreadSnapshot) = Unit

            override suspend fun erase(address: ThreadAddress) = Unit
        }
    }

    private fun snapshot(address: ThreadAddress): ThreadSnapshot {
        val attachment =
            MediaAttachment(
                requireNotNull(AttachmentId.parse("op")),
                "op.jpg",
                AttachmentSource(requireNotNull(RemoteUrl.parse("https://2ch.su/op.jpg")), null),
                null,
                MediaKind.IMAGE,
            )
        val post =
            BoardPost(
                PostAddress(address, requireNotNull(PostId.parse(address.thread.value))),
                PostContent(PostDocument.plain(""), PostMetadata(null, null, false)),
                listOf(attachment),
            )
        return ThreadSnapshot(address, null, ThreadFlags(false, false, false), listOf(post))
    }

    /** Mirrors the loader's lock striping: two loads in different stripes can hold both permits at once. */
    private fun slot(address: ThreadAddress): Int = Math.floorMod(address.hashCode(), LOCK_COUNT)

    private companion object {
        const val BLOCKERS = 2
        const val LOCK_COUNT = 32
        const val SEARCH_LIMIT = 200L
        const val LATCH_SECONDS = 5L
    }
}
