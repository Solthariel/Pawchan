package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.AppAlertDialogWithNeutral
import com.solthariel.pawchan.core.ui.DialogNeutralButton
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.threads.threadsHubLabel
import com.solthariel.pawchan.threads.threadsTabs
import com.solthariel.pawchan.R.string as L

/** «Интерфейс → Треды → Отображение списков»: какие вкладки видны и в каком порядке. */
@Composable
internal fun threadsTabsGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup {
    val res = LocalResources.current
    val layout =
        app.behavior.client.reading.navigation
            .normalized()
            .layout
    return SettingsGroup(
        res.getString(L.ui_threads),
        listOf(
            SettingsItem.Toggle(
                res.getString(L.ui_thread_previews),
                res.getString(L.ui_thread_previews_description),
                app.behavior.client.reading.navigation.threadPreviews,
            ) { enabled -> update { it.withNavigation { navigation -> navigation.copy(threadPreviews = enabled) } } },
            SettingsItem.Toggle(
                res.getString(L.ui_threads_panel),
                res.getString(L.ui_threads_panel_description),
                app.behavior.client.reading.navigation.threadsPanel,
            ) { enabled -> update { it.withNavigation { navigation -> navigation.copy(threadsPanel = enabled) } } },
            SettingsItem.Custom(res.getString(L.ui_list_display)) {
                ThreadsTabsRow(layout) { chosen -> update { it.withThreadsTabs(chosen) } }
            },
        ),
    )
}

@Composable
private fun ThreadsTabsRow(
    layout: NavigationLayout,
    onChange: (NavigationLayout) -> Unit,
) {
    val res = LocalResources.current
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsRow(
        res.getString(L.ui_list_display),
        threadsTabs(layout).joinToString(" · ") { res.threadsHubLabel(it) },
        onClick = { open = true },
    )
    if (open) ThreadsTabsDialog(layout, onChange) { open = false }
}

/** ↑↓ меняют порядок вкладок, глаз прячет вкладку; последнюю видимую спрятать нельзя. */
@Composable
internal fun ThreadsTabsDialog(
    layout: NavigationLayout,
    onConfirm: (NavigationLayout) -> Unit,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    var draft by remember(layout) { mutableStateOf(layout.normalized()) }
    AppAlertDialogWithNeutral(
        onDismissRequest = onDismiss,
        title = { Text(res.getString(L.ui_list_display)) },
        text = { ThreadsTabsOrder(draft) { draft = it } },
        neutralButton = {
            DialogNeutralButton({ draft = NavigationLayout(draft.bottomBar) }) { Text(res.getString(L.ui_reset)) }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(draft)
                onDismiss()
            }) { Text(res.getString(L.ui_done)) }
        },
    )
}

@Composable
private fun ThreadsTabsOrder(
    layout: NavigationLayout,
    onChange: (NavigationLayout) -> Unit,
) {
    val res = LocalResources.current
    val order = layout.threads.filter { it.tab }
    val visible = threadsTabs(layout)
    Column(Modifier.testTag("threads-tabs-order")) {
        order.forEachIndexed { index, item ->
            val title = res.threadsHubLabel(item)
            val shown = item in visible
            ReorderRow(
                title,
                index,
                order.size,
                { delta -> onChange(layout.withTabOrder(order.moved(index, delta))) },
                trailing = {
                    TabVisibility(title, shown, enabled = !shown || visible.size > 1) { show ->
                        val hidden = if (show) layout.threadsInMenu - item else layout.threadsInMenu + item
                        onChange(layout.copy(threadsInMenu = hidden))
                    }
                },
            )
        }
    }
}

@Composable
internal fun TabVisibility(
    title: String,
    shown: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val description = LocalResources.current.getString(L.ui_show_on_screen_named, title)
    IconToggleButton(
        checked = shown,
        onCheckedChange = onChange,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        UiIcon(
            if (shown) UiIconKind.SHOW else UiIconKind.HIDE,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Modifier.size(24.dp),
        )
    }
}

private fun NavigationLayout.withTabOrder(tabs: List<ThreadsHubItem>): NavigationLayout =
    copy(threads = tabs + threads.filterNot { it.tab })

/** Сохраняет только вкладки «Тредов»; нижняя панель и остальная навигация не трогаются. */
internal fun AppSettings.withThreadsTabs(chosen: NavigationLayout): AppSettings =
    withNavigation { navigation ->
        navigation.copy(layout = navigation.layout.copy(threads = chosen.threads, threadsInMenu = chosen.threadsInMenu))
    }
