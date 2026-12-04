package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings

/** «Сеть»: домен, с которого приложение ходит на 2ch, и проверка зеркал. */
internal fun connectionGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> =
    listOf(
        SettingsGroup("Подключение", listOf(SettingsItem.Custom("Зеркало сайта") { MirrorSetting(app, update) })),
    )
