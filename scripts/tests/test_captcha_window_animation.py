"""The captcha window appears at its final place: the platform window animation (slide in from below) stays off."""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
DIALOG = ROOT / 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerCaptchaDialog.kt'
UI = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/DisablePlatformDim.kt'


class CaptchaWindowAnimationTest(unittest.TestCase):
    def test_the_captcha_dialog_switches_the_window_animation_off_inside_its_window(self):
        text = DIALOG.read_text(encoding='utf-8')
        block = text[text.index('ComposerModal(dismiss) {'):]
        self.assertIn('DisableWindowAnimation()', block)
        self.assertLess(block.index('DisableWindowAnimation()'), block.index('Column('))

    def test_every_full_screen_window_switches_it_off_itself(self):
        # The media viewer relies on this instead of its own copy of the window calls.
        window = (UI.parent / 'ModalWindow.kt').read_text(encoding='utf-8')
        self.assertIn('if (kind == ModalLayerKind.FULL_SCREEN) DisableWindowAnimation()', window)
        self.assertIn('DisablePlatformDim(', window)

    def test_the_switch_is_public_so_feature_modules_can_use_it(self):
        self.assertRegex(UI.read_text(encoding='utf-8'), re.compile(r'^fun DisableWindowAnimation\(\)', re.M))


if __name__ == '__main__':
    unittest.main()
