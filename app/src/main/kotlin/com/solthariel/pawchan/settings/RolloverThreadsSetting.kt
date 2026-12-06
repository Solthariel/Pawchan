package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.R
import com.solthariel.pawchan.core.ui.AppAlertDialog
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.library.ThreadLibraryEntry
import com.solthariel.pawchan.domain.library.rolloverKey
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.workspace.LocalWorkspace

@Composable
internal fun RolloverThreadsSetting(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    val res = LocalResources.current
    val library = LocalWorkspace.current?.library
    val reading = app.behavior.client.reading
    var open by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<ThreadLibraryEntry>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(open, library, reading.rolloverThreads) {
        if (open && library != null) {
            when (val result = library.loadFavorites()) {
                is DomainOutcome.Success -> {
                    entries = result.value
                    failed = false
                }

                is DomainOutcome.Failure -> {
                    entries = emptyList()
                    failed = true
                }
            }
        }
    }
    SettingsRow(res.getString(R.string.ui_rollover_threads), null, onClick = { open = true })
    if (open) {
        AppAlertDialog(
            onDismissRequest = { open = false },
            title = { Text(res.getString(R.string.ui_rollover_threads)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val selected = entries.filter { it.address.rolloverKey() in reading.rolloverThreads }
                    Text(
                        res.getString(R.string.ui_rollover_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    when {
                        failed -> RolloverMessage(res.getString(R.string.ui_rollover_load_error))
                        selected.isEmpty() -> RolloverMessage(res.getString(R.string.ui_rollover_no_threads))
                        else -> RolloverThreadList(selected, reading, update)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(res.getString(R.string.ui_done)) } },
        )
    }
}

@Composable
private fun RolloverThreadRow(
    entry: ThreadLibraryEntry,
    reading: com.solthariel.pawchan.domain.settings.ReadingPreferences,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    val key = entry.address.rolloverKey()
    val label =
        entry.subject?.takeIf { it.isNotBlank() }
            ?: "/${entry.address.board.board.value}/ #${entry.address.thread.value}"
    val enabled = key !in reading.disabledRolloverThreads
    SettingsItemRow(
        SettingsItem.Toggle(
            label,
            "/${entry.address.board.board.value}/ #${entry.address.thread.value}",
            enabled,
        ) { on ->
            update { current ->
                current.withClient { client ->
                    val previous = client.reading
                    client.copy(
                        reading =
                            previous.copy(
                                disabledRolloverThreads =
                                    if (on) {
                                        previous.disabledRolloverThreads - key
                                    } else {
                                        previous.disabledRolloverThreads +
                                            key
                                    },
                            ),
                    )
                }
            }
        },
    )
}

@Composable
private fun RolloverMessage(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UiIcon(UiIconKind.INFINITY, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RolloverThreadList(
    entries: List<ThreadLibraryEntry>,
    reading: com.solthariel.pawchan.domain.settings.ReadingPreferences,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                RolloverThreadRow(entry, reading, update)
            }
        }
    }
}
