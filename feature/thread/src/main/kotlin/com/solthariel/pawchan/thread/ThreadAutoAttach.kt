package com.solthariel.pawchan.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.library.followsRollovers
import com.solthariel.pawchan.feature.thread.R.string as L

/** Автоперекат и автоприкрепление: пункты, которые есть не у каждой доски и не в каждой сборке. */
@Composable
internal fun ThreadExtraMenuItems(
    tools: ThreadToolsState,
    content: ThreadUiState.Content?,
    actions: ThreadActions?,
) {
    val rollover = actions?.rollover
    if (rollover != null && showsRolloverItem(content?.address?.board?.followsRollovers() == true, rollover)) {
        ThreadRolloverMenuItem(rollover, tools)
    }
    LocalThreadAutoAttach.current?.let { ThreadAutoAttachItems(it, tools) }
}

@Composable
private fun ThreadAutoAttachItems(
    action: ThreadAutoAttachAction,
    tools: ThreadToolsState,
) {
    val res = LocalResources.current

    if (action.available) {
        val enabledWhenOpened = remember { action.enabled }
        val title = if (enabledWhenOpened) L.ui_disable_auto_attach else L.ui_enable_auto_attach
        ThreadMenuItem(res.getString(title), icon = UiIconKind.IMAGE) {
            tools.closeMenuAtOnce()
            action.toggle()
        }
        // Паки доски нужны только там, где автоприкрепление включено; состояние берётся на момент открытия меню,
        // чтобы пункт не исчезал и не появлялся, пока меню закрывается после переключения.
        if (enabledWhenOpened) {
            ThreadMenuItem(res.getString(L.ui_auto_attach_board_folder), icon = UiIconKind.STORAGE) {
                tools.closeMenu()
                action.chooseFolder()
            }
        }
    } else {
        ThreadMenuItem(res.getString(L.ui_auto_attach_needs_downloads), icon = UiIconKind.IMAGE) {
            tools.closeMenu()
            action.chooseDownloads()
        }
    }
}
