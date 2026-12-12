package com.solthariel.pawchan.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.catalog.CatalogIconButton
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_BUTTON_SIZE
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_HORIZONTAL_INSET
import com.solthariel.pawchan.core.ui.APP_TOP_BAR_HEIGHT
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.R.string as L

/** Режим выделения списка; [visible] — ключи строк, которые сейчас показаны. */
@Composable
internal fun <K> rememberListPicking(visible: List<K>): ListPicking<K> {
    val state = remember { ListSelectionState<K>() }
    return ListPicking(state, visible)
}

/** Верхняя панель режима выделения: назад, «Выбрано: N», «Выделить все» и «Удалить». */
@Composable
internal fun SelectionToolbar(picking: ListPicking<*>) {
    val res = LocalResources.current

    val count = picking.picked.size
    BackHandler(onBack = picking.state::stop)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = APP_TOP_BAR_HEIGHT)
            .padding(horizontal = APP_TOOLBAR_HORIZONTAL_INSET)
            .testTag("selection-toolbar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatalogIconButton(UiIconKind.BACK, res.getString(L.ui_clear_selection), onClick = picking.state::stop)
        Text(
            res.getString(L.ui_selected, count),
            Modifier.weight(1f).padding(start = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        CatalogIconButton(UiIconKind.SELECT_ALL, res.getString(L.ui_select_all), onClick = picking::selectAll)
        CatalogIconButton(
            UiIconKind.DELETE,
            res.getString(L.ui_delete),
            enabled = count > 0,
            onClick = picking.state::askDelete,
        )
    }
}

/** Вопрос перед удалением выбранных строк; после согласия режим выделения закрывается. */
@Composable
internal fun <K> SelectionDeleteHost(
    picking: ListPicking<K>,
    onDelete: (Set<K>) -> Unit,
) {
    val res = LocalResources.current

    if (!picking.state.confirming) return
    val picked = picking.picked
    AppAlertDialog(
        onDismissRequest = picking.state::dismissDelete,
        title = { Text(res.getString(L.ui_delete_selected)) },
        text = { Text(res.getString(L.ui_selected, picked.size)) },
        confirmButton = {
            TextButton(onClick = {
                picking.state.stop()
                onDelete(picked)
            }) { Text(res.getString(L.ui_delete)) }
        },
        dismissButton = { TextButton(onClick = picking.state::dismissDelete) { Text(res.getString(L.ui_cancel)) } },
    )
}

/** Фон строки в режиме выделения: выбранная подсвечена. */
@Composable
internal fun selectionRowColor(selected: Boolean): Color =
    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ROW_ALPHA) else Color.Transparent

/** Галочка выбранной строки; у невыбранной её нет. */
@Composable
internal fun SelectionMark(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    if (selected) UiIcon(UiIconKind.CHECK, MaterialTheme.colorScheme.primary, modifier.size(SELECTION_MARK_SIZE))
}

/**
 * Колонка под галочку в конце строки, одна на все списки с выбором: стоит, пока идёт выбор (`selected` не
 * `null`), и у выбранной, и у невыбранной строки, поэтому текст и счётчики не прыгают при выборе, а галочка
 * везде на одном месте, как на вкладке «Страницы» (48 dp, значок по центру).
 */
@Composable
internal fun SelectionSlot(
    selected: Boolean?,
    modifier: Modifier = Modifier,
) {
    if (selected == null) return
    Box(modifier.size(APP_TOOLBAR_BUTTON_SIZE), contentAlignment = Alignment.Center) { SelectionMark(selected) }
}

private const val SELECTED_ROW_ALPHA = 0.12f
private val SELECTION_MARK_SIZE = 24.dp
