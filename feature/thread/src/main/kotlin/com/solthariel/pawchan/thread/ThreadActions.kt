package com.solthariel.pawchan.thread

import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.thread.watch.ThreadWatcherUiState

internal data class ThreadActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onFavoriteToggle: () -> Unit,
    val onChallenge: (String) -> Unit,
    val onWatcherToggle: () -> Unit = {},
    /** Открыть ответ; текст (цитата или >>номер) вставляется в форму, null — пустая форма. */
    val onReplyTo: (String?) -> Unit = {},
    val menu: ThreadMenuActions = ThreadMenuActions(),
) {
    val history: ThreadHistoryActions? get() = menu.history
    val rollover: ThreadRolloverAction get() = menu.rollover
}

internal data class ThreadMenuActions(
    val history: ThreadHistoryActions? = null,
    val rollover: ThreadRolloverAction = ThreadRolloverAction(),
)

internal data class ThreadRolloverAction(
    val enabled: Boolean = false,
    /** Ложь, пока автоперекат выключен в общих настройках: пункта в меню тогда нет. */
    val available: Boolean = true,
    val toggle: () -> Unit = {},
)

/** Пункты «Содержимое ›» меню треда, работающие с историей. */
internal data class ThreadHistoryActions(
    val clearOld: () -> Unit,
    val clearDeleted: () -> Unit,
    val erase: () -> Unit,
    /** Добавляет посты копии (Архивача) удалёнными; результат — число восстановленных постов. */
    val restore: (ThreadSnapshot, (Int) -> Unit) -> Unit = { _, _ -> },
)

internal data class ThreadPresentation(
    val watcherState: ThreadWatcherUiState = ThreadWatcherUiState(),
    val reports: ThreadReportController? = null,
    val postContext: ThreadPostContext? = null,
    val repliesEnabled: Boolean = true,
    /** Стрелка тулбара уводит в каталог доски треда; системное «Назад» остаётся прежним. */
    val boardExit: (() -> Unit)? = null,
)

/** Действия для тулбара: «Назад» заменяется выходом в доску, если он задан. */
internal fun ThreadActions.withBoardExit(exit: (() -> Unit)?): ThreadActions = exit?.let { copy(onBack = it) } ?: this
