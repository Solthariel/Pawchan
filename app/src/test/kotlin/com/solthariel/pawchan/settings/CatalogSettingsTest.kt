package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Смена форума свайпом» включена по умолчанию и выключается одним переключателем. */
class CatalogSettingsTest {
    @Test fun forumSwipeIsOnByDefaultAndTheSwitchTurnsItOffAndBackOn() {
        var settings = AppSettings()
        val update: ((AppSettings) -> AppSettings) -> Unit = { transform -> settings = transform(settings) }
        assertTrue(swipeRow(settings, update).checked)
        swipeRow(settings, update).onChange(false)
        assertFalse(settings.behavior.client.reading.navigation.forumSwipe)
        assertFalse(swipeRow(settings, update).checked)
        swipeRow(settings, update).onChange(true)
        assertTrue(settings.behavior.client.reading.navigation.forumSwipe)
    }

    private fun swipeRow(
        settings: AppSettings,
        update: ((AppSettings) -> AppSettings) -> Unit,
    ): SettingsItem.Toggle = catalogSettingsGroup(settings, update).items.single() as SettingsItem.Toggle
}
