package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Text button for the neutral action at the left of a dialog ("Сбросить", "По умолчанию"): its text starts exactly
 * at the left edge of the dialog content, level with the title and the rows, not 12 dp inside it.
 */
@Composable
fun DialogNeutralButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = NEUTRAL_BUTTON_PADDING,
        content = content,
    )
}

private val NEUTRAL_BUTTON_PADDING = PaddingValues(start = 0.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
