package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemovedRowLimitsMigrationTest {
    @Test fun storedLimitsAreRemovedOnceAndOtherSettingsStay() =
        runBlocking {
            val top = intPreferencesKey("navigation_top_bar_transparency_percent")
            val old =
                mutablePreferencesOf(
                    intPreferencesKey("navigation_pages_limit") to 7,
                    intPreferencesKey("navigation_favorites_limit") to 9,
                    intPreferencesKey("navigation_replies_limit") to 3,
                    top to 40,
                )
            assertTrue(RemovedRowLimitsMigration.shouldMigrate(old))
            val migrated = RemovedRowLimitsMigration.migrate(old)
            assertFalse(RemovedRowLimitsMigration.shouldMigrate(migrated))
            assertEquals(setOf(top), migrated.asMap().keys)
            assertEquals(40, migrated.readNavigation().topBarTransparencyPercent)
        }

    @Test fun storeWithoutOldLimitsIsLeftAlone() =
        runBlocking {
            val top = intPreferencesKey("navigation_top_bar_transparency_percent")
            assertFalse(RemovedRowLimitsMigration.shouldMigrate(mutablePreferencesOf(top to 40)))
        }
}
