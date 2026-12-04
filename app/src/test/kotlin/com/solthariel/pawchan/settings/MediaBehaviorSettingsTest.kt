package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.VideoCompletion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** «После окончания видео» — переключатель без окна выбора: выключен — «Остановить», включён — «Повторить». */
class MediaBehaviorSettingsTest {
    @Test fun completionIsASwitchThatNamesTheCurrentAction() {
        val stopped = completionRow(AppSettings()) {}
        assertFalse(stopped.checked)
        assertEquals("Остановить", stopped.summary)
    }

    @Test fun theSwitchTurnsRepeatOnAndBackOff() {
        var settings = AppSettings()
        val update: ((AppSettings) -> AppSettings) -> Unit = { transform -> settings = transform(settings) }
        completionRow(settings, update).onChange(true)
        assertEquals(VideoCompletion.REPEAT, settings.behavior.client.media.completion)
        val repeating = completionRow(settings, update)
        assertTrue(repeating.checked)
        assertEquals("Повторить", repeating.summary)
        repeating.onChange(false)
        assertEquals(VideoCompletion.STOP, settings.behavior.client.media.completion)
    }

    @Test fun autostartOnOpenHasItsOwnSwitchBesideAutostartOnFlip() {
        var settings = AppSettings()
        val update: ((AppSettings) -> AppSettings) -> Unit = { transform -> settings = transform(settings) }
        val opened = row(settings, update, "Автозапуск при открытии")
        assertTrue(opened.checked)
        opened.onChange(false)
        assertFalse(settings.behavior.client.media.playOnOpen)
        assertTrue(settings.behavior.client.media.playAfterScroll)
        assertFalse(row(settings, update, "Автозапуск при открытии").checked)
        assertTrue(row(settings, update, "Автозапуск при перелистывании").checked)
    }

    private fun completionRow(
        settings: AppSettings,
        update: ((AppSettings) -> AppSettings) -> Unit,
    ): SettingsItem.Toggle = row(settings, update, "После окончания видео")

    private fun row(
        settings: AppSettings,
        update: ((AppSettings) -> AppSettings) -> Unit,
        title: String,
    ): SettingsItem.Toggle {
        val items = mediaBehaviorGroups(settings, update).flatMap { it.items }
        return items.first { it.title == title } as SettingsItem.Toggle
    }
}
