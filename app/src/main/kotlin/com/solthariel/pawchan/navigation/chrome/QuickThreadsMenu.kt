package com.solthariel.pawchan.navigation.chrome

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.AppMenuDialog
import com.solthariel.pawchan.core.ui.AppMenuTitle
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.model.ThreadAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

/**
 * Меню по долгому нажатию на значок, те же пункты, что у строки в «Тредах»: закрыть страницу, избранное, ссылка.
 * Избранное сохраняется в [scope] полоски, а не окна: окно закрывается сразу и унесло бы с собой свою корутину.
 */
@Composable
internal fun QuickThreadsMenu(
    target: QuickThreadsMenuTarget,
    actions: QuickThreadsActions,
    scope: CoroutineScope,
    onClose: () -> Unit,
) {
    val res = LocalResources.current
    val notify = rememberCompactNotifier()
    val thread = target.thread
    val run: (() -> Unit) -> () -> Unit = { action ->
        {
            onClose()
            action()
        }
    }
    val toggleFavorite: () -> Unit = {
        scope.launch {
            if (!actions.setFavorite(thread, !target.favorite)) notify(res.getString(L.ui_failed_to_change_favorites))
        }
    }
    AppMenuDialog(onClose) {
        AppMenuTitle(thread.title)
        if (target.closable) {
            ActionMenuItem(res.getString(L.ui_close), run { actions.close(thread.address) }, icon = UiIconKind.CLOSE)
        }
        ActionMenuItem(
            if (target.favorite) res.getString(L.ui_remove_from_favorites) else res.getString(L.ui_to_favorites),
            run(toggleFavorite),
            icon = if (target.favorite) UiIconKind.BOOKMARK_FILLED else UiIconKind.BOOKMARK_ADD,
        )
        ActionMenuItem(
            res.getString(L.ui_copy_link),
            run { actions.copyLink(thread.address) },
            icon = UiIconKind.LINK,
        )
    }
}

/** Что показывает меню: тред, в избранном ли он и можно ли его закрыть (открытая страница, не тред на экране). */
internal data class QuickThreadsMenuTarget(
    val thread: QuickThread,
    val favorite: Boolean,
    val closable: Boolean,
)

/** Читает состояние избранного заранее, чтобы пункт сразу был нужным, а не менялся на глазах. */
internal suspend fun quickThreadsMenuTarget(
    input: QuickThreadsInput,
    thread: QuickThread,
): QuickThreadsMenuTarget =
    QuickThreadsMenuTarget(
        thread,
        input.actions.isFavorite(thread.address),
        quickThreadClosable(input.pages, input.current, thread.address),
    )

/** Закрыть можно открытую страницу, но не тред, который сейчас на экране: он закрывается кнопкой «Назад». */
internal fun quickThreadClosable(
    pages: List<QuickThread>,
    current: ThreadAddress?,
    address: ThreadAddress,
): Boolean = address != current && pages.any { it.address == address }
