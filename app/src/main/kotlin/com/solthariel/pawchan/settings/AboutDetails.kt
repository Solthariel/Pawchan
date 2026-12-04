package com.solthariel.pawchan.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.solthariel.pawchan.BuildConfig
import com.solthariel.pawchan.core.ui.FullScreenModalWindow
import com.solthariel.pawchan.R.string as L

internal const val RELEASE_URL = "https://github.com/Solthariel/Pawchan/releases/latest"

@Composable
internal fun AboutLink(
    title: String,
    summary: String,
    url: String,
) {
    val uri = LocalUriHandler.current
    SettingsItemRow(SettingsItem.Action(title, summary, onClick = { uri.openUri(url) }))
}

/** Версия отдельной строкой: название слева, номер серым справа. */
@Composable
internal fun AboutVersionRow() {
    val res = LocalResources.current

    SettingsRow(res.getString(L.ui_version_be04), null, onClick = null) {
        Text(
            BuildConfig.VERSION_NAME,
            Modifier.testTag("about-version"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
internal fun AboutVersions() {
    val res = LocalResources.current

    var open by remember { mutableStateOf(false) }
    SettingsItemRow(
        SettingsItem.Action(res.getString(L.ui_component_versions), res.getString(L.ui_tools_and_core_libraries)) {
            open = true
        },
    )
    if (open) ComponentVersionsScreen { open = false }
}

/** Отдельный экран в стиле «Лицензий»: шапка с «Назад» и карточка строк «название — версия». */
@Composable
private fun ComponentVersionsScreen(close: () -> Unit) {
    val res = LocalResources.current

    FullScreenModalWindow(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
            SettingsPageToolbar(res.getString(L.ui_component_versions), close) {}
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                SettingsValueCard(componentVersionRows(BuildConfig.COMPONENT_VERSIONS))
            }
        }
    }
}

/** Строки сборки «название версия»: версия — всё после последнего пробела. */
internal fun componentVersionRows(text: String): List<Pair<String, String>> =
    text
        .lines()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .map { line ->
            val split = line.lastIndexOf(' ')
            if (split < 0) line to "" else line.substring(0, split) to line.substring(split + 1)
        }
