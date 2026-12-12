package com.solthariel.pawchan.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.infrastructure.sites.LocalForumMirror
import com.solthariel.pawchan.library.HistoryRowActions
import com.solthariel.pawchan.library.LibraryViewModel
import com.solthariel.pawchan.threads.threadTitle
import com.solthariel.pawchan.ui.copyPublicLink
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

/** Долгое нажатие на строку экрана «История»: убрать из истории, избранное и ссылка, как на вкладке «Тредов». */
@Composable
internal fun rememberHistoryRowActions(
    library: LibraryViewModel,
    remove: (Set<ThreadAddress>) -> Unit,
): HistoryRowActions {
    val notify = rememberCompactNotifier()
    val res = LocalResources.current

    val mirror = LocalForumMirror.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return HistoryRowActions(
        remove = { address -> remove(setOf(address)) },
        setFavorite = { entry, favorite ->
            scope.launch {
                val title = threadTitle(entry.address, entry.subject)
                if (library.setFavoriteAddress(entry.address, title, favorite) is DomainOutcome.Failure) {
                    notify(res.getString(L.ui_failed_to_change_favorites))
                }
            }
        },
        copyLink = { address -> publicThreadLink(address, mirror = mirror)?.let { context.copyPublicLink(it) } },
    )
}
