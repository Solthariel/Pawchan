package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.settings.AppBehavior
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AutomationPreferences
import com.solthariel.pawchan.domain.settings.BackgroundPreferences
import com.solthariel.pawchan.domain.settings.ClientPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundChecksPolicyTest {
    private fun settings(
        enabled: Boolean = true,
        favorites: Boolean = true,
        replies: Boolean = true,
        copies: Boolean = true,
    ) = AppSettings(
        behavior =
            AppBehavior(
                updateSavedCopies = copies,
                client =
                    ClientPreferences(
                        automation =
                            AutomationPreferences(
                                favorites = favorites,
                                replies = replies,
                                background = BackgroundPreferences(enabled = enabled),
                            ),
                    ),
            ),
    )

    @Test fun periodicWorkIsWantedByDefault() {
        assertTrue(backgroundChecksWanted(settings()))
    }

    @Test fun masterSwitchStopsThePeriodicWorkEvenWhenEveryCheckIsOn() {
        assertFalse(backgroundChecksWanted(settings(enabled = false)))
    }

    @Test fun periodicWorkIsNotKeptWhenThereIsNothingToCheck() {
        assertFalse(backgroundChecksWanted(settings(favorites = false, replies = false, copies = false)))
    }

    @Test fun anySingleCheckKeepsThePeriodicWork() {
        assertTrue(backgroundChecksWanted(settings(favorites = true, replies = false, copies = false)))
        assertTrue(backgroundChecksWanted(settings(favorites = false, replies = true, copies = false)))
        assertTrue(backgroundChecksWanted(settings(favorites = false, replies = false, copies = true)))
    }

    @Test fun openAppChecksAreSlowByDefaultAndFollowTheSetting() {
        assertEquals(5 * 60_000L, liveCheckDelayMillis(null))
        AutomationPreferences.LIVE_INTERVALS.forEach { minutes ->
            val automation = AutomationPreferences(background = BackgroundPreferences(liveMinutes = minutes))
            assertEquals(minutes * 60_000L, liveCheckDelayMillis(automation))
        }
    }

    @Test fun unknownOpenAppIntervalFallsBackInsteadOfPollingEveryFewSeconds() {
        listOf(0, 1, 15 * 60 * 1000).forEach { minutes ->
            val automation = AutomationPreferences(background = BackgroundPreferences(liveMinutes = minutes))
            assertEquals(5 * 60_000L, liveCheckDelayMillis(automation))
        }
        assertTrue(AutomationPreferences.LIVE_INTERVALS.all { it >= 5 })
    }
}
