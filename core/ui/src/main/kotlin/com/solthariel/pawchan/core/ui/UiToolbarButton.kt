package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun UiToolbarButton(
    kind: UiIconKind,
    description: String,
    rotationDegrees: Float = 0f,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    UiToolbarButtonFrame(description, enabled, onClick) {
        ToolbarButtonIcon(kind, enabled, active, rotationDegrees)
    }
}

/** For tight groups such as the search result arrows: the same icon and height, a narrower touch area. */
@Composable
fun UiCompactToolbarButton(
    kind: UiIconKind,
    description: String,
    rotationDegrees: Float = 0f,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    UiToolbarButtonFrame(description, enabled, onClick, APP_COMPACT_TOOLBAR_BUTTON_WIDTH) {
        ToolbarButtonIcon(kind, enabled, false, rotationDegrees)
    }
}

@Composable
private fun ToolbarButtonIcon(
    kind: UiIconKind,
    enabled: Boolean,
    active: Boolean,
    rotationDegrees: Float,
) {
    UiIcon(
        kind = kind,
        color =
            when {
                active -> MaterialTheme.colorScheme.primary
                enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.outline
            },
        modifier = Modifier.size(APP_TOOLBAR_ICON_SIZE).rotate(rotationDegrees),
    )
}

@Composable
internal fun UiToolbarButtonFrame(
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    width: Dp = APP_TOOLBAR_BUTTON_SIZE,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(width, APP_TOOLBAR_BUTTON_SIZE)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { content() }
}

val APP_TOOLBAR_BUTTON_SIZE = 48.dp
val APP_COMPACT_TOOLBAR_BUTTON_WIDTH = 40.dp
