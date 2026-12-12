package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.solthariel.pawchan.core.ui.FloatingTopChrome
import com.solthariel.pawchan.core.ui.LocalBottomOverlayInset
import com.solthariel.pawchan.core.ui.LocalTopOverlayInset
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.library.ThreadLibraryEntry
import com.solthariel.pawchan.domain.library.rolloverKey
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.ReadingPreferences
import com.solthariel.pawchan.workspace.LocalWorkspace

/** Строка в «Треды и каталог → Автоперекат»: сколько тредов включено, нажатие открывает страницу. */
@Composable
internal fun RolloverThreadsRow(app: AppSettings) {
    val res = LocalResources.current
    val open = LocalOpenSettingsSubpage.current
    val reading = app.behavior.client.reading
    val enabled = reading.rolloverThreads.count { it !in reading.disabledRolloverThreads }
    SettingsRow(
        res.getString(R.string.ui_rollover_threads),
        res.getString(R.string.ui_rollover_count, enabled),
        onClick = { open(SettingsSubpage.ROLLOVER) },
    )
}

/** Страница «Треды с автоперекатом»: описание сверху, дальше строки с переключателями в обычной рамке настроек. */
@Composable
internal fun RolloverThreadsPage(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val res = LocalResources.current
    val library = LocalWorkspace.current?.library
    val reading = app.behavior.client.reading
    var entries by remember { mutableStateOf<List<ThreadLibraryEntry>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(library, reading.rolloverThreads) {
        when (val result = library?.loadFavorites()) {
            is DomainOutcome.Success -> {
                entries = result.value
                failed = false
            }

            is DomainOutcome.Failure -> {
                entries = emptyList()
                failed = true
            }

            null -> {
                entries = emptyList()
            }
        }
    }
    FloatingTopChrome(toolbar = {
        SettingsPageToolbar(res.getString(R.string.ui_rollover_threads), onBack) {}
    }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalTopOverlayInset.current, bottom = LocalBottomOverlayInset.current + 8.dp),
        ) {
            Text(
                res.getString(R.string.ui_rollover_hint),
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            val selected = entries.filter { it.address.rolloverKey() in reading.rolloverThreads }
            when {
                failed -> RolloverMessage(res.getString(R.string.ui_rollover_load_error))
                selected.isEmpty() -> RolloverMessage(res.getString(R.string.ui_rollover_no_threads))
                else -> RolloverThreadList(selected, reading, update)
            }
        }
    }
}

@Composable
private fun RolloverThreadRow(
    entry: ThreadLibraryEntry,
    reading: ReadingPreferences,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    val key = entry.address.rolloverKey()
    val where = "/${entry.address.board.board.value}/ #${entry.address.thread.value}"
    val label = entry.subject?.takeIf { it.isNotBlank() } ?: where
    SettingsItemRow(
        SettingsItem.Toggle(label, where, key !in reading.disabledRolloverThreads) { on ->
            update { current ->
                current.withClient { client ->
                    val disabled = client.reading.disabledRolloverThreads
                    val next = if (on) disabled - key else disabled + key
                    client.copy(reading = client.reading.copy(disabledRolloverThreads = next))
                }
            }
        },
    )
}

@Composable
private fun RolloverMessage(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
    reading: ReadingPreferences,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsGroupFrame {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            RolloverThreadRow(entry, reading, update)
        }
    }
}
