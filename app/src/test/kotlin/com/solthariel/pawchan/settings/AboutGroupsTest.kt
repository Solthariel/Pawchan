package com.solthariel.pawchan.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AboutGroupsTest {
    @Test fun groupsOrderAppThenStatisticsThenProjectThenDiagnosticsThenTechnicalDetails() {
        val groups = aboutGroups(SettingsEnvironment(cacheSize = null, onClearCache = {}))
        val titles = groups.map { it.title }
        assertEquals(listOf("Приложение", "Статистика", "Проект", "Диагностика", "Техническая информация"), titles)
        assertEquals(listOf("Версия", "Список изменений", "Проверить обновления"), groups[0].items.map { it.title })
        assertEquals(listOf("Статистика"), groups[1].items.map { it.title })
        assertEquals(listOf("Релизы на GitHub"), groups[2].items.map { it.title })
        assertEquals(listOf("Отчёты о сбоях", "Поделиться журналом"), groups[3].items.map { it.title })
        assertEquals(listOf("Версии компонентов", "Лицензии"), groups[4].items.map { it.title })
    }

    @Test fun updateRowIsOmittedWhenSelfUpdateIsDisabled() {
        val groups = aboutGroups(SettingsEnvironment(cacheSize = null, onClearCache = {}, updates = null))
        assertEquals(listOf("Версия", "Список изменений"), groups[0].items.map { it.title })
    }

    @Test fun statisticsRowOpensTheStatisticsScreen() {
        var opened = 0
        val groups = aboutGroups(SettingsEnvironment(cacheSize = null, onClearCache = {})) { opened++ }
        click((groups[1].items.single() as SettingsItem.Action).onClick)
        assertEquals(1, opened)
    }

    private fun click(action: (() -> Unit)?) {
        action?.invoke()
    }
}
