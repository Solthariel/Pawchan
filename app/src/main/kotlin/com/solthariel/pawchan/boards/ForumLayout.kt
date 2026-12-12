package com.solthariel.pawchan.boards

import androidx.compose.runtime.staticCompositionLocalOf
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource

/**
 * Порядок и видимость форумов в переключателе, на экране досок и в свайпе («Настроить форумы»). Пустой порядок:
 * как зарегистрированы. Ссылка на тред или доску спрятанного форума открывается как раньше; на экране досок вместо
 * него показан первый видимый форум.
 */
internal data class ForumLayout(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
)

internal val LocalForumLayout = staticCompositionLocalOf { ForumLayout() }

/** Все форумы в сохранённом порядке; незнакомые порядку остаются в конце в прежней очерёдности. */
internal fun List<ForumBoardSource>.inForumOrder(layout: ForumLayout): List<ForumBoardSource> =
    sortedBy { source -> layout.order.indexOf(source.site.value).takeIf { it >= 0 } ?: Int.MAX_VALUE }

/** Форумы переключателя: без спрятанных; если спрятаны все, показываются все. */
internal fun List<ForumBoardSource>.visibleForums(layout: ForumLayout): List<ForumBoardSource> {
    val ordered = inForumOrder(layout)
    return ordered.filter { it.site.value !in layout.hidden }.ifEmpty { ordered }
}

/** Порядок со всеми форумами, чтобы сдвиги шли по позициям; лишние id спрятанных отбрасываются. */
internal fun ForumLayout.completeFor(forums: List<ForumBoardSource>): ForumLayout {
    val ordered = forums.inForumOrder(this).map { it.site.value }
    return ForumLayout(ordered, hidden.filter { it in ordered }.toSet())
}

internal fun ForumLayout.visibleCount(): Int = order.count { it !in hidden }

/** Сдвиг форума на [delta] позиций; за край списка не уходит. */
internal fun ForumLayout.withMovedForum(
    index: Int,
    delta: Int,
): ForumLayout {
    val target = index + delta
    if (index !in order.indices || target !in order.indices) return this
    return copy(order = order.toMutableList().apply { add(target, removeAt(index)) })
}

/** Последний видимый форум спрятать нельзя: переключателю нужен хотя бы один. */
internal fun ForumLayout.withForumShown(
    id: String,
    shown: Boolean,
): ForumLayout =
    when {
        shown -> copy(hidden = hidden - id)
        visibleCount() <= 1 -> this
        else -> copy(hidden = hidden + id)
    }
