"""Patch 74: three strip sources, «Выключено» for the keyboard row, settings keep their scroll, switch edge."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/solthariel/pawchan"


def text(path):
    return Path(path).read_text(encoding="utf-8")


class PatchSeventyFourTest(unittest.TestCase):
    def test_quick_strip_offers_only_favorites_pages_and_favorites_then_pages(self):
        source = text(APP / "settings/QuickThreadsSettings.kt")
        order = [source.index(k) for k in ("ui_quick_threads_favorites_only", "ui_quick_threads_pages", "ui_quick_threads_favorites)")]
        self.assertEqual(sorted(order), order)
        self.assertIn("withSourceIndex(index)", source)
        host = text(APP / "navigation/QuickThreadsHost.kt")
        self.assertIn("if (quick.favoritesOnly) emptyList<QuickThread>() else pages", host)
        self.assertIn("val favoritesOnly: Boolean = false", text(ROOT / "domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/QuickThreads.kt"))
        store = text(ROOT / "data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/NavigationPreferencesStore.kt")
        self.assertIn("navigation_quick_threads_favorites_only", store)
        self.assertIn("favoritesOnly", store)

    def test_keyboard_row_says_says_off_in_neuter(self):
        self.assertIn("ui_keyboard_off", text(APP / "settings/KeyboardSettings.kt"))
        self.assertNotIn("ui_disabled", text(APP / "settings/KeyboardSettings.kt"))
        ru = text(ROOT / "app/src/main/res/values/ui_labels.xml")
        self.assertRegex(ru, r'name="ui_keyboard_off">Выключено<')

    def test_settings_pages_keep_their_scroll_while_a_subpage_is_open(self):
        screen = text(APP / "settings/SettingsScreen.kt")
        self.assertIn("rememberSaveableStateHolder()", screen)
        self.assertIn("states.SaveableStateProvider(", screen)

    def test_settings_switch_track_ends_on_the_same_edge_as_values_and_dividers(self):
        components = text(APP / "settings/SettingsToggleRow.kt")
        self.assertIn("Modifier.offset(x = SWITCH_TRACK_FIELD)", components)

    def test_new_strings_exist_in_all_ten_languages(self):
        for key in ("ui_keyboard_off", "ui_quick_threads_favorites_only"):
            files = [ROOT / "app/src/main/res/values/ui_labels.xml"] + sorted((ROOT / "app/src/main/res").glob("values-*/strings.xml"))
            self.assertEqual(10, len(files))
            for file in files:
                self.assertIn(f'name="{key}"', text(file), f"{key} in {file}")


if __name__ == "__main__":
    unittest.main()
