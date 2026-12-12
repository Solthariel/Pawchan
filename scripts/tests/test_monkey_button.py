"""The @monkey button sits left in the bottom capsule, mirrors the attach button and inserts at the cursor.

The comment markup (`CommentMarkup`) is not touched: the button is an insertion, not a tag. It shows on /b/ (free
for everybody) or with a passcode on other 2ch boards, never on other sites.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMPOSER = ROOT / 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer'


def read(path):
    return path.read_text(encoding='utf-8')


class MonkeyButtonTest(unittest.TestCase):
    def test_markup_toolbar_is_left_alone(self):
        self.assertNotIn('monkey', read(COMPOSER / 'CommentMarkup.kt').lower())

    def test_button_comes_first_in_the_capsule_and_only_with_the_feature(self):
        panel = read(COMPOSER / 'ComposerActionPanel.kt')
        self.assertIn('features?.monkey == true', panel)
        self.assertLess(panel.index('ComposerMonkeyButton('), panel.index('composer-send-action'))
        self.assertLess(panel.index('composer-send-action'), panel.index('ComposerAttachButton('))

    def test_label_stays_centered_with_a_button_on_each_side(self):
        self.assertIn('padding(start = if (monkey) 0.dp else APP_TOOLBAR_BUTTON_SIZE)', read(COMPOSER / 'ComposerActionPanel.kt'))

    def test_field_registers_the_insertion_at_the_cursor(self):
        editor = read(COMPOSER / 'ComposerTextEditor.kt')
        self.assertIn('BindComposerInsertion(comment, commentFocus)', editor)
        self.assertIn('insertAtCursor(current, text)', editor)

    def test_free_board_and_passcode_are_the_only_ways_to_get_it(self):
        decoder = read(ROOT / 'data/network/src/main/kotlin/com/solthariel/pawchan/data/network/PostingRulesDecoder.kt')
        self.assertIn('monkey = board.board.value == MONKEY_FREE_BOARD', decoder)
        wiring = read(ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/navigation/AppDependencyAssembly.kt')
        self.assertIn('PasscodeFeaturesPostingRepository(', wiring)

    def test_every_locale_names_the_button(self):
        for folder in (COMPOSER.parents[4] / 'res').iterdir():
            if folder.name.startswith('values'):
                self.assertIn('name="monkey_insert"', read(folder / 'strings.xml'), folder.name)


if __name__ == '__main__':
    unittest.main()
