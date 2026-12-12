"""Patch 38: long press on a History row opens a menu (remove from history, favorite, copy link)."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class HistoryRowMenuTests(unittest.TestCase):
    def test_the_row_reacts_to_a_long_press_but_selection_mode_wins(self):
        screen = text(APP + 'library/HistoryScreen.kt')
        self.assertIn('.combinedClickable(onClick = open, onLongClick = openMenu)', screen)
        self.assertIn('val openMenu: (() -> Unit)? = pick ?: rowActions?.let { { menu = entry } }', screen)
        self.assertNotIn('.clickable(', screen)
        self.assertIn('HistoryRowMenu(entry, it) { menu = null }', screen)

    def test_both_places_that_show_the_history_pass_the_actions(self):
        screen = text(APP + 'library/HistoryScreen.kt')
        self.assertIn('HistoryContent(state, entries, onThreadClick, sources, picking.picker, history.rows)', screen)
        tab = text(APP + 'threads/ThreadsScreen.kt')
        self.assertIn('val rows = remember(list.actions) { list.actions.historyRows() }', tab)
        self.assertIn('list.picker, rows)', tab)
        navigation = text(APP + 'navigation/ThreadsNavigation.kt')
        self.assertIn('HistoryActions(library::refresh, removal, rememberHistoryRowActions(library, removal))',
                      navigation)

    def test_the_menu_offers_the_three_actions_with_the_favorite_one_flipping(self):
        menu = text(APP + 'library/HistoryRowMenu.kt')
        self.assertIn('L.ui_remove_from_history', menu)
        self.assertIn('actions.remove(entry.address)', menu)
        self.assertIn('actions.setFavorite(entry, !entry.favorite)', menu)
        self.assertIn('L.ui_remove_from_favorites', menu)
        self.assertIn('L.ui_to_favorites', menu)
        self.assertIn('actions.copyLink(entry.address)', menu)

    def test_the_title_is_shared_by_the_row_and_the_menu(self):
        self.assertIn('historyEntryTitle(entry, res)', text(APP + 'library/HistoryScreen.kt'))
        self.assertIn('historyEntryTitle(entry, res)', text(APP + 'library/HistoryRowMenu.kt'))

    def test_every_locale_has_the_new_title_after_the_replies_one(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            path = ROOT / 'app/src/main/res' / locale / name
            names = re.findall(r'<string name="([^"]+)"', path.read_text(encoding='utf-8'))
            self.assertIn('ui_remove_from_history', names, locale)
            self.assertEqual(names.index('ui_remove_from_replies') + 1, names.index('ui_remove_from_history'), locale)

    def test_the_tests_and_the_contract_are_in_place(self):
        unit = text('app/src/test/kotlin/com/solthariel/pawchan/ThreadsHistoryRowsTest.kt')
        for name in ('removeTakesOnlyThatThreadOutOfTheHistory', 'theFavoriteIsChangedUnderTheSubjectOfTheEntry',
                     'anEntryWithoutASubjectIsTitledByItsNumber', 'theLinkIsCopiedForThatThread'):
            self.assertIn(f'fun {name}()', unit)
        runtime = text('app/src/androidTest/kotlin/com/solthariel/pawchan/HistoryRowMenuRuntimeTest.kt')
        for name in ('longPressOpensTheMenuWithTheThreeActionsAndTheThreadTitle',
                     'removeClosesTheMenuAndRemovesThatThreadFromTheHistory',
                     'theFavoriteItemOffersTheOppositeOfTheCurrentState', 'copyLinkCopiesTheLinkOfThatThread',
                     'aTapStillOpensTheThread', 'inSelectionModeLongPressSelectsTheRowInsteadOfOpeningTheMenu',
                     'withoutRowActionsLongPressShowsNoMenu'):
            self.assertIn(f'fun {name}()', runtime)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('Долгое нажатие на строку «Истории»', contract)
        self.assertIn('«Убрать из истории» (убирает только этот тред)', contract)


if __name__ == '__main__':
    unittest.main()
