"""Patch 51: «Сразу открывать клавиатуру» (поиск, выбор доски, новое сообщение) выключено по умолчанию."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class AutoKeyboardDefaultTest(unittest.TestCase):
    def test_all_three_groups_start_off_and_the_old_single_setting_falls_back_to_off(self):
        prefs = text('domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/KeyboardPreferences.kt')
        self.assertIn('const val DEFAULT_AUTO_OPEN_KEYBOARD = false', prefs)
        for group in ('search', 'board', 'composer'):
            self.assertIn(f'val {group}: Boolean = DEFAULT_AUTO_OPEN_KEYBOARD', prefs)
        store = text('data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/'
                     'NavigationPreferencesStore.kt')
        self.assertIn('this[AUTO_OPEN_KEYBOARD] ?: DEFAULT_AUTO_OPEN_KEYBOARD', store)

    def test_the_tests_say_off_by_default(self):
        self.assertIn('assertEquals(KeyboardPreferences(false, false, false), NavigationPreferences().keyboard)',
                      text('domain/src/test/kotlin/com/solthariel/pawchan/domain/settings/NavigationPreferencesTest.kt'))
        self.assertIn('fun storeWithoutNewKeysKeepsTheOldLayoutAndKeepsTheKeyboardOff()',
                      text('data/preferences/src/test/kotlin/com/solthariel/pawchan/data/preferences/'
                           'NavigationLayoutStoreTest.kt'))
        device = text('app/src/androidTest/kotlin/com/solthariel/pawchan/KeyboardDialogRuntimeTest.kt')
        self.assertIn('KeyboardPreferences(search = true), saved.value', device)

    def test_the_contract_says_off_by_default(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('По умолчанию все выключены', contract)
        self.assertNotIn('По умолчанию все включены', contract)


if __name__ == '__main__':
    unittest.main()
