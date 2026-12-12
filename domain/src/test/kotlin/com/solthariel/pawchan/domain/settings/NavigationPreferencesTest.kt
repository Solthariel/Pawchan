package com.solthariel.pawchan.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationPreferencesTest {
    @Test fun defaultsKeepTheBarsAndTheStorageLimit() {
        val value = NavigationPreferences()
        assertEquals(listOf(20, 0), listOf(value.bottomBarTransparencyPercent, value.topBarTransparencyPercent))
        assertEquals(5000, StoragePreferences.DEFAULT_MB)
    }

    @Test fun invalidTransparencyIsClampedIndependently() {
        assertEquals(NavigationPreferences(0, 100), NavigationPreferences(-2, 140).normalized())
        assertEquals(NavigationPreferences(37, 61), NavigationPreferences(37, 61).normalized())
    }

    @Test fun mirrorsAcceptOnlyDomainNamesNotUrlsOrPaths() {
        listOf("2ch.su", "2ch.org", "2ch.life", "board.example.org").forEach { assertTrue(validMirrorHost(it)) }
        listOf("https://2ch.su", "2ch.su/path", "localhost", "x..org", "-x.org", "X.org", "x.org:443")
            .forEach { assertFalse(it, validMirrorHost(it)) }
    }

    @Test
    fun swipeAndPreviewDefaultsAndExplicitChoicesSurviveNormalization() {
        assertFalse(NavigationPreferences().forumSwipe)
        assertEquals(KeyboardPreferences(false, false, false), NavigationPreferences().keyboard)
        assertTrue(NavigationPreferences().threadPreviews)
        for (choice in listOf(false, true)) {
            val navigation = NavigationPreferences(forumSwipe = choice, threadPreviews = choice).normalized()
            assertEquals(choice, navigation.forumSwipe)
            assertEquals(choice, navigation.threadPreviews)
        }
    }

    @Test fun forumOrderDropsBlanksAndRepeatsAndHiddenForumsDropBlanks() {
        val order = listOf("4chan", "", "dvach", "4chan")
        val layout = NavigationLayout(forums = order, hiddenForums = setOf("", "dvach"))
        val normalized = NavigationPreferences(layout = layout).normalized().layout
        assertEquals(listOf("4chan", "dvach"), normalized.forums)
        assertEquals(setOf("dvach"), normalized.hiddenForums)
        assertEquals(emptyList<String>(), NavigationPreferences().layout.forums)
    }
}
