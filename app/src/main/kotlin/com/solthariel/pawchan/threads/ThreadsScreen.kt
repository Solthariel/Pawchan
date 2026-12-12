package com.solthariel.pawchan.threads

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.UiChoiceSegments
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.library.HistoryClearHost
import com.solthariel.pawchan.library.HistoryContent
import com.solthariel.pawchan.library.LibraryUiState
import com.solthariel.pawchan.library.ListPicking
import com.solthariel.pawchan.library.RowPicker
import com.solthariel.pawchan.library.SelectionDeleteHost
import com.solthariel.pawchan.library.TextSearch
import com.solthariel.pawchan.library.ThreadSearchScope
import com.solthariel.pawchan.library.historyEntries
import com.solthariel.pawchan.library.rememberHistoryClear
import com.solthariel.pawchan.library.rememberListPicking
import com.solthariel.pawchan.library.rememberTextSearch
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.navigation.chrome.AppBottomDestination
import com.solthariel.pawchan.navigation.chrome.AppNavigationWorkspace
import com.solthariel.pawchan.settings.ThreadsTabsDialog
import kotlinx.coroutines.launch

internal data class ThreadsScreenInput(
    val pages: List<ThreadRowUi>,
    /** null — избранное ещё загружается. */
    val favorites: List<ThreadRowUi>?,
    val replies: List<ThreadRowUi>,
    /** Тред, из которого пришли, отмечен цветом в «Страницах». */
    val current: ThreadAddress?,
    val favoriteAddresses: Set<ThreadAddress>,
    val history: ThreadsHistoryInput = ThreadsHistoryInput(),
    val refreshing: Boolean = false,
)

/** Вкладка «История»: та же библиотека, что у экрана «История», и значки сайтов. */
internal data class ThreadsHistoryInput(
    val state: LibraryUiState = LibraryUiState.Loading,
    val sources: Map<SiteId, ThreadSourceUi> = emptyMap(),
)

internal data class ThreadsScreenActions(
    val open: (ThreadsSection, ThreadRowUi) -> Unit,
    val pages: ThreadsPageActions,
    val setFavorite: (ThreadRowUi, Boolean) -> Unit,
    val dismissReplies: (ThreadAddress) -> Unit,
    val copyLink: (ThreadAddress) -> Unit,
    val refresh: () -> Unit,
    val links: ThreadsLinkActions,
)

internal data class ThreadsPageActions(
    val close: (ThreadAddress) -> Unit,
    val closeAll: () -> Unit,
)

internal data class ThreadsLinkActions(
    val history: () -> Unit,
    val copies: () -> Unit,
    val downloads: () -> Unit = {},
    /** Тред с вкладки «История». */
    val historyThread: (ThreadAddress) -> Unit = {},
    /** История очищена из ⋮ — список перечитывается. */
    val historyCleared: () -> Unit = {},
    /** Убрать из истории треды, выбранные в режиме выделения. */
    val removeHistory: (Set<ThreadAddress>) -> Unit = {},
)

/**
 * «Треды»: вкладки «Страницы», «Избранное», «Ответы» и «История» переключаются кнопками и свайпом,
 * как форумы на «Досках». Порядок и видимые вкладки меняет «Отображение списков» в ⋮ и в «Настройки →
 * Треды и каталог → Треды»; сохранённые копии, загрузки и скрытые вкладки открываются из ⋮: скрытый список —
 * временной вкладкой ([rememberThreadsPages]), «История» — своим экраном.
 */
