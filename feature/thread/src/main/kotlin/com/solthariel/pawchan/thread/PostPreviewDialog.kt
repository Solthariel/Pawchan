package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solthariel.pawchan.core.ui.PostListSkeleton
import com.solthariel.pawchan.core.ui.PostSeparator
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.media.thumbnail.rememberThumbnailLoading
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun PostPreviewDialog(
    target: PostPreviewTarget,
    local: ThreadUiState.Content?,
    appearance: ThreadAppearance,
    bindings: PostPreviewBindings,
    resources: PostPreviewResources,
) {
    if (LocalPreviewLayer.current == null) {
        com.solthariel.pawchan.core.ui.ModalInlineLayer {
            PostPreviewDialogContent(target, local, appearance, bindings, resources)
        }
    } else {
        PostPreviewDialogContent(target, local, appearance, bindings, resources)
    }
}

@Composable
private fun PostPreviewDialogContent(
    target: PostPreviewTarget,
    local: ThreadUiState.Content?,
    appearance: ThreadAppearance,
    bindings: PostPreviewBindings,
    resources: PostPreviewResources,
) {
    val res = LocalResources.current

    val model: PostPreviewViewModel =
        viewModel(
            key = "post-preview",
            factory =
                PostPreviewViewModel.factory(
                    resources.repository,
                    resources.contentFilters,
                    target,
                    local,
                    postVisibility = resources.postVisibility,
                ),
        )
    DisposableEffect(model) { onDispose { model.cancelLoading() } }
    val state by model.state.collectAsStateWithLifecycle()
    var menuPost by remember(target) { mutableStateOf<ThreadPostUi?>(null) }
    val active = (LocalPreviewLayer.current?.depth ?: 0) == 0
    LaunchedEffect(active) { if (!active) menuPost = null }
    LaunchedEffect(target, local) { model.load(target, local) }
    val missing = postPreviewIsMissing(state, target)
    val notify = rememberCompactNotifier()
    LaunchedEffect(missing, active) {
        if (missing && active) {
            bindings.onClose()
            notify(res.getString(L.ui_message_not_found))
        }
    }
    if (missing) return
    PostPreviewWindow(
        state,
        target,
        PostPreviewPresentation(appearance, resources.thumbnails),
        bindings,
        { model.retry(target, local) },
    ) { menuPost = it }
    menuPost?.takeIf { active }?.let { post ->
        state.content?.let { PreviewPostMenu(post, it, resources.actions, bindings.onReply) { menuPost = null } }
    }
}

@Composable
internal fun PostPreviewWindow(
    state: PostPreviewState,
    target: PostPreviewTarget,
    presentation: PostPreviewPresentation,
    bindings: PostPreviewBindings,
    onRetry: () -> Unit,
    onMenu: (ThreadPostUi) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    SharedPostPreviewWindow(bindings.onClose) {
        holder.SaveableStateProvider("${target.address}/${target.postId}/${target.replies}") {
            Column {
                Box(Modifier.weight(1f, fill = false)) {
                    PreviewContent(state, presentation, bindings, target, onRetry, onMenu)
                }
            }
        }
    }
}

@Composable
fun SharedPostPreviewWindow(
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    PreviewWindowFrame(onClose) {
        PostSelectionHost(Modifier.fillMaxWidth(), content)
    }
}

@Composable
private fun PreviewContent(
    state: PostPreviewState,
    presentation: PostPreviewPresentation,
    bindings: PostPreviewBindings,
    target: PostPreviewTarget,
    onRetry: () -> Unit,
    onMenu: (ThreadPostUi) -> Unit,
) {
    val failure = state.failure
    when {
        failure != null -> PreviewFailure(failure, onRetry, bindings.openThreadAction(target))
        state.content == null -> PreviewLoading()
        state.posts.isEmpty() -> PreviewEmpty(target.replies, bindings.openThreadAction(target))
        else -> PreviewPosts(state, presentation, bindings, target, onMenu)
    }
}

@Composable
private fun PreviewFailure(
    failure: String,
    onRetry: () -> Unit,
    openThread: (() -> Unit)?,
) {
    val res = LocalResources.current
    Column(Modifier.padding(12.dp)) {
        Text(modelLabel(failure))
        Row {
            TextButton(onClick = onRetry) { Text(res.getString(L.ui_retry)) }
            openThread?.let { TextButton(onClick = it) { Text(res.getString(L.ui_open_thread_1c3f)) } }
        }
    }
}

