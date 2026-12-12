package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogProperties

/** Shared alert layout; no empty button strip in immediate-selection dialogs. */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    AlertLayout(onDismissRequest, properties, title, text, AppDialogButtons(confirmButton, dismissButton))
}

/**
 * The same alert with a neutral action (reset, defaults) at the left edge, level with the content, and the
 * confirmation at the right. Use [DialogNeutralButton] for the neutral action.
 */
@Composable
fun AppAlertDialogWithNeutral(
    onDismissRequest: () -> Unit,
    neutralButton: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    AlertLayout(onDismissRequest, properties, title, text, AppDialogButtons(confirmButton, neutral = neutralButton))
}

@Composable
private fun AlertLayout(
    onDismissRequest: () -> Unit,
    properties: DialogProperties,
    title: (@Composable () -> Unit)?,
    text: (@Composable () -> Unit)?,
    buttons: AppDialogButtons,
) {
    AppDialog(onDismissRequest, properties = properties) {
        Column(
            Modifier.padding(AppDialogStyle.contentPadding),
            verticalArrangement = Arrangement.spacedBy(UiSpacing.large),
        ) {
            title?.let { CenteredAlertTitle(it) }
            text?.let {
                Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, it)
                }
            }
            if (buttons.confirm != null || buttons.dismiss != null || buttons.neutral != null) {
                DialogActions(buttons.confirm, buttons.dismiss, buttons.neutral)
            }
        }
    }
}

/** Заголовок любого окна стоит по центру: и в одну строку, и в несколько. */
@Composable
private fun CenteredAlertTitle(title: @Composable () -> Unit) {
    val style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ProvideTextStyle(style, title) }
}

private class AppDialogButtons(
    val confirm: (@Composable () -> Unit)? = null,
    val dismiss: (@Composable () -> Unit)? = null,
    val neutral: (@Composable () -> Unit)? = null,
)
