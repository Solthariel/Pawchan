package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.ThreadAddress

/** Где искать пост по прямой ссылке на файл: тред загружен, пост найден или нет. */
sealed interface FilePostLookup {
    /** Явный номер, включая ОП. */
    data class Found(
        val post: Long,
    ) : FilePostLookup

    data object Missing : FilePostLookup

    /** Тред не удалось загрузить: искать негде. */
    data object Unavailable : FilePostLookup
}

/** Что делает пункт «Открыть пост» у ссылки на файл после поиска. */
internal sealed interface FileLinkOutcome {
    data class Preview(
        val reference: PostLink.Reference,
    ) : FileLinkOutcome

    data object Missing : FileLinkOutcome

    data class OpenThread(
        val address: ThreadAddress,
    ) : FileLinkOutcome
}

/** Найденный пост открывается превью; на экране без превью (нет маршрутизатора) идёт переход на тред с этим постом. */
internal fun FileLinkOutcome.Preview.openPost(
    router: ((PostLink.Reference) -> Unit)?,
    navigate: ((ThreadAddress, Long?) -> Unit)?,
) {
    val thread = reference.thread
    if (router != null) {
        router(reference)
    } else if (thread != null) {
        navigate?.invoke(thread, reference.post.value)
    }
}

/** Найденный пост открывается превью, как «>>N»; не найденный — подсказка; без данных — сам тред. */
internal fun FilePostLookup.outcome(address: ThreadAddress): FileLinkOutcome =
    when (this) {
        is FilePostLookup.Found -> {
            val id = PostId.parse(post)
            if (id == null) FileLinkOutcome.Missing else FileLinkOutcome.Preview(PostLink.Reference(id, address))
        }

        FilePostLookup.Missing -> {
            FileLinkOutcome.Missing
        }

        FilePostLookup.Unavailable -> {
            FileLinkOutcome.OpenThread(address)
        }
    }

/** Пост, который показывает пункт «Открыть пост» или «Открыть тред»: ссылка на тред ведёт к его ОП-посту. */
internal fun PostLinkTarget.previewReference(): PostLink.Reference? {
    val address = thread ?: return null
    val post = PostId.parse(postId ?: address.thread.value)
    return post?.let { PostLink.Reference(it, address) }
}
