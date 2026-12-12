"""The captcha window must not jump up on its first frames.

A new dialog window has zero insets until the first traversal; `focusedWindowBottomPadding` seeded its remembered
inset from that zero, so the centered form sat low and then moved up by half the navigation bar once the window got
focus. The seed now includes the host window's inset.
"""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
BOUNDS = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/KeepWindowBounds.kt'


class CaptchaDialogPositionTest(unittest.TestCase):
    def test_the_remembered_inset_starts_from_the_host_window(self):
        source = BOUNDS.read_text(encoding='utf-8')
        self.assertIn('mutableIntStateOf(firstFrameBottomInset(bottom, host))', source)
        host = (BOUNDS.parent / 'HostWindowInsets.kt').read_text(encoding='utf-8')
        self.assertIn('window.decorView.rootWindowInsets', host)

    def test_the_old_zero_seed_is_gone_from_the_bottom_padding(self):
        source = BOUNDS.read_text(encoding='utf-8')
        body = source[source.index('fun Modifier.focusedWindowBottomPadding('):]
        self.assertNotIn('remember { mutableIntStateOf(bottom) }', body)


if __name__ == '__main__':
    unittest.main()
