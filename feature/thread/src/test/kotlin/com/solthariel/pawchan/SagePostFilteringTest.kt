package com.solthariel.pawchan

import com.solthariel.pawchan.thread.PostPreviewState
import com.solthariel.pawchan.thread.PostPreviewTarget
import com.solthariel.pawchan.thread.ThreadContentStatistics
import com.solthariel.pawchan.thread.ThreadPostVisibility
import com.solthariel.pawchan.thread.ThreadUiState
import com.solthariel.pawchan.thread.filteredContent
import com.solthariel.pawchan.thread.localPostPreview
import com.solthariel.pawchan.thread.withPreviewFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SagePostFilteringTest {
    private val address = defaultThreadAddress(1)
    private val op = toolsPost(1).let { it.copy(metadata = it.metadata.copy(sage = true)) }
    private val sage = toolsPost(2).let { it.copy(metadata = it.metadata.copy(sage = true)) }
    private val normal = toolsPost(3)
    private val raw =
        toolsContent(listOf(op, sage, normal)).copy(
            address = address,
            statistics = ThreadContentStatistics(replies = 2),
        )

    @Test
    fun disabledByDefaultAndEnabledHidesOnlySageReplies() {
        assertEquals(raw.posts, (raw.filteredContent(emptyList()) as ThreadUiState.Content).posts)
        val filtered = raw.filteredContent(emptyList(), hideSagePosts = true) as ThreadUiState.Content
        assertEquals(listOf(false, true, false), filtered.posts.map { it.metadata.hidden })
        assertEquals("sage", filtered.posts[1].metadata.contentFilterLabel)
        assertTrue(
            filtered.presentation.contentFilters.hits
                .isEmpty(),
        )
        assertEquals(raw.statistics, filtered.statistics)
        assertFalse(raw.posts[1].metadata.hidden)
    }

    @Test
    fun omittedSageCanStillBeOpenedByReferenceAndRevealDoesNotUndoManualHiding() {
        val manual = normal.copy(metadata = normal.metadata.copy(visibility = ThreadPostVisibility(hidden = true)))
        val source = raw.copy(posts = listOf(op, sage, manual))
        val filtered =
            source.filteredContent(emptyList(), showHiddenPosts = false, hideSagePosts = true)
                as ThreadUiState.Content
        assertEquals(listOf(1L, 3L), filtered.posts.map { it.id })
        assertTrue(
            requireNotNull(localPostPreview(PostPreviewTarget(address, 2), filtered))
                .posts
                .single()
                .metadata.hidden,
        )
        assertFalse(filtered.presentation.postPositions.containsKey(2L))
        val revealed = source.filteredContent(emptyList(), setOf(2L, 3L), false, true) as ThreadUiState.Content
        assertEquals(listOf(false, false, true), revealed.posts.map { it.metadata.hidden })
        assertEquals(source.statistics, revealed.statistics)
    }

    @Test
    fun remotePreviewUsesSageSettingForSinglePostAndReplyList() {
        val preview = PostPreviewState(content = raw, posts = listOf(sage), remote = true)
        assertTrue(
            preview
                .withPreviewFilters(emptyList(), false, true)
                .posts
                .single()
                .metadata.hidden,
        )
        assertTrue(
            preview
                .copy(replies = true)
                .withPreviewFilters(emptyList(), false, true)
                .posts
                .isEmpty(),
        )
        assertFalse(
            preview
                .withPreviewFilters(emptyList(), false, false)
                .posts
                .single()
                .metadata.hidden,
        )
    }
}
