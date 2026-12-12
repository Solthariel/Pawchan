"""Composer dialogs must not follow the keyboard animation: extra fields and captcha stayed put only by luck.

The modal used to be centered in the area above the keyboard, so every open/close of the keyboard moved it by
about a hundred dp. Now it is centered in the full area and moves up only by the overlap with the keyboard.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
MODAL = ROOT / 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerModal.kt'


class ModalKeyboardTest(unittest.TestCase):
    def test_the_modal_is_not_centered_above_the_keyboard(self):
        source = MODAL.read_text(encoding='utf-8')
        self.assertNotIn('focusedWindowBottomPadding', source)
        self.assertNotIn('Alignment.Center', source)
        self.assertIn('focusedWindowNavigationPadding()', source)
        self.assertIn('centeredAboveKeyboard(focusedWindowKeyboardInset())', source)


if __name__ == '__main__':
    unittest.main()
