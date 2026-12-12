package com.solthariel.pawchan.autoattach

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.AppAlertDialogWithNeutral
import com.solthariel.pawchan.core.ui.DialogNeutralButton
import com.solthariel.pawchan.core.ui.DialogSwitchRow
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.settings.CenteredDialogTitle
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

/**
 * Одно окно паков для настроек ([address] null) и для доски из меню треда: тумблер по паку, изменение сразу.
 * У доски под заголовком видно, чей набор действует («Как в настройках» или «Свой набор доски»); нажатие на пак
 * заводит свой набор, «По умолчанию» слева от «Готово» возвращает доску к набору из настроек.
 * С [MANY_PACKS] паков над списком появляются поиск и «Выбрать все» / «Снять все»; длинный список прокручивается.
 */
@Composable
internal fun AutoAttachPacksDialog(
    service: AutoAttachService,
    address: ThreadAddress?,
    onClose: () -> Unit,
) {
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val state by service.state.collectAsStateWithLifecycle()
    // Окно сразу строится по списку из памяти, без пустого кадра и без смены вида при 20+ паках; обновление в фоне.
    val names by service.knownPacks.collectAsStateWithLifecycle()
    LaunchedEffect(service) { service.folderNames() }
    var query by rememberSaveable { mutableStateOf("") }
    val all = names.orEmpty()
    val many = all.size >= MANY_PACKS
    val visible = if (many) packsMatching(all, query) else all
    val chosen = state.chosenPacks(address)
    val edit: ((Set<String>) -> Set<String>) -> Unit = { transform ->
        scope.launch { service.change { it.withChosenPacks(address, transform(it.chosenPacks(address))) } }
    }
    val title = res.getString(if (address == null) L.ui_auto_attach_packs else L.ui_auto_attach_board_folder_title)
    val own = address?.let { state.boards[boardKey(it)] }
    val modeLabel = if (own == null) L.ui_auto_attach_use_default else L.ui_auto_attach_board_own
    val mode = address?.let { res.getString(modeLabel) }
    val body: @Composable () -> Unit = {
        Column {
            if (many) {
                val clear = allChosen(visible, chosen)
                PackTools(query, { query = it }, clear, visible.isNotEmpty()) { edit { it.withAll(visible, !clear) } }
            }
            if (names?.isEmpty() == true) EmptyPacks(res.getString(L.ui_auto_attach_empty, AUTO_FOLDER_NAME))
            visible.forEach { name -> DialogSwitchRow(name, name in chosen, { _ -> edit { it.toggled(name) } }) }
        }
    }
    val done: @Composable () -> Unit = { TextButton(onClick = onClose) { Text(res.getString(L.ui_done)) } }
    val heading: @Composable () -> Unit = { PacksTitle(title, mode) }
    if (address != null) {
        val reset = { scope.launch { service.change { it.withBoardPacks(address, null) } } }
        AppAlertDialogWithNeutral(
            onDismissRequest = onClose,
            neutralButton = {
                DialogNeutralButton({ reset() }, Modifier.testTag(PACKS_RESET_TAG), enabled = own != null) {
                    Text(res.getString(L.ui_auto_attach_reset_default))
                }
            },
            confirmButton = done,
            title = heading,
            text = body,
        )
    } else {
        AppAlertDialog(onDismissRequest = onClose, confirmButton = done, title = heading, text = body)
    }
}

/** Заголовок по центру; у доски под ним строка, чей набор сейчас действует. */
@Composable
private fun PacksTitle(
    title: String,
    mode: String?,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CenteredDialogTitle(title)
        mode?.let {
            Text(
                it,
                Modifier.fillMaxWidth().padding(top = 4.dp).testTag(PACKS_MODE_TAG),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Поиск и «Выбрать все» / «Снять все» в одном ряду над списком: кнопка трогает только найденные паки. */
@Composable
private fun PackTools(
    query: String,
    change: (String) -> Unit,
    clear: Boolean,
    enabled: Boolean,
    toggleAll: () -> Unit,
) {
    val res = LocalResources.current
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            query,
            change,
            Modifier.weight(1f),
            singleLine = true,
            label = { Text(res.getString(L.ui_auto_attach_find)) },
        )
        TextButton(onClick = toggleAll, Modifier.testTag(PACKS_ALL_TAG), enabled = enabled) {
            Text(res.getString(if (clear) L.ui_auto_attach_clear_all else L.ui_auto_attach_select_all))
        }
    }
}

@Composable
private fun EmptyPacks(text: String) {
    Text(text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
}

internal const val PACKS_RESET_TAG = "auto-attach-packs-reset"
internal const val PACKS_MODE_TAG = "auto-attach-packs-mode"
internal const val PACKS_ALL_TAG = "auto-attach-packs-all"
