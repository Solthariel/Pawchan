package com.solthariel.pawchan.library

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.AppMenuDialog
import com.solthariel.pawchan.core.ui.AppMenuTitle
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.R.string as L

/** Название строки истории: тема треда или «Тред №N». */
internal fun historyEntryTitle(
    entry: LibraryEntryUi,
    res: Resources,
): String = entry.subject?.takeIf(String::isNotBlank) ?: res.getString(L.ui_thread_no, entry.threadId)

/** Меню по долгому нажатию на строку истории, как на остальных вкладках «Тредов»: убрать, избранное, ссылка. */
@Composable
internal fun HistoryRowMenu(
    entry: LibraryEntryUi,
    actions: HistoryRowActions,
    onClose: () -> Unit,
) {
    val res = LocalResources.current

    val run: (() -> Unit) -> () -> Unit = { action ->
        {
            onClose()
            action()
        }
    }
    AppMenuDialog(onClose) {
        AppMenuTitle(historyEntryTitle(entry, res))
        ActionMenuItem(
            res.getString(L.ui_remove_from_history),
            run { actions.remove(entry.address) },
            icon = UiIconKind.DELETE,
        )
        ActionMenuItem(
            if (entry.favorite) res.getString(L.ui_remove_from_favorites) else res.getString(L.ui_to_favorites),
            run { actions.setFavorite(entry, !entry.favorite) },
            icon = if (entry.favorite) UiIconKind.BOOKMARK_FILLED else UiIconKind.BOOKMARK_ADD,
        )
        ActionMenuItem(
            res.getString(L.ui_copy_link),
            run { actions.copyLink(entry.address) },
            icon = UiIconKind.LINK,
        )
    }
}
