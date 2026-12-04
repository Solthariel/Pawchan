package com.solthariel.pawchan.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSectionsTest {
    @Test fun everySummaryIsShortEnoughForOneLine() {
        SettingsSection.entries.forEach { section ->
            assertTrue(section.summary, section.summary.length <= SECTION_SUMMARY_LIMIT)
            assertTrue(section.summary, '\n' !in section.summary)
        }
    }

    @Test fun proxyIsAPageInsideTheNetworkSection() {
        val network = SettingsPage(SettingsSection.NETWORK)
        assertEquals(network, SettingsPage(SettingsSection.NETWORK, proxy = false))
        assertNotEquals(network, SettingsPage(SettingsSection.NETWORK, proxy = true))
        assertNotEquals(SettingsPage(null), network)
    }
}

private const val SECTION_SUMMARY_LIMIT = 34
