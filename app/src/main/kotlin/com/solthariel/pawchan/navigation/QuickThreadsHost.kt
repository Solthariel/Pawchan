package com.solthariel.pawchan.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import com.solthariel.pawchan.core.ui.FastScrollGesture
import com.solthariel.pawchan.domain.library.ThreadLibraryRepository
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import com.solthariel.pawchan.infrastructure.sites.LocalForumMirror
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.navigation.chrome.LocalQuickThreads
import com.solthariel.pawchan.navigation.chrome.QuickThread
import com.solthariel.pawchan.navigation.chrome.QuickThreadsActions
import com.solthariel.pawchan.navigation.chrome.QuickThreadsInput
import com.solthariel.pawchan.navigation.chrome.QuickThreadsLook
import com.solthariel.pawchan.navigation.chrome.QuickThreadsThumbs
import com.solthariel.pawchan.navigation.chrome.quickThreadsWorthShowing
import com.solthariel.pawchan.threads.ThreadPreviewLoader
import com.solthariel.pawchan.threads.ThreadSourceUi
import com.solthariel.pawchan.threads.newPostsCount
import com.solthariel.pawchan.threads.threadTitle
import com.solthariel.pawchan.ui.copyPublicLink
import com.solthariel.pawchan.workspace.WorkspaceBinding
import com.solthariel.pawchan.workspace.openThread
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Собирает полоску быстрых вкладок один раз на всё приложение и отдаёт её в [LocalQuickThreads]: нижняя панель
 * рисует полоску на каждом экране, где она есть сама. Пока полоска выключена, ничего не читается и не
 * загружается. Сбор живёт над навигацией, а не в экране: переход между тредами не пересоздаёт загрузчик
 * миниатюр, счётчики и порядок значков, поэтому полоска не моргает.
 */
@Composable
internal fun rememberQuickThreads(
    dependencies: AppDependencies,
    binding: WorkspaceBinding?,
    entry: NavBackStackEntry?,
): QuickThreadsInput? {
    val flow = remember(binding) { binding?.appSettings?.appSettings ?: flowOf(AppSettings()) }
    val settings by flow.collectAsStateWithLifecycle(AppSettings())
    val navigation = settings.behavior.client.reading.navigation
    if (!navigation.layout.quickThreads.enabled || binding == null) return null
    return rememberQuickThreadsInput(openThreadAddress(entry), dependencies, binding, navigation)
}

/** Тред на экране прямо сейчас; на остальных экранах его нет, и счётчик показан у каждого значка. */
private fun openThreadAddress(entry: NavBackStackEntry?): ThreadAddress? =
    entry
        ?.takeIf { it.destination.route == AppRoute.THREAD }
        ?.arguments
        ?.toThreadAddress()

@Composable
private fun rememberQuickThreadsInput(
    current: ThreadAddress?,
    dependencies: AppDependencies,
    binding: WorkspaceBinding,
    navigation: NavigationPreferences,
): QuickThreadsInput? {
    val quick = navigation.layout.quickThreads
    val state by binding.controller.state.collectAsStateWithLifecycle()
    val pages = remember(state.tabs) { quickPages(state) }
    val reload = remember { mutableIntStateOf(0) }
    val favoritesWanted = quick.favoritesFirst || quick.favoritesOnly
    val shownPages = if (quick.favoritesOnly) emptyList<QuickThread>() else pages
    val favorites = rememberQuickFavorites(binding, favoritesWanted, current, reload.intValue)
    val counters = rememberQuickCounters(binding, shownPages + favorites, current)
    val look = rememberQuickThreadsLook(dependencies, binding, navigation.threadPreviews)
    val actions = rememberQuickThreadsActions(binding, reload)
    if (!quickThreadsWorthShowing(shownPages, favorites, favoritesWanted)) return null
    return QuickThreadsInput(shownPages, favorites, favoritesWanted, current, counters, look, actions)
}

/**
 * Один и тот же набор действий на все перерисовки: иначе вход полоски каждый раз «новый» и панель на всех экранах
 * перерисовывалась бы зря. Избранное, изменённое из меню, перечитывается: [reload] входит в ключ списка избранного.
 */
