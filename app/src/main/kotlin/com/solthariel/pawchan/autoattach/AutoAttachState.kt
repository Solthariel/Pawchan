package com.solthariel.pawchan.autoattach

import com.solthariel.pawchan.domain.model.ThreadAddress

/**
 * Всё, что помнит автоприкрепление: включённые паки (подпапки «Автокартинок»), набор паков для доски, порядок,
 * включённые треды и место в очереди. Очередь у каждого треда своя: курсор хранится под [cursorKey].
 */
internal data class AutoAttachState(
    val packs: Set<String> = emptySet(),
    val order: AutoAttachOrder = AutoAttachOrder.BY_DATE,
    val end: AutoAttachEnd = AutoAttachEnd.RESTART,
    val boards: Map<String, Set<String>> = emptyMap(),
    val threads: Map<String, Long> = emptyMap(),
    val cursors: Map<String, AutoCursor> = emptyMap(),
    val hideFromGallery: Boolean = true,
)

/** Запись о включённом треде живёт столько после последнего использования. */
internal const val AUTO_THREAD_MAX_AGE_MILLIS = 120L * 24L * 60L * 60L * 1000L

internal fun boardKey(address: ThreadAddress): String = "${address.site.value}/${address.board.board.value}"

internal fun threadKey(address: ThreadAddress): String = "${boardKey(address)}/${address.thread.value}"

/** Набор паков доски сильнее общего набора; пустой набор доски значит «здесь не прикреплять». */
internal fun AutoAttachState.packsFor(address: ThreadAddress): Set<String> = boards[boardKey(address)] ?: packs

/** Один набор паков: один ключ, в каком бы порядке паки ни включали. */
internal fun packsKey(packs: Set<String>): String = packs.sorted().joinToString("|")

/** Очередь треда для этого набора паков: другой тред и другой набор идут каждый с первой картинки. */
internal fun cursorKey(
    address: ThreadAddress,
    packs: Set<String>,
): String = "${threadKey(address)}$CURSOR_SEPARATOR${packsKey(packs)}"

/** Курсор принадлежит треду из [threads]; курсоры старой общей очереди и забытых тредов не принадлежат никому. */
internal fun Map<String, AutoCursor>.ownedBy(threads: Map<String, Long>): Map<String, AutoCursor> =
    filterKeys { key -> key.substringBefore(CURSOR_SEPARATOR, "") in threads }

private const val CURSOR_SEPARATOR = "#"

/** Тред включают, а паков для него нет: без выбора паков включение ничего бы не дало. */
internal fun AutoAttachState.enablingWithoutPacks(address: ThreadAddress): Boolean =
    threadKey(address) !in threads && packsFor(address).isEmpty()

internal fun AutoAttachState.withThread(
    address: ThreadAddress,
    enabled: Boolean,
    now: Long,
): AutoAttachState {
    val alive = threads.filterValues { now - it < AUTO_THREAD_MAX_AGE_MILLIS }
    val key = threadKey(address)
    val kept = if (enabled) alive + (key to now) else alive - key
    return copy(threads = kept, cursors = cursors.ownedBy(kept))
}

internal fun AutoAttachState.withBoardPacks(
    address: ThreadAddress,
    names: Set<String>?,
): AutoAttachState {
    val key = boardKey(address)
    return copy(boards = if (names == null) boards - key else boards + (key to names))
}

/** После отправки: курсор очереди треда сдвигается, а запись о треде получает свежую дату. */
internal fun AutoAttachState.withSent(
    address: ThreadAddress,
    sent: AutoPick,
    folder: String,
    now: Long,
): AutoAttachState {
    val key = threadKey(address)
    val refreshed = if (key in threads) threads + (key to now) else threads
    return copy(cursors = cursors + (folder to sent.after), threads = refreshed)
}
