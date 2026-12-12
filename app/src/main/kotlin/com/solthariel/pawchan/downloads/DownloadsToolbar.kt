package com.solthariel.pawchan.downloads

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.catalog.CatalogIconButton
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.ModalDropdownMenu
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.library.LibraryToolbar
import com.solthariel.pawchan.library.LibraryToolbarActions
import com.solthariel.pawchan.library.LibraryToolbarState
import com.solthariel.pawchan.library.ListPicking
import com.solthariel.pawchan.library.SelectionToolbar
import com.solthariel.pawchan.R.string as L

/** Панель «Загрузок»: в режиме выделения её сменяет «Выбрано: N». */
@Composable
internal fun DownloadsToolbar(
    state: LibraryToolbarState,
    actions: LibraryToolbarActions,
    picking: ListPicking<String>,
    canClear: Boolean,
    onClear: () -> Unit,
) {
    if (picking.state.active) {
        SelectionToolbar(picking)
    } else {
        val select = if (picking.visible.isNotEmpty()) picking.state::start else null
        LibraryToolbar(state, actions.copy(extraMenu = { DownloadsMenu(canClear, onClear, select) }))
    }
}

@Composable
private fun DownloadsMenu(
    canClear: Boolean,
    onClear: () -> Unit,
    onSelect: (() -> Unit)?,
) {
    val res = LocalResources.current

    var open by remember { mutableStateOf(false) }
    Box {
        CatalogIconButton(UiIconKind.MORE, res.getString(L.ui_menu)) { open = true }
        ModalDropdownMenu(open, { open = false }) {
            ActionMenuItem(res.getString(L.ui_select), {
                open = false
                onSelect?.invoke()
            }, enabled = onSelect != null, icon = UiIconKind.SELECT_ALL)
            ActionMenuItem(res.getString(L.ui_clear_history), {
                open = false
                onClear()
            }, enabled = canClear, icon = UiIconKind.DELETE)
        }
    }
}
