"""Patches 82 and 87: the post preview window keeps its old place and only shrinks by the quick strip, never by the bar."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FRAME = (ROOT / "feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PreviewWindowFrame.kt").read_text(encoding="utf-8")


class PreviewBarInsetTest(unittest.TestCase):
    def test_the_lift_is_only_the_quick_strip(self):
        self.assertIn("val barLift = LocalBottomOverlayStripLift.current", FRAME)
        self.assertIn("bottom = 12.dp + barLift", FRAME)

    def test_the_whole_bar_height_is_not_added_any_more(self):
        self.assertNotIn("LocalBottomOverlayInset", FRAME)
        self.assertNotIn("WindowInsets.systemBars", FRAME)
        self.assertIn("systemBarsPadding()", FRAME)

    def test_the_backdrop_still_covers_the_whole_screen(self):
        backdrop = FRAME.index("modalInlineBackdrop()")
        self.assertLess(backdrop, FRAME.index("bottom = 12.dp + barLift"))


if __name__ == "__main__":
    unittest.main()
