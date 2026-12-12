"""Смена форума боковым свайпом выключена по умолчанию; явный выбор (включён или выключен) сохраняется."""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def text(relative):
    return (ROOT / relative).read_text(encoding='utf-8')


class ForumSwipeDefaultTest(unittest.TestCase):
    def test_the_default_is_off_and_the_store_reads_it_for_a_missing_key(self):
        preferences = text('domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/NavigationPreferences.kt')
        self.assertIn('const val DEFAULT_FORUM_SWIPE = false', preferences)
        store = text('data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/'
                     'NavigationPreferencesStore.kt')
        self.assertIn('forumSwipe = this[FORUM_SWIPE] ?: NavigationPreferences.DEFAULT_FORUM_SWIPE', store)

    def test_the_gesture_follows_the_setting_and_the_default(self):
        gesture = text('app/src/main/kotlin/com/solthariel/pawchan/boards/ForumSwipeGesture.kt')
        self.assertIn('staticCompositionLocalOf { NavigationPreferences.DEFAULT_FORUM_SWIPE }', gesture)
        self.assertIn('val action = if (LocalForumSwipe.current) onSwipe else null', gesture)

    def test_the_gesture_is_wired_into_the_boards_and_the_catalog(self):
        self.assertIn('forumSwipeGesture(navigation.onForumSwipe)',
                      text('app/src/main/kotlin/com/solthariel/pawchan/boards/BoardsScreen.kt'))
        self.assertIn('forumSwipeGesture(onBoardSwipe)',
                      text('app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogScreen.kt'))

    def test_the_tests_say_off_by_default(self):
        self.assertIn('fun forumSwipeIsOffByDefaultAndTheSwitchTurnsItOnAndBackOff()',
                      text('app/src/test/kotlin/com/solthariel/pawchan/settings/CatalogSettingsTest.kt'))
        self.assertIn('fun forumSwipeDefaultsOffAndExplicitChoicesSurviveSavingAndBackup()',
                      text('data/preferences/src/test/kotlin/com/solthariel/pawchan/data/preferences/'
                           'NavigationLayoutStoreTest.kt'))
        self.assertIn('assertFalse(NavigationPreferences().forumSwipe)',
                      text('domain/src/test/kotlin/com/solthariel/pawchan/domain/settings/'
                           'NavigationPreferencesTest.kt'))

    def test_the_contract_says_off_by_default(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('по умолчанию он выключен. Явно сохранённый выбор (включён или выключен) остаётся.',
                      contract)
        self.assertNotIn('по умолчанию он включён', contract)


if __name__ == '__main__':
    unittest.main()
