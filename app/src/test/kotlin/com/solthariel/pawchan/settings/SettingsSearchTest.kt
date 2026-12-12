package com.solthariel.pawchan.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSearchTest {
    private val first = SettingsItem.Action("Папка загрузок", "Где лежат файлы")
    private val second = SettingsItem.Action("Очистить кэш", "Удалить файлы превью")
    private val media = SettingsGroup("Загрузки", listOf(first, second))
    private val other = SettingsGroup("Галерея", listOf(SettingsItem.Action("Файлы по датам", null)))
    private val sections = mapOf(SettingsSection.MEDIA to listOf(media, other))

    @Test fun aGroupTitleShowsTheWholeGroup() {
        val found = searchSettings("загрузки", sections)
        assertEquals(listOf("Загрузки"), found.map { it.title })
        assertEquals(2, found.single().items.size)
    }

    @Test fun aSectionTitleShowsAllItsGroups() {
        assertEquals(listOf("Загрузки", "Галерея"), searchSettings("медиа", sections).map { it.title })
    }

    @Test fun titleMatchesRankAboveSummaryMatchesUnderTheirGroupHeading() {
        val found = searchSettings("файл", sections)
        assertEquals(listOf("Галерея", "Загрузки"), found.map { it.title })
        assertEquals(listOf(first, second), found.last().items)
    }
}
