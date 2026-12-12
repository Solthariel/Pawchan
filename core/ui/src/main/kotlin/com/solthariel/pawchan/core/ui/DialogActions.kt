package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Neutral action stays left (DialogNeutralButton); cancel precedes confirmation at the right, wrapping if needed.
 * The text of the right-hand buttons ends exactly at the right edge of the dialog content, as the neutral one
 * starts at its left edge: a text button keeps 12 dp of its own padding, which the group steps out of.
 */
@Composable
fun DialogActions(
    confirm: (@Composable () -> Unit)?,
    dismiss: (@Composable () -> Unit)? = null,
    neutral: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().testTag("dialog-actions"), verticalAlignment = Alignment.CenterVertically) {
        neutral?.invoke()
        FlowRow(
            Modifier.weight(1f).offset(x = TEXT_BUTTON_INSET),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            dismiss?.invoke()
            confirm?.invoke()
        }
    }
}

/** Own horizontal padding of a Material text button: the text sits this far inside the button. */
private val TEXT_BUTTON_INSET = 12.dp
