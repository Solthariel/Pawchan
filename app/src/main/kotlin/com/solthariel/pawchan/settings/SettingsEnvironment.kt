package com.solthariel.pawchan.settings

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AutomationPreferences
import com.solthariel.pawchan.R.string as L

/** Что экран знает помимо сохранённых настроек: кэш и панель обновлений. */
internal data class SettingsEnvironment(
    val cacheSize: String?,
    val onClearCache: () -> Unit,
    val updates: (@Composable () -> Unit)? = {},
    val changelog: @Composable () -> Unit = { ChangelogSettings() },
    val openProxy: () -> Unit = {},
)

/**
 * Разделы по смыслу: «Интерфейс» — как выглядит приложение, «Треды и каталог» — что показано в постах и как
 * они обновляются, «Сеть» — зеркало сайта и прокси, статистика лежит в «О программе».
 */
@Composable
internal fun settingsContent(
    state: SettingsUiState,
    actions: SettingsActions,
    environment: SettingsEnvironment,
): Map<SettingsSection, List<SettingsGroup>> {
    val res = LocalResources.current

    val update = actions.onUpdate
    return linkedMapOf(
        SettingsSection.GENERAL to readingGroups(state.app, update) + securityGroup(res),
        SettingsSection.INTERFACE to interfaceGroups(state, actions, update),
        SettingsSection.THREADS to
            threadDisplayGroups(state.app, update) +
            automationGroups(state.app, update) +
            threadGroups(state.app, update),
        SettingsSection.MEDIA to mediaBehaviorGroups(state.app, update) + downloadGroups(state.app, update),
        SettingsSection.POSTING to postingGroups(state.app, update) + listOfNotNull(autoAttachGroup(state.app, update)),
        SettingsSection.AUTOHIDE to listOf(autohideGroup(res)),
        SettingsSection.NETWORK to connectionGroups(state.app, update) + proxyGroup(res, environment.openProxy),
        SettingsSection.STORAGE to storageGroups(state.app, update, environment) + backupGroup(res),
        SettingsSection.ABOUT to aboutGroups(environment, actions.onStatistics),
    ).mapValues { (_, groups) -> groups.localized(res) }
}

private fun securityGroup(res: Resources): SettingsGroup =
    SettingsGroup(
        res.getString(L.ui_security),
        listOf(
            SettingsItem.Custom(res.getString(L.ui_app_lock)) {
                com.solthariel.pawchan.security
                    .AppLockSettings()
            },
        ),
    )

private fun autohideGroup(res: Resources): SettingsGroup =
    SettingsGroup(
        res.getString(L.ui_rules),
        listOf(
            SettingsItem.Action(
                res.getString(L.ui_auto_hide_rules),
                res.getString(L.ui_phrases_and_fragments_in_order),
            ),
        ),
    )

/** Строка раздела «Сеть» и результата поиска: открывает экран прокси. */
private fun proxyGroup(
    res: Resources,
    openProxy: () -> Unit,
): SettingsGroup =
    SettingsGroup(
        res.getString(L.ui_proxy),
        listOf(
            SettingsItem.Action(
                res.getString(L.ui_proxy),
                res.getString(L.ui_proxy_for_forums_vocaroo_and),
                onClick = openProxy,
            ),
        ),
    )

private fun backupGroup(res: Resources): SettingsGroup =
    SettingsGroup(
        res.getString(L.ui_backups),
        listOf(SettingsItem.Custom(res.getString(L.ui_data_backup)) { ClientBackupSettings() }),
    )

@Composable
private fun interfaceGroups(
    state: SettingsUiState,
    actions: SettingsActions,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> {
    val app = state.app
    return listOf(
        interfaceLanguageGroup(),
        themeSettingsGroup(state, actions),
        typographySettingsGroup(app, update),
        bottomNavigationSettingsGroup(app, update),
        bottomBarOrderGroup(app, update),
        keyboardSettingsGroup(app, update),
    )
}

/** Вид постов и списков: что скрыто, шапка поста, вкладки «Тредов» и жесты каталога. */
@Composable
private fun threadDisplayGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> {
    val res = LocalResources.current

    return listOf(
        displaySettingsGroup(app, update),
        SettingsGroup(
            res.getString(L.ui_post_header),
            listOf(
                SettingsItem.Toggle(
                    res.getString(L.ui_post_badges),
                    res.getString(L.ui_op_sage_sticky_closed),
                    app.postMarkers,
                ) { on ->
                    update { it.copy(postMarkers = on) }
                },
                SettingsItem.Toggle(res.getString(L.ui_show_anonymous), null, app.showDefaultName) { on ->
                    update { it.copy(showDefaultName = on) }
                },
            ),
        ),
        threadsTabsGroup(app, update),
        catalogSettingsGroup(app, update),
    )
}

private fun threadGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> =
    listOf(
        SettingsGroup(
            "Обновление",
            listOf(
                SettingsItem.Toggle(
                    "Обновлять сохранённые копии",
                    "В фоне и при открытом приложении",
                    app.behavior.updateSavedCopies,
                ) { on ->
                    update { it.copy(behavior = it.behavior.copy(updateSavedCopies = on)) }
                },
                copiesIntervalChoice(app, update),
            ),
        ),
    )

/** Копии можно обновлять реже ответов: они для архива и тратят трафик, а ответы нужны сразу. */
private fun copiesIntervalChoice(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsItem {
    val intervals = AutomationPreferences.COPIES_INTERVALS
    val current = app.behavior.client.automation.background.copiesMinutes
    return SettingsItem.Choice(
        "Как часто обновлять копии",
        listOf("С каждой проверкой", "Раз в час", "Раз в 6 часов", "Раз в сутки"),
        intervals.indexOf(current).coerceAtLeast(0),
    ) { index ->
        update { settings ->
            settings.withClient { client ->
                val background = client.automation.background.copy(copiesMinutes = intervals[index])
                client.copy(automation = client.automation.copy(background = background))
            }
        }
    }
}

internal fun aboutGroups(
    environment: SettingsEnvironment,
    onStatistics: () -> Unit = {},
): List<SettingsGroup> =
    listOf(
        SettingsGroup(
            "Приложение",
            buildList {
                add(SettingsItem.Custom("Версия") { AboutVersionRow() })
                add(SettingsItem.Custom("Список изменений", environment.changelog))
                environment.updates?.let { add(SettingsItem.Custom("Проверить обновления", it)) }
            },
        ),
        SettingsGroup("Статистика", listOf(SettingsItem.Action("Статистика", null, onClick = onStatistics))),
        SettingsGroup(
            "Проект",
            listOf(
                SettingsItem.Custom("Релизы на GitHub") {
                    AboutLink("Релизы на GitHub", "Последний релиз", RELEASE_URL)
                },
            ),
        ),
        diagnosticsGroup(),
        SettingsGroup(
            "Техническая информация",
            listOf(
                SettingsItem.Custom("Версии компонентов") { AboutVersions() },
                SettingsItem.Custom("Лицензии") { AboutLicenses() },
            ),
        ),
    )
