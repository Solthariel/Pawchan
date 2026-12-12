"""Patch 30: the rollover threads list is a settings sub-page, not a dialog."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/settings'
LOCALES = ('values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl')


def text(name):
    return (SETTINGS / name).read_text(encoding='utf-8')


class RolloverSubpageTests(unittest.TestCase):
    def test_the_dialog_is_gone_and_the_row_opens_the_page(self):
        source = text('RolloverThreadsSetting.kt')
        self.assertNotIn('AppAlertDialog', source)
        self.assertIn('open(SettingsSubpage.ROLLOVER)', source)
        self.assertIn('SettingsPageToolbar(', source)
        self.assertIn('SettingsGroupFrame {', source)
        self.assertIn('SettingsItem.Toggle(label, where,', source)
        self.assertIn('RolloverThreadsRow(app)', text('AutomationSettings.kt'))

    def test_page_has_a_description_and_both_empty_states(self):
        source = text('RolloverThreadsSetting.kt')
        for name in ('ui_rollover_hint', 'ui_rollover_no_threads', 'ui_rollover_load_error'):
            self.assertIn(f'R.string.{name}', source)

    def test_settings_page_is_generalised_from_the_proxy_flag(self):
        model = text('SettingsModel.kt')
        self.assertIn('val subpage: SettingsSubpage? = null', model)
        self.assertNotIn('val proxy: Boolean', model)
        screen = text('SettingsScreen.kt')
        self.assertIn('page.subpage == SettingsSubpage.PROXY', screen)
        self.assertIn('page.subpage == SettingsSubpage.ROLLOVER', screen)
        self.assertIn('LocalOpenSettingsSubpage provides openSubpage', screen)
        self.assertIn('if (subpage != null) subpage = null else section = null', screen)

    def test_counter_string_exists_in_every_locale(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            with self.subTest(locale):
                body = (ROOT / f'app/src/main/res/{locale}/{name}').read_text(encoding='utf-8')
                self.assertRegex(body, r'name="ui_rollover_count">[^<]*%1\$d[^<]*<')


if __name__ == '__main__':
    unittest.main()
