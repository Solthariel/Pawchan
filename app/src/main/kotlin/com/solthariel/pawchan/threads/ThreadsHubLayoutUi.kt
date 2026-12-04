package com.solthariel.pawchan.threads

import android.content.res.Resources
import androidx.compose.runtime.staticCompositionLocalOf
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.R.string as L

/** Раскладка вкладок «Тредов» из настроек: известна с первого кадра, экран не мигает порядком по умолчанию. */
internal val LocalThreadsLayout = staticCompositionLocalOf { NavigationLayout() }

/** Вкладки «Тредов» в выбранном порядке без скрытых; если скрыли все, остаются «Страницы». */
internal fun threadsTabs(layout: NavigationLayout): List<ThreadsHubItem> {
    val normalized = layout.normalized()
    val tabs = normalized.threads.filter { it.tab && it !in normalized.threadsInMenu }
    return tabs.ifEmpty { listOf(ThreadsHubItem.PAGES) }
}

/** Пункты ⋮: скрытые вкладки в выбранном порядке, затем сохранённые копии и загрузки. */
internal fun threadsMenuItems(layout: NavigationLayout): List<ThreadsHubItem> {
    val tabs = threadsTabs(layout)
    val hidden = layout.normalized().threads.filter { it.tab && it !in tabs }
    return hidden + listOf(ThreadsHubItem.COPIES, ThreadsHubItem.DOWNLOADS)
}

/**
 * Вкладки экрана вместе со скрытым списком, который открыли из ⋮: он временно встаёт последним.
 * У «Истории», сохранённых копий и загрузок свои экраны, во вкладки они так не попадают.
 */
internal fun threadsTabsWith(
    layout: NavigationLayout,
    peeked: ThreadsHubItem?,
): List<ThreadsHubItem> {
    val tabs = threadsTabs(layout)
    val extra = peeked?.takeIf { it.section() != null && it !in tabs }
    return if (extra == null) tabs else tabs + extra
}

internal fun ThreadsHubItem.section(): ThreadsSection? =
    when (this) {
        ThreadsHubItem.PAGES -> ThreadsSection.PAGES
        ThreadsHubItem.FAVORITES -> ThreadsSection.FAVORITES
        ThreadsHubItem.REPLIES -> ThreadsSection.REPLIES
        else -> null
    }

/** Подпись вкладки, пункта ⋮ и строки настройки. */
internal fun Resources.threadsHubLabel(item: ThreadsHubItem): String =
    getString(
        when (item) {
            ThreadsHubItem.PAGES -> L.ui_pages
            ThreadsHubItem.FAVORITES -> L.ui_favorites_tab
            ThreadsHubItem.REPLIES -> L.ui_replies
            ThreadsHubItem.HISTORY -> L.ui_history
            ThreadsHubItem.COPIES -> L.ui_saved_copies
            ThreadsHubItem.DOWNLOADS -> L.ui_downloads
        },
    )

internal fun ThreadsHubItem.linkIcon(): UiIconKind =
    when (this) {
        ThreadsHubItem.PAGES -> UiIconKind.FORUM
        ThreadsHubItem.FAVORITES -> UiIconKind.BOOKMARK
        ThreadsHubItem.REPLIES -> UiIconKind.REPLY
        ThreadsHubItem.HISTORY -> UiIconKind.DOCUMENT
        else -> UiIconKind.SAVE
    }

internal fun ThreadsLinkActions.open(item: ThreadsHubItem) {
    when (item) {
        ThreadsHubItem.HISTORY -> history()
        ThreadsHubItem.COPIES -> copies()
        ThreadsHubItem.DOWNLOADS -> downloads()
        else -> Unit
    }
}
