import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


class BottomBarCenteredTest(unittest.TestCase):
    """Пять кнопок панели стоят по центру экрана: запас под полосу прокрутки есть и справа, и слева."""

    def test_the_row_of_five_has_the_same_edge_on_the_left(self):
        bar = read("app/src/main/kotlin/com/solthariel/pawchan/navigation/chrome/AppBottomBar.kt")
        self.assertIn(".padding(end = FAST_SCROLL_BAR_WIDTH)", bar)
        self.assertIn(".padding(start = FAST_SCROLL_BAR_WIDTH)", bar)

    def test_the_quick_strip_keeps_its_own_left_edge(self):
        bar = read("app/src/main/kotlin/com/solthariel/pawchan/navigation/chrome/AppBottomBar.kt")
        row = bar.index(".padding(start = FAST_SCROLL_BAR_WIDTH)")
        strip = bar.index("quick?.let { QuickThreadsStrip(it) }")
        self.assertLess(strip, row, "the left reserve belongs to the row of buttons, not to the strip above it")

    def test_the_geometry_test_expects_the_screen_centre(self):
        test = read("app/src/androidTest/kotlin/com/solthariel/pawchan/AppBottomGeometryRuntimeTest.kt")
        self.assertIn("parent.width - 2 * edgeWidth", test)
        self.assertIn("parent.left + edgeWidth + usableWidth", test)

    def test_the_rule_is_written_down(self):
        self.assertIn("Пять кнопок нижней панели стоят по центру экрана", read("AGENTS.md"))


if __name__ == "__main__":
    unittest.main()
