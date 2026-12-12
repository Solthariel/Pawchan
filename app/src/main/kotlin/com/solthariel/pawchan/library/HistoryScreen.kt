package com.solthariel.pawchan.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.PawchanFastScrollbar
import com.solthariel.pawchan.core.ui.PostSeparator
import com.solthariel.pawchan.core.ui.TransientNotice
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.navigation.chrome.AppBottomDestination
import com.solthariel.pawchan.navigation.chrome.AppNavigationWorkspace
import com.solthariel.pawchan.navigation.saveableKey
import com.solthariel.pawchan.threads.HISTORY_TITLE_START
import com.solthariel.pawchan.threads.THREADS_EDGE
import com.solthariel.pawchan.threads.ThreadRowLeading
import com.solthariel.pawchan.threads.ThreadSourceUi
import com.solthariel.pawchan.threads.ThreadsEmptyRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.solthariel.pawchan.R.string as L

/** История просмотренных тредов одной строкой, последние — сверху. */
@Composable
internal fun HistoryScreen(
    state: LibraryUiState,
    onBack: () -> Unit,
    onThreadClick: (ThreadAddress) -> Unit,
    bottomActions: AppBottomActions,
    history: HistoryActions = HistoryActions(),
    sources: Map<SiteId, ThreadSourceUi> = emptyMap(),
) {
    val res = LocalResources.current

    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var refreshNotice by remember { mutableStateOf<String?>(null) }
    val refreshFailures = (state as? LibraryUiState.Content)?.refreshFailures ?: 0
    LaunchedEffect(refreshFailures) {
        if (refreshFailures > 0) {
            refreshNotice = res.getString(L.ui_failed_to_update_history)
        }
    }
    val searchTerm = query.orEmpty().trim()
    val textSearch = rememberTextSearch(searchTerm, ThreadSearchScope.ALL)
    val entries = remember(state, searchTerm, textSearch) { historyEntries(state, searchTerm, textSearch) }
    val picking = rememberListPicking(remember(entries) { entries.orEmpty().map { it.address } })
    AppNavigationWorkspace(actions = bottomActions, selected = AppBottomDestination.THREADS, floatingTop = true) {
        com.solthariel.pawchan.core.ui.FloatingTopChrome(toolbar = {
            if (picking.state.active) {
                SelectionToolbar(picking)
            } else {
                LibraryToolbar(
                    LibraryToolbarState(res.getString(L.ui_history), entries?.size, query, false),
                    LibraryToolbarActions(
                        onBack = onBack,
                        onQuery = { query = it },
                        history = true,
                        onHistoryCleared = history.onCleared,
                        onSelect = if (picking.visible.isNotEmpty()) picking.state::start else null,
                    ),
                )
            }
        }) {
            HistoryContent(state, entries, onThreadClick, sources, picking.picker, history.rows)
        }
    }
    SelectionDeleteHost(picking, history.remove)
    TransientNotice(
        refreshNotice,
        eventKey = refreshFailures,
        onDismiss = { refreshNotice = null },
    )
}

/** Посещённые треды, последние сверху; null — история ещё загружается. */
internal fun historyEntries(
    state: LibraryUiState,
    query: String,
    text: TextSearch = TextSearch(),
): List<LibraryEntryUi>? =
    (state as? LibraryUiState.Content)
        ?.entries
        ?.filter { it.lastVisitedAtEpochMillis > 0 && it.shows(query, text) }
        ?.sortedByDescending { it.lastVisitedAtEpochMillis }

/** Список истории или заглушка; общий для экрана «История» и вкладки «Тредов». */
@Composable
internal fun HistoryContent(
    state: LibraryUiState,
    entries: List<LibraryEntryUi>?,
    onThreadClick: (ThreadAddress) -> Unit,
    sources: Map<SiteId, ThreadSourceUi>,
    picker: RowPicker<ThreadAddress>? = null,
    /** Действия меню долгого нажатия; null — меню нет. */
    rowActions: HistoryRowActions? = null,
) {
    val res = LocalResources.current

    when {
        state.historyFailed() -> {
            HistoryEmpty(res.getString(L.ui_error_loading_data))
        }

        entries == null -> {
            HistoryEmpty(res.getString(L.ui_loading))
        }

        entries.isEmpty() -> {
            HistoryEmpty(res.getString(L.ui_history_empty))
        }

        else -> {
            HistoryList(entries, onThreadClick, sources, picker, rowActions)
        }
    }
}

private fun LibraryUiState.historyFailed(): Boolean {
    val content = this as? LibraryUiState.Content
    val failedEmpty =
        content != null && content.refreshFailures > 0 && content.entries.none { it.lastVisitedAtEpochMillis > 0 }
    return this == LibraryUiState.Error || failedEmpty
}

/** Заглушка занимает всю вкладку и стоит под шапкой, как пустые «Страницы»: пейджер не уводит её в середину. */
@Composable
private fun HistoryEmpty(message: String) {
    Box(Modifier.fillMaxSize().padding(top = com.solthariel.pawchan.core.ui.LocalTopOverlayInset.current)) {
        ThreadsEmptyRow(message)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryList(
    entries: List<LibraryEntryUi>,
    onThreadClick: (ThreadAddress) -> Unit,
    sources: Map<SiteId, ThreadSourceUi>,
    picker: RowPicker<ThreadAddress>?,
    rowActions: HistoryRowActions?,
) {
    var menu by remember { mutableStateOf<LibraryEntryUi?>(null) }
    val list = rememberLazyListState()
    val format = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = com.solthariel.pawchan.core.ui.LocalTopOverlayInset.current,
                    bottom = com.solthariel.pawchan.core.ui.LocalBottomOverlayInset.current + 8.dp,
                ),
        ) {
            itemsIndexed(
                entries,
                key = { _, entry -> entry.address.saveableKey },
                contentType = { _, _ -> "history-row" },
            ) { index, entry ->
                val selected = picker?.let { entry.address in it.keys }
                val pick: (() -> Unit)? = picker?.let { chosen -> { chosen.toggle(entry.address) } }
                val open: () -> Unit = pick ?: { onThreadClick(entry.address) }
                val openMenu: (() -> Unit)? = pick ?: rowActions?.let { { menu = entry } }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(selectionRowColor(selected == true))
                        .combinedClickable(onClick = open, onLongClick = openMenu)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThreadRowLeading(
                        address = entry.address,
                        source =
                            sources[entry.address.board.site] ?: ThreadSourceUi(entry.address.board.site.value),
                        current = false,
                        pick = pick,
                    )
                    HistoryRowTexts(entry, format)
                    SelectionSlot(selected)
                }
                PostSeparator(index, entries.lastIndex, THREADS_EDGE, HISTORY_TITLE_START)
            }
        }
        PawchanFastScrollbar(state = list, modifier = Modifier.align(Alignment.CenterEnd))
    }
    menu?.let { entry -> rowActions?.let { HistoryRowMenu(entry, it) { menu = null } } }
}

/** Название треда и время последнего посещения. */
@Composable
private fun RowScope.HistoryRowTexts(
    entry: LibraryEntryUi,
    format: SimpleDateFormat,
) {
    val res = LocalResources.current

    Text(
        historyEntryTitle(entry, res),
        Modifier.weight(1f),
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        format.format(Date(entry.lastVisitedAtEpochMillis)),
        Modifier.padding(start = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun LibraryEntryUi.shows(
    query: String,
    text: TextSearch,
): Boolean = query.isEmpty() || (text.titles && matches(query)) || address in text.hits
