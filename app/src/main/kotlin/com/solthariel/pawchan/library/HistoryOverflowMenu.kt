package com.solthariel.pawchan.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.catalog.CatalogIconButton
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.ModalDropdownMenu
import com.solthariel.pawchan.core.ui.TransientNotice
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.library.HistoryCleanup
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.workspace.LocalWorkspace
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

@Composable
internal fun HistoryOverflowMenu(
    onCleared: () -> Unit,
    onSelect: (() -> Unit)? = null,
) {
    val res = LocalResources.current

    val clear = rememberHistoryClear()
    var open by remember { mutableStateOf(false) }
    Box {
        CatalogIconButton(UiIconKind.MORE, res.getString(L.ui_history_menu), onClick = { open = true })
        ModalDropdownMenu(open, onDismissRequest = { open = false }) {
            ActionMenuItem(res.getString(L.ui_select), {
                open = false
                onSelect?.invoke()
            }, enabled = onSelect != null, icon = UiIconKind.SELECT_ALL)
            ActionMenuItem(res.getString(L.ui_clear_history), {
                open = false
                clear.ask()
            }, enabled = clear.available, icon = UiIconKind.DELETE)
        }
    }
    HistoryClearHost(clear, onCleared)
}

/** Очистка истории просмотров: подтверждение, ход и итог. Её делят меню «Истории» и ⋮ «Тредов». */
internal class HistoryClear(
    private val cleanup: HistoryCleanup?,
) {
    var confirm by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    val available: Boolean
        get() = cleanup != null && !busy

    fun ask() {
        confirm = true
    }

    fun dismiss() {
        confirm = false
    }

    /** true — история очищена. */
    suspend fun run(): Boolean {
        confirm = false
        busy = true
        val cleared = cleanup?.clearVisitHistory() is DomainOutcome.Success
        busy = false
        return cleared
    }
}

@Composable
internal fun rememberHistoryClear(): HistoryClear {
    val cleanup = LocalWorkspace.current?.library as? HistoryCleanup
    return remember(cleanup) { HistoryClear(cleanup) }
}

/** Диалог подтверждения и плашка с итогом; [onCleared] — после успешной очистки. */
@Composable
internal fun HistoryClearHost(
    clear: HistoryClear,
    onCleared: () -> Unit,
) {
    val res = LocalResources.current

    val scope = rememberCoroutineScope()
    if (clear.confirm) {
        AppAlertDialog(
            onDismissRequest = clear::dismiss,
            title = { Text(res.getString(L.ui_clear_browsing_history)) },
            text = { Text(res.getString(L.ui_favorites_open_pages_drafts_and)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val cleared = clear.run()
                        if (cleared) onCleared()
                        clear.message =
                            res.getString(if (cleared) L.ui_history_cleared else L.ui_failed_to_clear_history)
                    }
                }) { Text(res.getString(L.ui_clear)) }
            },
            dismissButton = { TextButton(onClick = clear::dismiss) { Text(res.getString(L.ui_cancel)) } },
        )
    }
    TransientNotice(clear.message, onDismiss = { clear.message = null })
}