@Composable
internal fun ThreadsScreen(
    input: ThreadsScreenInput,
    actions: ThreadsScreenActions,
    bottomActions: AppBottomActions,
    onBack: () -> Unit,
    layout: NavigationLayout = NavigationLayout(),
    onLayoutChange: (NavigationLayout) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var displaySettings by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf<ThreadsMenuTarget?>(null) }
    val pages = rememberThreadsPages(layout)
    val tabs = pages.tabs
    val pager = pages.pager
    val scope = rememberCoroutineScope()
    val historyClear = rememberHistoryClear()
    val currentTab = tabs.getOrNull(pager.currentPage)
    val term = query.orEmpty().trim()
    var searchScope by rememberSaveable { mutableStateOf(ThreadSearchScope.ALL) }
    val textSearch = rememberTextSearch(term, searchScope)
    val shown = input.matching(term, textSearch)
    val picking = rememberThreadsPicking(shown, currentTab, term, textSearch)
    val list =
        ThreadsListContext(
            shown,
            actions,
            rememberThreadCounterWidth(listOf(input.pages, input.favorites.orEmpty(), input.replies)),
            query,
            picking.picker,
            textSearch,
        ) { menu = it }
    val toolbarActions =
        ThreadsToolbarActions(
            onBack,
            threadsMenuItems(layout).filterNot { it in tabs },
            if (currentTab == ThreadsHubItem.HISTORY && historyClear.available) historyClear::ask else null,
            pages.peek,
            { displaySettings = true },
            if (picking.visible.isNotEmpty()) picking.state::start else null,
            LocalThreadsPanel.current?.onFullScreen,
        )
    val screenContent: @Composable () -> Unit = {
        com.solthariel.pawchan.core.ui.FloatingTopChrome(toolbar = {
            ThreadsTopBar(picking, input, query, { query = it }, actions, toolbarActions)
            if (query != null) {
                ThreadsSearchScopeTabs(searchScope) { searchScope = it }
            } else {
                ThreadsTabs(tabs, pager.currentPage) { page -> scope.launch { pager.animateToTab(page) } }
            }
        }) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("threads-pager")) { page ->
                tabs.getOrNull(page)?.let { tab -> ThreadsTabPage(tab, list) }
            }
        }
    }
    ThreadsScreenFrame(LocalThreadsPanel.current, bottomActions, screenContent)
    menu?.let { target -> ThreadsRowMenu(target, input.favoriteAddresses, actions) { menu = null } }
    HistoryClearHost(historyClear, actions.links.historyCleared)
    SelectionDeleteHost(picking) { keys -> deleteSelected(currentTab, keys, shown, actions) }
    if (displaySettings) ThreadsTabsDialog(layout, onLayoutChange) { displaySettings = false }
}

@Composable
private fun ThreadsScreenFrame(
    panel: ThreadsPanel?,
    bottomActions: AppBottomActions,
    content: @Composable () -> Unit,
) {
    if (panel != null) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.solthariel.pawchan.core.ui.LocalFloatingTopEnabled provides false,
            com.solthariel.pawchan.core.ui.LocalTopOverlayInset provides 0.dp,
            com.solthariel.pawchan.core.ui.LocalBottomOverlayInset provides 0.dp,
            com.solthariel.pawchan.core.ui.LocalBottomOverlayStripLift provides 0.dp,
            content = content,
        )
    } else {
        AppNavigationWorkspace(actions = bottomActions, selected = AppBottomDestination.THREADS, floatingTop = true) {
            content()
        }
    }
}

internal data class ThreadsMenuTarget(
    val section: ThreadsSection,
    val row: ThreadRowUi,
)

internal class ThreadsListContext(
    val input: ThreadsScreenInput,
    val actions: ThreadsScreenActions,
    /** Общая ширина ячеек счётчика на всех вкладках. */
    val counterWidth: Dp,
    /** Строка поиска; null — поиск закрыт. */
    val query: String?,
    /** Режим выделения: null — строки открываются как обычно. */
    val picker: RowPicker<ThreadAddress>?,
    /** Режим поиска и треды, найденные по тексту загруженных постов: они остаются, даже если название чужое. */
    val textSearch: TextSearch,
    val onMenu: (ThreadsMenuTarget) -> Unit,
) {
    val searching: Boolean
        get() = query != null
}

