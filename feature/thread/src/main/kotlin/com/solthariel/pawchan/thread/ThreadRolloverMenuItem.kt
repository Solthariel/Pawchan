package com.solthariel.pawchan.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.feature.thread.R.string as L

/**
 * «Включить/Выключить автоперекат». Меню после нажатия пропадает сразу, без затухания: настройка обновляется
 * через несколько кадров, и в уходящем меню текст менялся бы на глазах, а само меню сжималось бы до другой ширины.
 * Подпись при этом всё равно берётся в момент открытия меню; при следующем открытии она уже новая.
 */
@Composable
internal fun ThreadRolloverMenuItem(
    rollover: ThreadRolloverAction,
    tools: ThreadToolsState,
) {
    val res = LocalResources.current

    val enabledWhenOpened = remember { rollover.enabled }
    ThreadMenuItem(res.getString(rolloverMenuTitle(enabledWhenOpened)), icon = UiIconKind.INFINITY) {
        tools.closeMenuAtOnce()
        rollover.toggle()
    }
}

internal fun rolloverMenuTitle(enabled: Boolean): Int = if (enabled) L.ui_disable_rollover else L.ui_enable_rollover
