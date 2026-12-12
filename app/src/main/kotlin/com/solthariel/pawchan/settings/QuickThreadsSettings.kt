package com.solthariel.pawchan.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.QuickThreads
import com.solthariel.pawchan.R.string as L

/**
 * «Интерфейс → Нижняя панель → Быстрые вкладки»: полоска миниатюр тредов в самой нижней панели, на каждом экране,
 * где панель есть. Включается и выключается здесь; что на ней стоит, выбирается отдельной строкой.
 */
@Composable
internal fun quickThreadsItems(
    quick: QuickThreads,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsItem> {
    val res = LocalResources.current
    return listOf(
        SettingsItem.Toggle(
            res.getString(L.ui_quick_threads),
            res.getString(L.ui_quick_threads_description),
            quick.enabled,
        ) { enabled -> update { it.withQuickThreads { current -> current.copy(enabled = enabled) } } },
        SettingsItem.Choice(
            res.getString(L.ui_quick_threads_source),
            listOf(
                res.getString(L.ui_quick_threads_favorites_only),
                res.getString(L.ui_quick_threads_pages),
                res.getString(L.ui_quick_threads_favorites),
            ),
            quick.sourceIndex(),
        ) { index -> update { it.withQuickThreads { current -> current.withSourceIndex(index) } } },
    )
}

/** Меняет только полоску быстрых вкладок; порядок кнопок, вкладки «Тредов» и форумы не трогаются. */
internal fun AppSettings.withQuickThreads(change: (QuickThreads) -> QuickThreads): AppSettings =
    withNavigation { navigation ->
        navigation.copy(layout = navigation.layout.copy(quickThreads = change(navigation.layout.quickThreads)))
    }

/** Строка выбора «Что в полоске»: 0 только избранное, 1 последние страницы, 2 избранное, затем страницы. */
internal fun QuickThreads.sourceIndex(): Int =
    when {
        favoritesOnly -> SOURCE_FAVORITES_ONLY
        favoritesFirst -> SOURCE_FAVORITES_THEN_PAGES
        else -> SOURCE_PAGES
    }

internal fun QuickThreads.withSourceIndex(index: Int): QuickThreads =
    copy(favoritesFirst = index == SOURCE_FAVORITES_THEN_PAGES, favoritesOnly = index == SOURCE_FAVORITES_ONLY)

private const val SOURCE_FAVORITES_ONLY = 0
private const val SOURCE_PAGES = 1
private const val SOURCE_FAVORITES_THEN_PAGES = 2
