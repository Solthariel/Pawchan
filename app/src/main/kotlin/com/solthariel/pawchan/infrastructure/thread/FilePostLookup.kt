package com.solthariel.pawchan.infrastructure.thread

import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.thread.FilePostLookup

/** Пост ищется по ключу файла, предоставленному адаптером сайта. */
internal suspend fun ThreadRepository.findFilePost(
    address: ThreadAddress,
    url: String,
    filePath: (String) -> String?,
): FilePostLookup {
    val path = filePath(url)
    val snapshot = if (path == null) null else (loadThread(address) as? DomainOutcome.Success)?.value
    val post = snapshot?.posts?.firstOrNull { post -> post.attachments.any { filePath(it.remoteUrl.value) == path } }
    return when {
        path == null -> {
            FilePostLookup.Missing
        }

        snapshot == null -> {
            FilePostLookup.Unavailable
        }

        post == null -> {
            FilePostLookup.Missing
        }

        else -> {
            FilePostLookup.Found(post.address.post.value)
        }
    }
}
