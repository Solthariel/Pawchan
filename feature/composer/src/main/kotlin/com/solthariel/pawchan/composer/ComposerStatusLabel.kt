package com.solthariel.pawchan.composer

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.feature.composer.R

@Composable
internal fun ComposerStatusLabel(
    label: String,
    failed: Boolean,
    modifier: Modifier = Modifier,
) {
    var details by remember(label) { mutableStateOf(false) }
    val text = modelLabel(label)
    Text(
        text = text,
        modifier = modifier.then(if (failed) Modifier.clickable { details = true } else Modifier),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    if (details && failed) {
        AppAlertDialog(
            onDismissRequest = { details = false },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = { details = false }) { Text(stringResource(R.string.board_dialog_close)) }
            },
        )
    }
}
