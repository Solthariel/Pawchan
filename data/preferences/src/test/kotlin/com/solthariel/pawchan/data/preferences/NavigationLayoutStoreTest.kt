package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.solthariel.pawchan.domain.settings.BottomBarButton
import com.solthariel.pawchan.domain.settings.KeyboardPreferences
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Новые настройки 0.1.53: порядок кнопок, разделы «Тредов» и клавиатура переживают сохранение. */
class NavigationLayoutStoreTest {
    @Test
    fun storeWithoutNewKeysKeepsTheOldLayoutAndOpensTheKeyboard() {
        val navigation = mutablePreferencesOf().readNavigation()
        assertEquals(BottomBarButton.entries, navigation.bottomBarOrder)
        assertEquals(ThreadsHubItem.entries, navigation.layout.threads)
        assertEquals(emptySet<ThreadsHubItem>(), navigation.layout.threadsInMenu)
        assertEquals(KeyboardPreferences(), navigation.keyboard)
    }

    @Test
    fun oldKeyboardSettingMigratesWithoutChangingAnyGroup() {
        val key = booleanPreferencesKey("navigation_auto_open_keyboard")
        for (legacy in listOf(false, true)) {
            val preferences = mutablePreferencesOf(key to legacy)
            val loaded = preferences.readNavigation()
            assertEquals(KeyboardPreferences(legacy, legacy, legacy), loaded.keyboard)
            preferences.writeNavigation(loaded)
            assertEquals(loaded, preferences.readNavigation())
        }
    }

    @Test
    fun oldBackupRestoresAllGroupsOverExistingSettings() {
        val target = mutablePreferencesOf()
        target.writeNavigation(NavigationPreferences(keyboard = KeyboardPreferences(true, false, true)))
        val legacy = validatePortablePreferences(mapOf("navigation_auto_open_keyboard" to "false"))
        writePortableValues(target, legacy)
        assertEquals(KeyboardPreferences(false, false, false), target.readNavigation().keyboard)
    }

    @Test
    fun portableBackupPreservesIndividualKeyboardGroups() {
        val target = mutablePreferencesOf()
        val chosen = KeyboardPreferences(false, true, false)
        target.writeNavigation(NavigationPreferences(keyboard = chosen))
        val backup = exportPortablePreferences(target)
        val restored = mutablePreferencesOf()
        copyPortableTo(restored, validatePortablePreferences(backup))
        assertEquals(chosen, restored.readNavigation().keyboard)
    }

    @Test
    fun chosenLayoutAndKeyboardRoundTrip() {
        val chosen =
            NavigationPreferences(
                layout =
                    NavigationLayout(
                        bottomBar = BottomBarButton.entries.reversed(),
                        threads = ThreadsHubItem.entries.reversed(),
                        threadsInMenu = setOf(ThreadsHubItem.HISTORY, ThreadsHubItem.PAGES),
                    ),
                keyboard = KeyboardPreferences(false, true, false),
            )
        val preferences = mutablePreferencesOf()
        preferences.writeNavigation(chosen)
        val loaded = preferences.readNavigation()
        assertEquals(BottomBarButton.entries.reversed(), loaded.bottomBarOrder)
        assertEquals(ThreadsHubItem.entries.reversed(), loaded.layout.threads)
        assertEquals(setOf(ThreadsHubItem.HISTORY, ThreadsHubItem.PAGES), loaded.layout.threadsInMenu)
        assertEquals(KeyboardPreferences(false, true, false), loaded.keyboard)
    }

    @Test
    fun forumSwipeIsOnForOldInstallsAndTheChoiceSurvivesSavingAndBackup() {
        assertEquals(true, mutablePreferencesOf().readNavigation().forumSwipe)
        val target = mutablePreferencesOf()
        target.writeNavigation(NavigationPreferences(forumSwipe = false))
        assertEquals(false, target.readNavigation().forumSwipe)
        val restored = mutablePreferencesOf()
        copyPortableTo(restored, validatePortablePreferences(exportPortablePreferences(target)))
        assertEquals(false, restored.readNavigation().forumSwipe)
    }
}
