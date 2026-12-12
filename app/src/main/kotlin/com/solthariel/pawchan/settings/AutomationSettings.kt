package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.domain.settings.AutomationPreferences
import com.solthariel.pawchan.domain.settings.BackgroundPreferences
import com.solthariel.pawchan.domain.settings.ReadingPreferences

internal fun automationGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> {
    val value = app.behavior.client.automation
    val change: ((AutomationPreferences) -> AutomationPreferences) -> Unit = { transform ->
        update { current -> current.withClient { it.copy(automation = transform(it.automation)) } }
    }
    val follows = app.behavior.client.reading.followRollovers
    return listOf(
        liveCheckGroup(value, change),
        backgroundGroup(value, change),
        SettingsGroup(
            "Автоперекат",
            listOf(
                rolloverToggle(app, update),
                SettingsItem.Toggle(
                    "Оставлять старый тред в избранном",
                    if (follows) null else "Сначала включите следование за перекатами",
                    app.behavior.client.reading.keepOldRolloverFavorite,
                    enabled = follows,
                ) { on ->
                    update { current ->
                        current.withClient { it.copy(reading = it.reading.copy(keepOldRolloverFavorite = on)) }
                    }
                },
                SettingsItem.Custom("Треды с автоперекатом") { RolloverThreadsRow(app) },
            ),
        ),
        deadTabsGroup(app, update),
    )
}

private fun deadTabsGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup {
    val levels = AutoCloseTabs.entries
    val labels = listOf("Не закрывать", "Удалённые", "Удалённые и архивные", "Удалённые, архивные и закрытые")
    return SettingsGroup(
        "Мёртвые вкладки",
        listOf(
            SettingsItem.Choice(
                "Закрывать вкладки мёртвых тредов",
                labels,
                app.behavior.client.reading.resume.autoCloseTabs.ordinal,
            ) { index ->
                update { current ->
                    current.withClient { it.copy(reading = it.reading.withAutoClose(levels[index])) }
                }
            },
        ),
    )
}

private fun backgroundGroup(
    value: AutomationPreferences,
    change: ((AutomationPreferences) -> AutomationPreferences) -> Unit,
): SettingsGroup {
    val minutes = AutomationPreferences.BACKGROUND_INTERVALS
    val background = value.background
    val changeBackground: ((BackgroundPreferences) -> BackgroundPreferences) -> Unit = { transform ->
        change { it.copy(background = transform(it.background)) }
    }
    return SettingsGroup(
        "Фоновая проверка",
        listOf(
            SettingsItem.Toggle(
                "Проверять в фоне",
                "Даже когда приложение закрыто",
                background.enabled,
            ) { on ->
                changeBackground { it.copy(enabled = on) }
            },
            SettingsItem.Choice(
                "Интервал проверки",
                minutes.map { "$it минут" },
                minutes.indexOf(background.minutes),
            ) { index ->
                changeBackground { it.copy(minutes = minutes[index]) }
            },
            SettingsItem.Toggle(
                "Только по Wi-Fi",
                "Без мобильного интернета",
                background.wifiOnly,
            ) { on ->
                changeBackground { it.copy(wifiOnly = on) }
            },
            SettingsItem.Toggle(
                "Обновлять избранное",
                "Включая отслеживаемые треды",
                value.favorites,
            ) { on ->
                change { it.copy(favorites = on) }
            },
            SettingsItem.Toggle(
                "Искать ответы на мои посты",
                null,
                value.replies,
            ) { on ->
                change { it.copy(replies = on) }
            },
            SettingsItem.Custom("Показывать уведомление об ответе") { NotificationSettings(value, change) },
        ),
    )
}

/** Пока приложение открыто: открытый тред обновляется сам, ответы и сохранённые копии проверяются не чаще интервала. */
private fun liveCheckGroup(
    value: AutomationPreferences,
    change: ((AutomationPreferences) -> AutomationPreferences) -> Unit,
): SettingsGroup {
    val minutes = AutomationPreferences.LIVE_INTERVALS
    val seconds = AutomationPreferences.OPEN_INTERVALS
    return SettingsGroup(
        "Приложение открыто",
        listOf(
            SettingsItem.Toggle(
                "Обновлять открытый тред",
                null,
                value.openThread,
            ) { on ->
                change { it.copy(openThread = on) }
            },
            SettingsItem.Choice(
                "Интервал обновления",
                seconds.map { "$it секунд" },
                seconds.indexOf(value.openIntervalSeconds),
            ) { index ->
                change { it.copy(openIntervalSeconds = seconds[index]) }
            },
            SettingsItem.Choice(
                "Проверять ответы и копии",
                minutes.map { "$it минут" },
                minutes.indexOf(value.background.liveMinutes),
            ) { index ->
                change { it.copy(background = it.background.copy(liveMinutes = minutes[index])) }
            },
        ),
    )
}

/** Автоперекат избранного; это настройка чтения, но стоит рядом с обновлением избранного. */
private fun rolloverToggle(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsItem =
    SettingsItem.Toggle(
        "Следовать за перекатами",
        "Только выбранные треды из избранного",
        app.behavior.client.reading.followRollovers,
    ) { on ->
        update { current -> current.withClient { it.copy(reading = it.reading.copy(followRollovers = on)) } }
    }

private fun ReadingPreferences.withAutoClose(level: AutoCloseTabs) = copy(resume = resume.copy(autoCloseTabs = level))