@Composable
private fun PreviewLoading() {
    val description = LocalResources.current.getString(L.ui_loading_post_preview)
    PostListSkeleton(
        Modifier
            .fillMaxWidth()
            .testTag("preview-loading")
            .semantics { contentDescription = description },
        posts = PREVIEW_SKELETON_POSTS,
    )
}

@Composable
private fun PreviewEmpty(
    replies: Boolean,
    openThread: (() -> Unit)?,
) {
    val res = LocalResources.current
    Column(Modifier.padding(12.dp)) {
        Text(res.getString(if (replies) L.ui_no_replies_yet else L.ui_post_is_missing_or_deleted))
        val open = openThread.takeIf { !replies }
        if (open != null) TextButton(onClick = open) { Text(res.getString(L.ui_open_thread_1c3f)) }
    }
}

@Composable
private fun PreviewPosts(
    state: PostPreviewState,
    presentation: PostPreviewPresentation,
    bindings: PostPreviewBindings,
    target: PostPreviewTarget,
    onMenu: (ThreadPostUi) -> Unit,
) {
    val content = requireNotNull(state.content)
    val openThread = bindings.openThreadAction(target)
    val list = rememberLazyListState()
    val thumbnails = rememberThumbnailLoading(presentation.thumbnails, list)
    CompositionLocalProvider(
        LocalPostPreview provides bindings.onReference,
        LocalPostLinkAddress provides content.address,
    ) {
        LazyColumn(
            modifier = Modifier.testTag("preview-list"),
            state = list,
            contentPadding =
                androidx.compose.foundation.layout
                    .PaddingValues(8.dp),
        ) {
            itemsIndexed(
                state.posts,
                key = { _, post -> post.id },
                contentType = { _, _ -> "preview-post" },
            ) { index, post ->
                Column {
                    PreviewPostCard(
                        post,
                        content,
                        thumbnails,
                        presentation.appearance,
                        bindings,
                        PreviewPostActions({ onMenu(post) }, openThread.takeIf { index == 0 }),
                    )
                    PostSeparator(index, state.posts.lastIndex)
                }
            }
        }
    }
}

@Composable
private fun PreviewPostCard(
    post: ThreadPostUi,
    content: ThreadUiState.Content,
    thumbnails: ThumbnailLoading,
    appearance: ThreadAppearance,
    bindings: PostPreviewBindings,
    actions: PreviewPostActions,
) {
    val res = LocalResources.current
    val onMenu = actions.onMenu
    val openThread = actions.onOpenThread
    var revealed by androidx.compose.runtime.saveable
        .rememberSaveable(post.id, post.metadata.contentFilterLabel) { mutableStateOf(false) }
    if (post.metadata.hidden && !revealed) {
        HiddenPostCard(post, onShow = { revealed = true }, onMenu = onMenu)
        return
    }
    ThreadPostCard(
        post,
        thumbnails,
        ThreadAttachmentActions(bindings.onOpen, bindings.onDownload, {}),
        onPostReference = { bindings.onReference(PostLink.Reference(requireNotNull(PostId.parse(it)))) },
        options =
            ThreadPostOptions(
                appearance = appearance,
                replyLabel =
                    if (openThread != null) {
                        res.getString(L.ui_open_thread_1c3f)
                    } else {
                        content.presentation.replyIndex[post.id]?.label
                    },
                interactions =
                    ThreadPostInteractions(
                        onReplies = openThread ?: { bindings.onReplies(post.id) },
                        onMenu = onMenu,
                    ),
            ),
    )
}

/** «Открыть тред» превью: переход к треду поста, если экран умеет открывать треды. */
private fun PostPreviewBindings.openThreadAction(target: PostPreviewTarget): (() -> Unit)? =
    onOpenThread?.let { open -> target.address?.let { address -> { open(address, target.postId) } } }

private class PreviewPostActions(
    val onMenu: () -> Unit,
    val onOpenThread: (() -> Unit)?,
)

private const val PREVIEW_SKELETON_POSTS = 2
