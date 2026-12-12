package com.solthariel.pawchan.domain.workspace

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.AutoCloseTabs

/** Чем кончился тред: удалён с сервера, ушёл в архив или закрыт для постов. */
enum class ThreadEndingKind { DELETED, ARCHIVED, CLOSED }

/** Отметка вкладки: [since] — когда конец впервые увидели, [confirmed] — увидели ещё раз не раньше чем через сутки. */
data class ThreadEnding(
    val kind: ThreadEndingKind,
    val since: Long,
    val confirmed: Boolean = false,
)

/** Что показала одна проверка треда. */
sealed interface ThreadSighting {
    data object Alive : ThreadSighting

    /** Сеть или сервер ответили не по делу: вкладку это не меняет. */
    data object Unknown : ThreadSighting

    data class Ended(
        val kind: ThreadEndingKind,
    ) : ThreadSighting
}

/** Второе наблюдение засчитывается не раньше чем через это время после первого. */
const val DEAD_TAB_CONFIRM_MILLIS = 20L * 60 * 60 * 1000

const val DELETED_TAB_GRACE_MILLIS = 3L * 24 * 60 * 60 * 1000
const val FLAGGED_TAB_GRACE_MILLIS = 7L * 24 * 60 * 60 * 1000

/** Метку открытия обновляем не чаще раза в час: прокрутка не должна писать на диск. */
const val TAB_VISIT_STEP_MILLIS = 60L * 60 * 1000

/** Новая отметка вкладки после очередной проверки; живой тред снимает отметку, неясный ответ ничего не меняет. */
fun ThreadEnding?.after(
    sighting: ThreadSighting,
    now: Long,
): ThreadEnding? =
    when (sighting) {
        ThreadSighting.Alive -> null
        ThreadSighting.Unknown -> this
        is ThreadSighting.Ended -> advance(sighting.kind, now)
    }

private fun ThreadEnding?.advance(
    kind: ThreadEndingKind,
    now: Long,
): ThreadEnding {
    val old = this
    return when {
        old == null || old.kind != kind -> ThreadEnding(kind, now)
        old.confirmed -> old
        now - old.since >= DEAD_TAB_CONFIRM_MILLIS -> old.copy(confirmed = true)
        else -> old
    }
}

/** Применяет результаты проверки к вкладкам; вкладки, которых больше нет, пропускаются. */
fun WorkspaceState.withEndings(endings: Map<ThreadAddress, ThreadEnding?>): WorkspaceState {
    val updated =
        tabs.map { tab ->
            when {
                tab.address !in endings -> tab
                endings[tab.address] == tab.ending -> tab
                else -> tab.copy(ending = endings[tab.address])
            }
        }
    return if (updated == tabs) this else copy(tabs = updated)
}

/** Запоминает, что вкладку открывали; недавняя метка не перезаписывается. */
fun WorkspaceState.withTabVisited(
    address: ThreadAddress,
    now: Long,
): WorkspaceState {
    val tab = tabs.firstOrNull { it.address == address }
    val recent = tab == null || now - tab.visitedAt in 0 until TAB_VISIT_STEP_MILLIS
    return if (recent) this else copy(tabs = tabs.map { if (it.address == address) it.copy(visitedAt = now) else it })
}

/** Треды, чьи вкладки не закрываются: [keep] (избранное, текущий), с непрочитанными ответами, с вашими постами. */
fun WorkspaceState.protectedThreads(keep: Set<ThreadAddress>): Set<ThreadAddress> =
    keep +
        replies.filter { it.unread }.map { it.post.address.thread } +
        posts.filter { it.own }.map { it.post.address.thread }

/**
 * Закрывает вкладки тредов, чей конец подтверждён и давно прошёл. Не трогает защищённые треды
 * ([protectedThreads]). Порядок остальных вкладок и остальные данные остаются теми же.
 */
fun WorkspaceState.withoutDeadTabs(
    level: AutoCloseTabs,
    keep: Set<ThreadAddress>,
    now: Long,
): WorkspaceState {
    if (level == AutoCloseTabs.OFF) return this
    val shielded = protectedThreads(keep)
    val closing = tabs.filter { it.canBeClosed(level, shielded, now) }.mapTo(HashSet()) { it.address }
    return if (closing.isEmpty()) this else copy(tabs = tabs.filterNot { it.address in closing })
}

private fun OpenThread.canBeClosed(
    level: AutoCloseTabs,
    shielded: Set<ThreadAddress>,
    now: Long,
): Boolean {
    val end = ending ?: return false
    val reached = end.kind.ordinal < level.ordinal
    return reached && end.confirmed && address !in shielded && now - maxOf(end.since, visitedAt) >= end.kind.grace()
}

private fun ThreadEndingKind.grace(): Long =
    when (this) {
        ThreadEndingKind.DELETED -> DELETED_TAB_GRACE_MILLIS
        else -> FLAGGED_TAB_GRACE_MILLIS
    }
