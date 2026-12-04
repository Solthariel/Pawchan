package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier

/**
 * Заголовок панели и строка поиска сменяют друг друга сразу, без анимации появления.
 * У каждого состояния своё поддерево: поле поиска и его фокус не переходят к заголовку.
 */
@Composable
fun UiToolbarSearchHost(
    searchVisible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
) {
    Box(modifier, propagateMinConstraints = true) {
        key(searchVisible) { content(searchVisible) }
    }
}
