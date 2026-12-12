"""Patch 38: «Точечных скрытий» in the thread menu statistics, and a steady label of the rollover item."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
THREAD = 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/'
RES = ROOT / 'feature/thread/src/main/res'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ThreadMenuPointCutsTests(unittest.TestCase):
    def test_every_locale_has_the_row_title_right_after_the_hidden_posts_title(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            names = re.findall(r'<string name="([^"]+)"', (RES / locale / name).read_text(encoding='utf-8'))
            self.assertIn('ui_point_cuts_count', names, locale)
            self.assertEqual(names.index('ui_hidden_posts_count') + 1, names.index('ui_point_cuts_count'), locale)

    def test_the_row_follows_the_hidden_posts_row_and_is_always_shown(self):
        rows = text(THREAD + 'ThreadMenuStatistics.kt')
        hidden = rows.index('L.ui_hidden_posts_count')
        self.assertLess(hidden, rows.index('L.ui_point_cuts_count'))
        self.assertIn('display.pointCuts', rows)
        model = text(THREAD + 'ThreadMenuStatisticsUi.kt')
        self.assertIn('val pointCuts: String = "0"', model)
        self.assertIn('pointCuts = filters.pointCutPosts.toString()', model)

    def test_only_shown_cut_posts_are_counted(self):
        verdict = text(THREAD + 'ThreadFilterStatistics.kt')
        # Патч 122: точечное правило не скрывает пост, каждый вырезанный пост считается.
        self.assertIn('pointCut = point != null && !autoHidden', verdict)
        self.assertIn('val rule = matched\n', verdict)
        self.assertIn('if (verdict.pointCut) pointCuts++', verdict)
        self.assertIn('FilteredThreadPosts(filtered, hits, omitted, pointCuts)', verdict)
        self.assertIn('pointCutPosts = filtered.pointCuts', text(THREAD + 'ThreadContentFiltering.kt'))

    def test_the_rollover_label_is_taken_when_the_menu_opens(self):
        item = text(THREAD + 'ThreadRolloverMenuItem.kt')
        self.assertIn('val enabledWhenOpened = remember { rollover.enabled }', item)
        self.assertIn('rolloverMenuTitle(enabledWhenOpened)', item)
        menu = text(THREAD + 'ThreadOverflowMenu.kt')
        self.assertIn('ThreadExtraMenuItems(tools, content, actions)', menu)
        extra = text(THREAD + 'ThreadAutoAttach.kt')
        self.assertIn('ThreadRolloverMenuItem(rollover, tools)', extra)
        self.assertNotIn('rollover.enabled', menu + extra)

    def test_tapping_the_rollover_item_removes_the_menu_window_at_once(self):
        item = text(THREAD + 'ThreadRolloverMenuItem.kt')
        self.assertIn('tools.closeMenuAtOnce()', item)
        self.assertNotIn('tools.closeMenu()', item)
        menu = text(THREAD + 'ThreadOverflowMenu.kt')
        self.assertIn('key(tools.menuEpoch) {', menu)
        self.assertIn('internal fun ThreadToolsState.closeMenuAtOnce() {', menu)
        self.assertIn('menuEpoch++', menu)
        self.assertIn('var menuEpoch by mutableIntStateOf(0)', text(THREAD + 'ThreadToolsState.kt'))

    def test_the_kotlin_tests_cover_the_count_and_the_label(self):
        cuts = text('feature/thread/src/test/kotlin/com/solthariel/pawchan/ThreadPointCutTest.kt')
        for name in ('theMenuCountsPostsWithACutSeparatelyFromHiddenPosts',
                     'aPostEmptiedByTheCutIsAPointCutNotAHiddenPost',
                     'theOpeningPostCutByTheRuleIsCountedToo',
                     'withoutPointRulesOrMatchesTheCountIsZeroAndTheRowStays',
                     'revealedAndManuallyHiddenPostsAreNotCountedAsCuts'):
            self.assertIn(f'fun {name}()', cuts)
        runtime = text('feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/'
                       'ThreadRolloverMenuItemRuntimeTest.kt')
        self.assertIn('fun theLabelStaysWhileTheMenuClosesAfterTheTap()', runtime)
        self.assertIn('fun theNextOpeningShowsTheNewLabelAndTheTapTurnsItBack()', runtime)
        closing = text('feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/'
                       'ThreadRolloverMenuCloseRuntimeTest.kt')
        self.assertIn('fun theTapRemovesTheMenuAtOnceEvenWhileAnimationsStand()', closing)
        self.assertIn('fun theMenuOpensAgainWithTheNewLabel()', closing)
        self.assertIn('compose.mainClock.autoAdvance = false', closing)

    def test_the_docs_describe_both(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('строка «Точечных скрытий»', contract)
        self.assertIn('убирает меню сразу, без затухания', contract)
        self.assertIn('«Скрытый пост #N»', contract)
        self.assertNotIn('«Пост #N скрыт»', contract)
        autohide = ' '.join(text('docs/AUTOHIDE.md').split())
        self.assertIn('строка «Точечных скрытий»', autohide)
        self.assertNotIn('Пост #N скрыт', autohide)


if __name__ == '__main__':
    unittest.main()
