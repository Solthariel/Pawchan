package com.solthariel.pawchan.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

/**
 * Manual check, download and install remain distinct user actions. The label never changes while the button is
 * busy: dots (checking) or the percentage (downloading) appear in a side slot, and an empty slot of the same width on
 * the other side keeps the label centered, so it does not move.
 */
@Composable
public fun UpdateInlineControl(
    controller: UpdatePanelController,
    notice: @Composable (String?, Any) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val state by controller.model.state.collectAsState()
    var attempts by remember { mutableIntStateOf(0) }
    val label = stringResource(state.inlineLabel())
    val busy =
        when (val current = state) {
            UpdateUiState.Checking -> stringResource(R.string.update_checking)
            is UpdateUiState.Downloading -> stringResource(R.string.update_downloading, current.progress)
            else -> null
        }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        TextButton(
            onClick = {
                attempts++
                when (val current = state) {
                    is UpdateUiState.Available -> controller.model.download(current.release)
                    is UpdateUiState.Ready -> controller.model.install(context)
                    else -> controller.check()
                }
            },
            enabled = state !is UpdateUiState.Downloading && state != UpdateUiState.Checking,
            modifier = Modifier.fillMaxWidth().semantics { busy?.let { stateDescription = it } },
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(UPDATE_SIDE_SLOT))
                Text(label, Modifier.weight(1f), textAlign = TextAlign.Center)
                Box(
                    Modifier.width(UPDATE_SIDE_SLOT).clearAndSetSemantics { testTag = UPDATE_SIDE_TAG },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    state.sideProgress(locale)?.let { Text(it, maxLines = 1) }
                }
            }
        }
        if (state is UpdateUiState.Available) {
            Text(
                text = stringResource(R.string.update_direct_download_notice),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        val downloading = state as? UpdateUiState.Downloading
        if (downloading != null) {
            LinearProgressIndicator(
                progress = { (downloading.progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
    val message = state.noticeMessage()?.let { stringResource(it) }
    notice(message.takeIf { attempts > 0 }, state to attempts)
}

/** The action the button stands for; busy states keep the label of the action that is running. */
internal fun UpdateUiState.inlineLabel(): Int =
    when (this) {
        is UpdateUiState.Available, is UpdateUiState.Downloading -> R.string.update_download
        is UpdateUiState.Ready -> R.string.update_install
        else -> R.string.update_check
    }

/**
 * What stands beside the label while the button is busy: dots while checking, the percentage while downloading.
 * The percentage follows the interface language ([locale]), not the language of the JVM or the system.
 */
internal fun UpdateUiState.sideProgress(locale: Locale = Locale.getDefault()): String? =
    when (this) {
        UpdateUiState.Checking -> "…"
        is UpdateUiState.Downloading -> NumberFormat.getPercentInstance(locale).format(progress / PERCENT)
        else -> null
    }

internal const val UPDATE_SIDE_TAG = "update-side-slot"
internal val UPDATE_SIDE_SLOT = 56.dp
private const val PERCENT = 100.0

internal fun UpdateUiState.noticeMessage(): Int? =
    when (this) {
        UpdateUiState.UpToDate -> R.string.update_up_to_date
        is UpdateUiState.Error -> errorMessage(reason)
        is UpdateUiState.Ready -> if (permissionRequired) R.string.update_permission else null
        else -> null
    }

private fun errorMessage(reason: UpdateError): Int =
    if (reason == UpdateError.NOT_CONFIGURED) R.string.update_not_configured else R.string.update_error
