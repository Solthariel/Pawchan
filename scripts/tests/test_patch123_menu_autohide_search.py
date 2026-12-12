"""Patch 123: submenu closes at once, hidden-posts dialog shows autohide, autohide «Выделить», settings search."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
THREAD = ROOT / 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread'
SETTINGS = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/settings'


def read(path):
    return path.read_text(encoding='utf-8')


class Patch123Test(unittest.TestCase):
    def test_contents_submenu_closes_without_fade(self):
        menu = read(THREAD / 'ThreadOverflowMenu.kt')
        block = menu[menu.index('private fun ThreadContentsItems('):menu.index('fun ThreadMenuItem(')]
        self.assertNotIn('tools.closeMenu()', block)
        self.assertIn('if (advanced || contents) closeMenuAtOnce() else closeMenu()', menu)
        tools = read(THREAD / 'ThreadToolsState.kt')
        flag = tools[tools.index('fun selectFlag('):tools.index('fun closeSearch(')]
        self.assertIn('menuEpoch++', flag)

    def test_hidden_posts_dialog_counts_autohide_and_links_to_it(self):
        dialog = read(THREAD / 'ThreadContentsDialogs.kt')
        self.assertIn('list.isEmpty() && autohide.isEmpty', dialog)
        self.assertIn('ui_open_autohide', dialog)
        self.assertIn('LocalOpenAutohide.current', read(THREAD / 'ThreadScreenDialogs.kt'))
        nav = read(ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/navigation/AppNavigation.kt')
        self.assertIn('SettingsSection.AUTOHIDE', nav)
        for res in (ROOT / 'feature/thread/src/main/res').glob('values*/*.xml'):
            text = read(res)
            if 'ui_nothing_is_hidden_in_this' in text:
                self.assertIn('ui_autohide_in_this_thread', text, res)
                self.assertIn('ui_open_autohide', text, res)

    def test_autohide_menu_has_select_and_bulk_delete(self):
        self.assertIn('L.ui_select', read(SETTINGS / 'ContentFilterOverflowMenu.kt'))
        screen = read(SETTINGS / 'ContentFilterSettings.kt')
        self.assertIn('SelectionDeleteHost(picking)', screen)
        self.assertIn('SelectionToolbar(picking)', read(SETTINGS / 'ContentFilterToolbar.kt'))

    def test_search_matches_groups_sections_and_summaries(self):
        search = read(SETTINGS / 'SettingsSearch.kt')
        for part in ('wholeSection', 'searchSummary', 'HEADING_RANK', 'SUMMARY_RANK'):
            self.assertIn(part, search)
        self.assertNotIn('fun searchSettings', read(SETTINGS / 'SettingsModel.kt'))


if __name__ == '__main__':
    unittest.main()
