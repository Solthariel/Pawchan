"""Toolbar icons share one size constant, so a search field icon can never drift from its neighbours."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui'
THREAD = ROOT / 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread'


class ToolbarIconSizeTests(unittest.TestCase):
    def test_one_constant_defines_the_toolbar_icon_box(self):
        dimensions = (UI / 'AppDimensions.kt').read_text(encoding='utf-8')
        self.assertEqual(1, len(re.findall(r'val APP_TOOLBAR_ICON_SIZE = 24\.dp', dimensions)))

    def test_buttons_and_the_search_field_icon_use_it(self):
        for name in ('UiToolbarButton.kt', 'UiToolbarSearchLayout.kt'):
            src = (UI / name).read_text(encoding='utf-8')
            self.assertIn('Modifier.size(APP_TOOLBAR_ICON_SIZE)', src, name)
            self.assertNotRegex(src, r'UiIcon\([^\n]*Modifier\.size\(\d+\.dp\)', name)

    def test_search_result_arrows_are_toolbar_buttons_not_hand_sized_icons(self):
        src = (THREAD / 'ThreadSearchBar.kt').read_text(encoding='utf-8')
        self.assertEqual(2, src.count('UiCompactToolbarButton('))
        self.assertNotIn('UiIcon(', src)


if __name__ == '__main__':
    unittest.main()
