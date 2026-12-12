package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.InterfaceScaleControl
import com.solthariel.pawchan.domain.settings.AppSettings

/** Content visibility first; the text size control stays below the switches. */
internal fun displaySettingsGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup =
    SettingsGroup(
        "Отображение",
        listOf(
            SettingsItem.Toggle(
                "Скрывать стикеры",
                "Текст постов остаётся",
                app.hideStickers,
            ) { on -> update { it.copy(hideStickers = on) } },
            SettingsItem.Toggle(
                "Скрывать ответы @monkey",
                "Вопрос автора остаётся",
                app.hideMonkeyReplies,
            ) { on -> update { it.copy(hideMonkeyReplies = on) } },
            SettingsItem.Toggle(
                "Скрывать посты с sage",
                "Ответы с пометкой sage, кроме OP",
                app.behavior.hideSagePosts,
            ) { on ->
                update { app ->
                    app.copy(behavior = app.behavior.copy(autohide = app.behavior.autohide.copy(hideSagePosts = on)))
                }
            },
            SettingsItem.Toggle(
                "Выводить скрытые треды",
                "Свёрнутые карточки в каталоге",
                app.behavior.showHiddenThreads,
            ) { on -> update { it.copy(behavior = it.behavior.copy(showHiddenThreads = on)) } },
            SettingsItem.Toggle(
                "Выводить скрытые посты",
                "Свёрнутые карточки в треде",
                app.behavior.showHiddenPosts,
            ) { on -> update { it.copy(behavior = it.behavior.copy(showHiddenPosts = on)) } },
            SettingsItem.Scale(
                "Размер текста",
                app.textSize,
                AppSettings.MIN_TEXT_SIZE..AppSettings.MAX_TEXT_SIZE,
                "sp",
                preview = true,
            ) { size -> update { it.copy(textSize = size) } },
            SettingsItem.Custom("Масштаб интерфейса") {
                val padding = Modifier.padding(horizontal = SETTINGS_ROW_EDGE, vertical = 12.dp)
                InterfaceScaleControl(padding, preview = true)
            },
        ),
    )
