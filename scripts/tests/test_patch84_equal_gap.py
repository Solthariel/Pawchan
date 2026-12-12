"""Patch 84: the gap under the reply window is equal with and without the quick strip; the strip itself is unchanged."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui"
APP = ROOT / "app/src/main/kotlin/com/solthariel/pawchan"


def read(path):
    return path.read_text(encoding="utf-8")


class EqualGapTest(unittest.TestCase):
    def test_the_strip_keeps_its_own_top_padding(self):
        self.assertIn("QUICK_THREADS_VERTICAL_PADDING = 4.dp", read(APP / "navigation/chrome/QuickThreadsList.kt"))

    def test_the_workspace_provides_the_difference_only_with_a_strip(self):
        source = read(APP / "navigation/chrome/AppNavigationWorkspace.kt")
        self.assertIn(
            "val stripLift = if (quick != null) extra + BOTTOM_BAR_TOP_GAP - QUICK_THREADS_VERTICAL_PADDING else 0.dp",
            source,
        )
        self.assertIn("LocalBottomOverlayStripLift provides stripLift", source)

    def test_the_window_adds_it_and_windows_reset_it(self):
        frame = read(ROOT / "feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PreviewWindowFrame.kt")
        self.assertIn("val barLift = LocalBottomOverlayStripLift.current", frame)
        self.assertIn("LocalBottomOverlayStripLift provides 0.dp", read(UI / "ModalWindow.kt"))
        self.assertIn("LocalBottomOverlayStripLift provides 0.dp", read(APP / "threads/ThreadsScreen.kt"))

    def test_the_local_is_declared_once(self):
        self.assertEqual(1, read(UI / "BottomOverlayInset.kt").count("val LocalBottomOverlayStripLift"))


if __name__ == "__main__":
    unittest.main()
