"""Patches 47-48: the file-link search keeps the menu (and its page scrim) up; the hint uses the screen's notice host.

Every modal window brings its own notice host and closes at once, so a notice created inside the window content is
lost together with it. The menu closes together with the result, so the page scrim never drops while searching.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
MENU = ROOT / 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostLinkMenu.kt'
MODAL = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/ModalWindow.kt'
DEVICE = ROOT / 'feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/PostLinkMenuRuntimeTest.kt'


def body(source, name):
    start = source.index(f'private fun {name}(')
    return source[start:source.index('\n}\n', start)]


class PostLinkMenuLayerTests(unittest.TestCase):
    def test_every_modal_window_has_its_own_notice_host(self):
        self.assertIn('{ AppNoticeHost(content) }', MODAL.read_text(encoding='utf-8'))

    def test_the_notifier_is_made_before_the_window_opens(self):
        source = MENU.read_text(encoding='utf-8')
        menu = source[source.index('internal fun PostLinkMenu('):source.index('AppDialog(onDismiss')]
        self.assertIn('val notify = rememberCompactNotifier()', menu)
        self.assertLess(menu.index('rememberCompactNotifier()'), menu.index('if (target == null) return'))
        self.assertIn('FileLinkRow(target, it, find, notify, onDismiss)', source)

    def test_the_row_does_not_make_its_own_notifier(self):
        self.assertNotIn('rememberCompactNotifier', body(MENU.read_text(encoding='utf-8'), 'FileLinkRow'))

    def test_the_menu_stays_up_while_searching_and_closes_with_the_result(self):
        row = body(MENU.read_text(encoding='utf-8'), 'FileLinkRow')
        self.assertIn('enabled = !searching', row)
        self.assertIn('searching = true', row)
        click = row[row.index('searching = true'):]
        self.assertLess(click.index('scope.launch'), click.index('onDismiss()'))
        # the menu is closed after the outcome is handled, never before the search
        self.assertGreater(click.index('onDismiss()'), click.index('FileLinkOutcome.OpenThread'))
        self.assertNotIn('onDismiss()\n        scope.launch', row)

    def test_the_contract_says_how_the_menu_and_the_hint_behave(self):
        contract = ' '.join((ROOT / 'docs/contracts/UI_BEHAVIOR.md').read_text(encoding='utf-8').split())
        self.assertIn('Пока идёт поиск, меню остаётся открытым', contract)
        self.assertIn('затемнение страницы не пропадает на время поиска', contract)
        self.assertIn('Подсказка идёт через плашку слоя экрана, а не окна меню', contract)

    def test_the_device_tests_cover_the_search_the_hint_and_name_what_is_on_screen_on_failure(self):
        source = DEVICE.read_text(encoding='utf-8')
        self.assertIn('fun theMenuStaysOpenWhileTheFileIsSearchedAndClosesWithTheResult()', source)
        self.assertIn('fun fileLinkWithoutAPostOnlyShowsAHint()', source)
        self.assertIn('no notice pill appeared; texts in the tree: ${allTexts()}', source)


if __name__ == '__main__':
    unittest.main()
