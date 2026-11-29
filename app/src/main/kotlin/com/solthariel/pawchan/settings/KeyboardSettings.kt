package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.CompactSwitch
import com.solthariel.pawchan.core.ui.UiForwardIndicator
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.KeyboardPreferences
import com.solthariel.pawchan.R.string as L

@Composable
internal fun keyboardSettingsGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup {
    val res = LocalResources.current
    val value = app.behavior.client.reading.navigation.keyboard
    return SettingsGroup(
        res.getString(L.ui_keyboard_group),
        listOf(
            SettingsItem.Custom(res.getString(L.ui_auto_open_keyboard)) {
                KeyboardSettingsRow(value) { chosen -> update { it.withKeyboardPreferences(chosen) } }
            },
        ),
    )
}

@Composable
private fun KeyboardSettingsRow(
    value: KeyboardPreferences,
    onConfirm: (KeyboardPreferences) -> Unit,
) {
    val res = LocalResources.current
    var open by rememberSaveable { mutableStateOf(false) }
    val selected =
        listOfNotNull(
            res.getString(L.ui_keyboard_search).takeIf { value.search },
            res.getString(L.ui_keyboard_board).takeIf { value.board },
            res.getString(L.ui_keyboard_composer).takeIf { value.composer },
        ).joinToString(" · ").ifEmpty { res.getString(L.ui_disabled) }
    SettingsRow(res.getString(L.ui_auto_open_keyboard), selected, onClick = { open = true }) { UiForwardIndicator() }
    if (open) KeyboardSettingsDialog(value, onConfirm) { open = false }
}

@Composable
internal fun KeyboardSettingsDialog(
    value: KeyboardPreferences,
    onConfirm: (KeyboardPreferences) -> Unit,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    var draft by remember(value) { mutableStateOf(value) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(res.getString(L.ui_auto_open_keyboard)) },
        text = {
            Column {
                KeyboardToggle(res.getString(L.ui_keyboard_search), draft.search) { draft = draft.copy(search = it) }
                KeyboardToggle(res.getString(L.ui_keyboard_board), draft.board) { draft = draft.copy(board = it) }
                KeyboardToggle(res.getString(L.ui_keyboard_composer), draft.composer) {
                    draft = draft.copy(composer = it)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(res.getString(L.ui_cancel)) } },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(draft)
                onDismiss()
            }) { Text(res.getString(L.ui_done)) }
        },
    )
}

@Composable
private fun KeyboardToggle(
    label: String,
    checked: Boolean,
    change: (Boolean) -> Unit,
) {
    SettingsRow(label, null, onClick = { change(!checked) }, toggleState = checked) {
        CompactSwitch(checked = checked, onCheckedChange = change)
    }
}

internal fun AppSettings.withKeyboardPreferences(value: KeyboardPreferences): AppSettings =
    withNavigation { navigation ->
        navigation.copy(keyboard = value)
    }
