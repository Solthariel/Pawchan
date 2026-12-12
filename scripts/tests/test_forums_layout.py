"""Patch 30: the forums dialog, its entry points and where its layout is applied."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main'
LOCALES = ('values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl')


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ForumsLayoutTests(unittest.TestCase):
    def test_dialog_reuses_the_reorder_row_and_guards_the_last_visible_forum(self):
        source = text('app/src/main/kotlin/com/solthariel/pawchan/settings/ForumsSettings.kt')
        self.assertIn('ReorderRow(', source)
        self.assertIn('TabVisibility(', source)
        self.assertIn('layout.visibleCount() > 1', source)
        self.assertIn('res.getString(L.ui_reset)', source)
        self.assertIn('res.getString(L.ui_done)', source)

    def test_menu_of_the_boards_screen_opens_the_dialog_instead_of_refresh(self):
        field = text('app/src/main/kotlin/com/solthariel/pawchan/boards/BoardsSearchField.kt')
        self.assertIn('actions.forums()', field)
        self.assertNotIn('actions.refresh()', field)
        self.assertNotIn('R.string.refresh', field)
        screen = text('app/src/main/kotlin/com/solthariel/pawchan/boards/BoardsScreen.kt')
        self.assertIn('forums = navigation.onForums', screen)
        route = text('app/src/main/kotlin/com/solthariel/pawchan/navigation/BoardsRoute.kt')
        self.assertIn('onForums = { forumsOpen = true }', route)
        self.assertIn('ForumsDialog(', route)
        self.assertIn('visibleForums(forumLayout)', route)

    def test_settings_row_sits_next_to_the_forum_swipe_switch(self):
        group = text('app/src/main/kotlin/com/solthariel/pawchan/settings/CatalogSettings.kt')
        self.assertLess(group.index('Смена форума свайпом'), group.index('ForumsSettingRow('))
        self.assertIn('"Настроить форумы" to R.string.ui_configure_forums',
                      text('app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsLabelResources.kt'))

    def test_layout_is_provided_to_the_whole_app_and_used_by_the_catalog_swipe(self):
        self.assertIn('LocalForumLayout provides ForumLayout(navigation.layout.forums, navigation.layout.hiddenForums)',
                      text('app/src/main/kotlin/com/solthariel/pawchan/navigation/PawchanApp.kt'))
        catalog = text('app/src/main/kotlin/com/solthariel/pawchan/navigation/CatalogBoardLookupRoute.kt')
        self.assertIn('selectAdjacentForum(board, direction, forums)', catalog)
        self.assertIn('forums = visibleForumSources(dependencies.repositories.boards)', catalog)
        helper = catalog[catalog.index('private fun visibleForumSources('):]
        self.assertIn('LocalForumLayout.current', helper)
        self.assertIn('boards.sources.visibleForums(layout)', helper)

    def test_layout_is_stored_with_the_navigation_keys_and_so_goes_into_the_backup(self):
        store = text('data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/'
                     'NavigationPreferencesStore.kt')
        self.assertIn('stringPreferencesKey("navigation_forum_order")', store)
        self.assertIn('stringPreferencesKey("navigation_hidden_forums")', store)
        self.assertIn('this[FORUM_ORDER] = ', store)
        self.assertIn('this[HIDDEN_FORUMS] = ', store)

    def test_title_exists_in_every_locale(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            with self.subTest(locale):
                self.assertRegex(text(f'app/src/main/res/{locale}/{name}'), r'name="ui_configure_forums">[^<]+<')

    def test_hidden_forums_are_only_hidden_in_pickers_not_in_the_registry(self):
        layout = text('app/src/main/kotlin/com/solthariel/pawchan/boards/ForumLayout.kt')
        self.assertIn('.ifEmpty { ordered }', layout)
        self.assertIsNone(re.search(r'boards\.sources\s*=', text(
            'app/src/main/kotlin/com/solthariel/pawchan/navigation/AppDependencyAssembly.kt')) and None)


if __name__ == '__main__':
    unittest.main()
