package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.media.MediaAttachmentUi

/** Prepared on the storage background path. Generic thread state stays private to this class. */
class SavedPostPresentation private constructor(
    val address: PostAddress,
    private val post: ThreadPostUi,
    private val content: ThreadUiState.Content,
) {
    val attachments: List<MediaAttachmentUi> get() = post.attachments
    val replyLabel: String? get() = content.presentation.replyIndex[post.id]?.label

    /** Текст поста без разметки — для поиска по Избранному. */
    val plainText: String get() = post.document.plainText

    companion object {
        fun prepare(snapshot: ThreadSnapshot): Map<Long, SavedPostPresentation> {
            val content = requireNotNull(DomainOutcome.Success(snapshot).toThreadUiState() as? ThreadUiState.Content)
            return content.posts.associate { post ->
                post.id to
                    SavedPostPresentation(
                        PostAddress(snapshot.address, requireNotNull(PostId.parse(post.id))),
                        post,
                        content,
                    )
            }
        }
    }
}
