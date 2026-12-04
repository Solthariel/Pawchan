package com.solthariel.pawchan.threads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.PostSeparator
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.library.selectionRowColor
import com.solthariel.pawchan.navigation.saveableKey
import com.solthariel.pawchan.R.string as L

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
                PostSeparator(index, rows.lastIndex)
            }
        }
    }
}

/** Строка вкладки: в режиме выделения нажатие выбирает её, а справа вместо крестика стоит галочка. */
@Composable
private fun ThreadsSectionRow(
    section: ThreadsSection,
    row: ThreadRowUi,
    list: ThreadsListContext,
) {
    val res = LocalResources.current

    val picker = list.picker
    val selected = picker != null && row.address in picker.keys
    val pick: (() -> Unit)? = picker?.let { chosen -> { chosen.toggle(row.address) } }
    val trailing =
        if (pick == null) {
            threadRowCloseAction(section, row, list.actions)
        } else {
            ThreadRowCloseAction(res.getString(L.ui_clear_selection), UiIconKind.CHECK, pick).takeIf { selected }
        }
    Box(Modifier.background(selectionRowColor(selected))) {
        ThreadRow(
            row = row,
            current = section == ThreadsSection.PAGES && row.address == list.input.current,
            onClick = pick ?: { list.actions.open(section, row) },
            onLongClick = pick ?: { list.onMenu(ThreadsMenuTarget(section, row)) },
            closeAction = trailing,
            counterWidth = list.counterWidth,
        )
    }
}
