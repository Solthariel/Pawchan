package com.solthariel.pawchan.threads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.solthariel.pawchan.core.ui.PostSeparator
import com.solthariel.pawchan.library.selectionRowColor
import com.solthariel.pawchan.navigation.saveableKey

/** Строки вкладки целиком: без лимита и «Развернуть остальные»; между строками линия, как между постами. */
internal fun LazyListScope.threadsSectionRows(
    section: ThreadsSection,
    rows: List<ThreadRowUi>?,
    list: ThreadsListContext,
) {
    when {
        rows == null -> {
            item(key = "loading-${section.name}") { ThreadsEmptyRow("Загрузка…") }
        }

        rows.isEmpty() -> {
            item(key = "empty-${section.name}") {
                ThreadsEmptyRow(if (list.searching) "Совпадений нет" else section.emptyText())
            }
        }

        else -> {
            itemsIndexed(
                rows,
                key = { _, row -> "${section.name}-${row.address.saveableKey}" },
                contentType = { _, _ -> "threads-row" },
            ) { index, row ->
                ThreadsSectionRow(section, row, list)
                PostSeparator(index, rows.lastIndex, THREADS_EDGE, THREADS_TITLE_START)
            }
        }
    }
}

/** Строка вкладки: в режиме выделения нажатие выбирает её, а справа у выбранной строки стоит галочка. */
@Composable
private fun ThreadsSectionRow(
    section: ThreadsSection,
    row: ThreadRowUi,
    list: ThreadsListContext,
) {
    val picker = list.picker
    val selected = picker != null && row.address in picker.keys
    val pick: (() -> Unit)? = picker?.let { chosen -> { chosen.toggle(row.address) } }
    Box(Modifier.background(selectionRowColor(selected))) {
        ThreadRow(
            row = row,
            current = section == ThreadsSection.PAGES && row.address == list.input.current,
            onClick = pick ?: { list.actions.open(section, row) },
            onLongClick = pick ?: { list.onMenu(ThreadsMenuTarget(section, row)) },
            mode = ThreadRowMode(selecting = pick != null, selected = selected),
            counterWidth = list.counterWidth,
        )
    }
}
