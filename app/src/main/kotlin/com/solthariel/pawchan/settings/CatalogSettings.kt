package com.solthariel.pawchan.settings

import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.domain.settings.AppSettings

/** Жесты каталога: боковой свайп, который переключает форум в каталоге и на «Досках». */
internal fun catalogSettingsGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup =
    SettingsGroup(
        "Каталог",
        listOf(
            SettingsItem.Toggle(
                "Смена форума свайпом",
                "В каталоге и на экране досок",
                app.behavior.client.reading.navigation.forumSwipe,
            ) { on ->
                update { current -> current.withNavigation { it.copy(forumSwipe = on) } }
            },
            SettingsItem.Custom("Настроить форумы") {
                val navigation = app.behavior.client.reading.navigation
                ForumsSettingRow(ForumLayout(navigation.layout.forums, navigation.layout.hiddenForums)) { chosen ->
                    update { current -> current.withForums(chosen) }
                }
            },
        ),
    )
