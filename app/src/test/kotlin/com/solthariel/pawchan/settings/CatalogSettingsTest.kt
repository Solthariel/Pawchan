package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Смена форума свайпом» выключена по умолчанию и управляется переключателем. */
class CatalogSettingsTest {
    @Test fun forumSwipeIsOffByDefaultAndTheSwitchTurnsItOnAndBackOff() {
        var settings = AppSettings()
        val update: ((AppSettings) -> AppSettings) -> Unit = { transform -> settings = transform(settings) }
        assertFalse(swipeRow(settings, update).checked)
        swipeRow(settings, update).onChange(true)
        assertTrue(settings.behavior.client.reading.navigation.forumSwipe)
        assertTrue(swipeRow(settings, update).checked)
        swipeRow(settings, update).onChange(false)
        assertFalse(settings.behavior.client.reading.navigation.forumSwipe)
    }

    @Test fun theGroupHoldsTheSwipeSwitchAndTheForumsRow() {
        val items = catalogSettingsGroup(AppSettings()) {}.items
        assertEquals(2, items.size)
        assertTrue(items.first() is SettingsItem.Toggle)
        assertEquals("Настроить форумы", (items.last() as SettingsItem.Custom).title)
    }

    private fun swipeRow(
        settings: AppSettings,
        update: ((AppSettings) -> AppSettings) -> Unit,
    ): SettingsItem.Toggle {
        val items = catalogSettingsGroup(settings, update).items
        return items.filterIsInstance<SettingsItem.Toggle>().single()
    }
}
