package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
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

    private fun swipeRow(
        settings: AppSettings,
        update: ((AppSettings) -> AppSettings) -> Unit,
    ): SettingsItem.Toggle = catalogSettingsGroup(settings, update).items.single() as SettingsItem.Toggle
}