/** Поиск оставляет треды с подходящим названием или текстом; «История» ищет сама: название, доска, номер, текст. */
private fun ThreadsScreenInput.matching(
    term: String,
    text: TextSearch,
): ThreadsScreenInput {
    fun ThreadRowUi.byTitle() = text.titles && title.contains(term, ignoreCase = true)

    fun ThreadRowUi.shows() = term.isEmpty() || byTitle() || address in text.hits

    fun List<ThreadRowUi>.filtered() = filter { it.shows() }
    return copy(pages = pages.filtered(), favorites = favorites?.filtered(), replies = replies.filtered())
}

/** Выделение на текущей вкладке; уход на другую вкладку его снимает. */
@Composable
private fun rememberThreadsPicking(
    shown: ThreadsScreenInput,
    tab: ThreadsHubItem?,
    term: String,
    text: TextSearch,
): ListPicking<ThreadAddress> {
    val addresses = remember(shown, tab, term, text) { shown.addresses(tab, term, text) }
    val picking = rememberListPicking(addresses)
    LaunchedEffect(tab) { picking.state.stop() }
    return picking
}

/** Адреса строк вкладки с учётом поиска: их считает «Выбрано» и выбирает «Выделить все». */
private fun ThreadsScreenInput.addresses(
    tab: ThreadsHubItem?,
    term: String,
    text: TextSearch,
): List<ThreadAddress> {
    val section = tab?.section()
    return when {
        section != null -> rows(section).orEmpty().map { it.address }
        tab == ThreadsHubItem.HISTORY -> historyEntries(history.state, term, text).orEmpty().map { it.address }
        else -> emptyList()
    }
}

/** «Удалить» в режиме выделения: действие зависит от текущей вкладки. */
internal fun deleteSelected(
    tab: ThreadsHubItem?,
    keys: Set<ThreadAddress>,
    shown: ThreadsScreenInput,
    actions: ThreadsScreenActions,
) {
    val favorites = shown.favorites.orEmpty().filter { it.address in keys }
    when (tab) {
        ThreadsHubItem.PAGES -> keys.forEach(actions.pages.close)
        ThreadsHubItem.FAVORITES -> favorites.forEach { actions.setFavorite(it, false) }
        ThreadsHubItem.REPLIES -> keys.forEach(actions.dismissReplies)
        ThreadsHubItem.HISTORY -> actions.links.removeHistory(keys)
        else -> Unit
    }
}

/** Переключатель вкладок: только названия, без чисел. */
@Composable
private fun ThreadsTabs(
    tabs: List<ThreadsHubItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val res = LocalResources.current

    Row(Modifier.padding(horizontal = THREADS_EDGE, vertical = 4.dp).testTag("threads-tabs")) {
        UiChoiceSegments(
            tabs.map { res.threadsHubLabel(it) },
            selected,
            true,
            wrapLabels = true,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun ThreadsTabPage(
    tab: ThreadsHubItem,
    list: ThreadsListContext,
) {
    val section = tab.section()
    if (section != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("threads-tab-${tab.id}"),
            contentPadding =
                PaddingValues(
                    top = com.solthariel.pawchan.core.ui.LocalTopOverlayInset.current,
                    bottom = com.solthariel.pawchan.core.ui.LocalBottomOverlayInset.current + 8.dp,
                ),
        ) {
            threadsSectionRows(section, list.input.rows(section), list)
        }
    } else {
        val term = list.query.orEmpty().trim()
        val history = list.input.history
        val text = list.textSearch
        val entries = remember(history.state, term, text) { historyEntries(history.state, term, text) }
        val rows = remember(list.actions) { list.actions.historyRows() }
        HistoryContent(history.state, entries, list.actions.links.historyThread, history.sources, list.picker, rows)
    }
}

private fun ThreadsScreenInput.rows(section: ThreadsSection): List<ThreadRowUi>? =
    when (section) {
        ThreadsSection.PAGES -> pages
        ThreadsSection.FAVORITES -> favorites
        ThreadsSection.REPLIES -> replies
    }

internal fun ThreadsSection.emptyText(): String =
    when (this) {
        ThreadsSection.PAGES -> "Открытых тредов нет"
        ThreadsSection.FAVORITES -> "В избранном пока пусто"
        ThreadsSection.REPLIES -> "Здесь появятся треды, где вы писали"
    }
