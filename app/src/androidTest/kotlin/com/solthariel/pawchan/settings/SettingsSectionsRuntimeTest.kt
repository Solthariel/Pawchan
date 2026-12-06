package com.solthariel.pawchan.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.solthariel.pawchan.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsSectionsRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun settingsLiveInTheSectionsTheirNamesPromise() {
        var content = emptyMap<SettingsSection, List<SettingsGroup>>()
        compose.setContent {
            MaterialTheme {
                content =
                    settingsContent(
                        SettingsUiState(app = AppSettings()),
                        SettingsActions({}, {}, {}),
                        SettingsEnvironment(null, {}),
                    )
            }
        }
        compose.waitForIdle()
        val names =
            content.mapValues { (_, groups) ->
                groups.flatMap { group -> listOf(group.title) + group.items.map { it.title } }
            }
        val network = names.getValue(SettingsSection.NETWORK)
        assertTrue(network.containsAll(listOf("Зеркало сайта", "Прокси")))
        assertFalse(names.getValue(SettingsSection.GENERAL).contains("Зеркало сайта"))
        assertTrue(names.getValue(SettingsSection.ABOUT).contains("Статистика"))
        assertFalse(names.getValue(SettingsSection.STORAGE).contains("Статистика"))
        val application = content.getValue(SettingsSection.ABOUT).first()
        assertEquals(listOf("Версия", "Список изменений", "Проверить обновления"), application.items.map { it.title })
        assertTrue(names.getValue(SettingsSection.THREADS).contains("Выводить скрытые посты"))
        assertFalse(names.getValue(SettingsSection.INTERFACE).contains("Выводить скрытые посты"))
        val gallery = content.getValue(SettingsSection.MEDIA).first { it.title == "Галерея и видео" }
        assertEquals(
            listOf("Анимация открытия изображений", "Видео без звука"),
            gallery.items.take(2).map { it.title },
        )
    }
}
