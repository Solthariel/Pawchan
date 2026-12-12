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
        assertEquals(network, SettingsPage(SettingsSection.NETWORK, subpage = null))
        assertNotEquals(network, SettingsPage(SettingsSection.NETWORK, SettingsSubpage.PROXY))
        assertNotEquals(SettingsPage(null), network)
    }

    @Test fun rolloverThreadsIsAPageInsideTheThreadsSection() {
        assertEquals(SettingsSection.NETWORK, SettingsSubpage.PROXY.section)
        assertEquals(SettingsSection.THREADS, SettingsSubpage.ROLLOVER.section)
        val threads = SettingsPage(SettingsSection.THREADS)
        assertNotEquals(threads, SettingsPage(SettingsSection.THREADS, SettingsSubpage.ROLLOVER))
        assertNotEquals(
            SettingsPage(SettingsSection.THREADS, SettingsSubpage.ROLLOVER),
            SettingsPage(SettingsSection.NETWORK, SettingsSubpage.PROXY),
        )
    }
}

private const val SECTION_SUMMARY_LIMIT = 34
