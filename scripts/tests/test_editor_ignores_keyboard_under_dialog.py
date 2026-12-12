"""The editor behind a dialog must not snap to full height when the dialog closes.

The dialog takes focus and hides the keyboard; the background window kept its last inset (keyboard open), left an
empty strip where the keyboard was, and then jumped to full height in the frame the dialog closed. While a composer
dialog is open the background now counts the keyboard as gone from the start.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCREEN = ROOT / 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerEditorScreen.kt'
BOUNDS = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/KeepWindowBounds.kt'


class EditorUnderDialogTest(unittest.TestCase):
    def test_the_screen_ignores_the_keyboard_while_any_dialog_is_open(self):
        source = SCREEN.read_text(encoding='utf-8')
        self.assertIn('focusedWindowBottomPadding(keyboardIgnored = showFields || flow.visible)', source)

    def test_an_ignoring_window_follows_live_insets_even_without_focus(self):
        source = BOUNDS.read_text(encoding='utf-8')
        self.assertIn('val live = focused || keyboardIgnored', source)
        self.assertIn('ime = if (keyboardIgnored && !focused) 0 else WindowInsets.ime.getBottom(density)', source)

    def test_the_dialog_does_not_react_to_the_keyboard_that_was_already_open(self):
        source = BOUNDS.read_text(encoding='utf-8')
        self.assertIn('keyboardBaseline(inherited, extra)', source)
        self.assertIn('extra - baseline', source)


if __name__ == '__main__':
    unittest.main()