@Composable
private fun rememberQuickThreadsActions(
    binding: WorkspaceBinding,
    reload: MutableIntState,
): QuickThreadsActions {
    val context = LocalContext.current
    val mirror = LocalForumMirror.current
    return remember(binding, context, mirror) {
        QuickThreadsActions(
            open = { address -> binding.openThread(address, null) },
            close = { address -> binding.controller.closeTab(address) },
            copyLink = { address -> publicThreadLink(address, mirror = mirror)?.let { context.copyPublicLink(it) } },
            isFavorite = { address -> isQuickFavorite(binding.library, address) },
            setFavorite = { thread, favorite ->
                setQuickFavorite(binding.library, thread, favorite).also { reload.intValue++ }
            },
        )
    }
}

private suspend fun isQuickFavorite(
    library: ThreadLibraryRepository,
    address: ThreadAddress,
): Boolean =
    when (val loaded = library.loadEntry(address)) {
        is DomainOutcome.Success -> loaded.value?.favorite == true
        is DomainOutcome.Failure -> false
    }

private suspend fun setQuickFavorite(
    library: ThreadLibraryRepository,
    thread: QuickThread,
    favorite: Boolean,
): Boolean {
    val saved = library.setFavorite(thread.address, thread.title, favorite, System.currentTimeMillis())
    return saved is DomainOutcome.Success
}

/** «Страницы»: открытые треды, последний открытый первым; порядок значков потом держит сама полоска. */
private fun quickPages(state: WorkspaceState): List<QuickThread> =
    state.tabs.asReversed().map { QuickThread(it.address, threadTitle(it.address, it.title)) }

@Composable
private fun rememberQuickFavorites(
    binding: WorkspaceBinding,
    wanted: Boolean,
    current: ThreadAddress?,
    reload: Int,
): List<QuickThread> {
    val favorites by produceState(emptyList<QuickThread>(), binding, wanted, current, reload) {
        value = if (wanted) quickFavorites(binding.library) else emptyList()
    }
    return favorites
}

private suspend fun quickFavorites(library: ThreadLibraryRepository): List<QuickThread> =
    when (val loaded = library.loadFavorites()) {
        is DomainOutcome.Success -> loaded.value.map { QuickThread(it.address, threadTitle(it.address, it.subject)) }
        is DomainOutcome.Failure -> emptyList()
    }

/**
 * Новые посты по сохранённой истории, без сети. Счётчик есть и у открытого сейчас треда: он исчезает, когда посты
 * действительно прочитаны (отметка `seen` сдвинулась), а не оттого, что тред открыт. Пересчёт идёт при смене
 * открытого треда и отметок.
 */
@Composable
private fun rememberQuickCounters(
    binding: WorkspaceBinding,
    threads: List<QuickThread>,
    current: ThreadAddress?,
): Map<ThreadAddress, Int> {
    val addresses = threads.map { it.address }.distinct()
    val state by binding.controller.state.collectAsStateWithLifecycle()
    val seen = state.marks.seen
    val counters by produceState(emptyMap<ThreadAddress, Int>(), addresses, seen, current) {
        val history = binding.controller.history
        value = addresses.associateWith { newPostsCount(history?.load(it), seen[it]) }
    }
    return counters
}

@Composable
private fun rememberQuickThreadsLook(
    dependencies: AppDependencies,
    binding: WorkspaceBinding,
    previews: Boolean,
): QuickThreadsLook {
    val registered = dependencies.repositories.boards.sources
    val sources = remember(registered) { registered.associate { it.site to ThreadSourceUi(it.title, it.icon) } }
    val history = binding.controller.history
    val thumbs =
        remember(history, dependencies) {
            QuickThreadsThumbs(
                ThreadPreviewLoader(history, dependencies.threadRepository, dependencies.mediaLoaders.caches.previews),
                ThumbnailLoading(dependencies.mediaLoaders.thumbnailLoader, FastScrollGesture()),
            )
        }
    return QuickThreadsLook(thumbs.takeIf { previews }, sources)
}
