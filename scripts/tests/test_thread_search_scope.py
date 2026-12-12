"""Patch 55: the search of the threads has a visible scope on the row of the tabs: everywhere, titles only, text only."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ThreadSearchScopeTests(unittest.TestCase):
    def test_the_scope_decides_what_is_read_and_the_index_is_asked_only_for_text(self):
        scope = text(APP + 'library/ThreadSearchScope.kt')
        self.assertIn('get() = this != TEXT', scope)
        self.assertIn('get() = this != TITLES', scope)
        search = text(APP + 'library/TextSearch.kt')
        self.assertIn('if (scope.usesText) rememberThreadTextHits(term) else emptySet()', search)

    def test_the_scopes_replace_the_tabs_while_the_search_is_open_and_the_screen_keeps_them(self):
        toolbar = text(APP + 'threads/ThreadsToolbar.kt')
        self.assertNotIn('ThreadsSearchScopeMenu', toolbar)
        self.assertFalse((ROOT / (APP + 'threads/ThreadsSearchScopeMenu.kt')).exists())
        self.assertFalse((ROOT / (APP + 'threads/ThreadsSearch.kt')).exists())
        screen = text(APP + 'threads/ThreadsScreen.kt')
        self.assertIn('var searchScope by rememberSaveable { mutableStateOf(ThreadSearchScope.ALL) }', screen)
        self.assertIn('text.titles && title.contains(term, ignoreCase = true)', screen)
        self.assertRegex(screen, r'if \(query != null\) \{\s+ThreadsSearchScopeTabs\(searchScope\) \{ searchScope = it \}'
                                 r'\s+\} else \{\s+ThreadsTabs\(tabs, pager.currentPage\)')
        tabs = text(APP + 'threads/ThreadsSearchScopeTabs.kt')
        self.assertIn('UiChoiceSegments(', tabs)
        self.assertIn('scope.ordinal', tabs)

    def test_the_history_screen_searches_everywhere(self):
        history = text(APP + 'library/HistoryScreen.kt')
        self.assertIn('rememberTextSearch(searchTerm, ThreadSearchScope.ALL)', history)
        self.assertIn('query.isEmpty() || (text.titles && matches(query)) || address in text.hits', history)

    def test_the_three_labels_exist_in_every_locale(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            names = re.findall(r'<string name="([^"]+)"', text(f'app/src/main/res/{locale}/{name}'))
            for label in ('ui_search_scope_all', 'ui_search_scope_titles', 'ui_search_scope_text'):
                self.assertIn(label, names, locale)
            self.assertEqual(names.index('ui_remove_from_history') + 1, names.index('ui_search_scope_all'), locale)

    def test_the_tests_and_the_contract_are_in_place(self):
        unit = text('app/src/test/kotlin/com/solthariel/pawchan/library/ThreadSearchScopeTest.kt')
        for name in ('eachScopeReadsExactlyWhatItsNameSays', 'everywhereKeepsTheTitleMatchesAndTheTextHits',
                     'titlesOnlyIgnoresWhatTheTextIndexFound', 'textOnlyKeepsTheHitsAndDropsTheTitleMatches',
                     'anEmptyTermShowsEverythingInEveryScope'):
            self.assertIn(f'fun {name}()', unit)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('на месте вкладок «Страницы», «Избранное» и остальных стоят режимы поиска: «Везде»', contract)


if __name__ == '__main__':
    unittest.main()
