package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.LocalBottomOverlayInset
import com.solthariel.pawchan.core.ui.LocalTopOverlayInset
import com.solthariel.pawchan.core.ui.PawchanFastScrollbar
import com.solthariel.pawchan.core.ui.PostSeparator
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.media.thumbnail.rememberThumbnailLoading
import kotlinx.coroutines.launch

@Composable
internal fun ThreadContent(
    content: ThreadUiState.Content,
    list: LazyListState,
    bindings: ThreadContentBindings,
) {
    val loading = rememberThumbnailLoading(bindings.loader, list)
    val fresh = rememberThreadFreshPosts(content, list)
    val scope = rememberCoroutineScope()
    val reference: (Long) -> Unit = { id ->
        bindings.tools.openPostPreview(PostPreviewTarget(null, id), content)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = threadVerticalInsets(),
        ) {
            itemsIndexed(
                content.posts,
                key = { _, post -> post.id },
                contentType = { _, _ -> "thread-post" },
            ) { index, post ->
                ThreadShotRow(post.id, bindings.tools) {
                    Column(Modifier.readingReturnMarker(post.id == bindings.tools.readingReturn?.postId)) {
                        if (post.metadata.hidden) {
                            HiddenPostCard(
                                post,
                                onShow = { bindings.postActions.onShowHidden(post) },
                                onMenu = { bindings.tools.postMenuId = post.id },
                            )
                        } else {
                            ThreadPostItem(post, content, bindings, loading, reference, post.id in fresh.unseen)
                        }
                        PostSeparator(index, content.posts.lastIndex)
                    }
                }
            }
        }
        PawchanFastScrollbar(
            state = list,
            inputGesture = loading.gesture,
            markers = content.readingReturnScrollMarkers(bindings.tools.readingReturn),
            mode = com.solthariel.pawchan.core.ui.FastScrollMode.ITEMS,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        ThreadRefreshNoticeBar(fresh) { id ->
            content.presentation.postPositions[id]?.let { index -> scope.launch { list.scrollToThreadPost(index) } }
        }
    }
}

@Composable
private fun ThreadPostItem(
    post: ThreadPostUi,
    content: ThreadUiState.Content,
    bindings: ThreadContentBindings,
    loading: ThumbnailLoading,
    reference: (Long) -> Unit,
    fresh: Boolean,
) {
    Box {
        ThreadPostCard(
            post,
            loading,
            ThreadAttachmentActions(
                bindings.onOpen,
                bindings.onDownload,
                bindings.onMediaMenu,
            ),
            reference,
            ThreadPostOptions(
                appearance = bindings.appearance,
                selecting = bindings.tools.selecting,
                selected = post.id in bindings.tools.selected,
                selectionOutsideRow = true,
                changes = post.metadata.changes,
                replyLabel = content.presentation.replyIndex[post.id]?.label,
                interactions =
                    ThreadPostInteractions(
                        onReplies = { bindings.tools.replyPreviewPostId = post.id },
                        onSelect = { bindings.tools.toggleSelection(post.id) },
                        onMenu = { bindings.tools.postMenuId = post.id },
                        onQuote = { text ->
                            bindings.postActions.onQuote(selectedPostQuote(post.id, text))
                        },
                    ),
            ),
        )
        FreshPostHighlight(fresh)
    }
}

@Composable
private fun threadVerticalInsets(): PaddingValues {
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val bottom = threadBottomInset(LocalBottomOverlayInset.current, keyboard)
    return PaddingValues(top = LocalTopOverlayInset.current, bottom = bottom)
}

/** The last posts can be scrolled above whichever is taller: the bottom bar or the open keyboard (thread search). */
internal fun threadBottomInset(
    bottomBar: Dp,
    keyboard: Dp,
): Dp = maxOf(bottomBar, keyboard) + THREAD_LIST_BOTTOM_GAP

private val THREAD_LIST_BOTTOM_GAP = 8.dp
