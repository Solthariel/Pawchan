"""Patch 77: the divider sets the row edges; text, values, switch tracks and slider tracks stand on them."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
UI = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui"


def read(path):
    return path.read_text(encoding="utf-8")


class RowEdgeTest(unittest.TestCase):
    def test_one_edge_constant(self):
        self.assertIn("val SETTINGS_ROW_EDGE = 16.dp", read(SETTINGS / "SettingsGroupFrame.kt"))

    def test_settings_rows_do_not_repeat_the_number(self):
        for name in ("SettingsComponents.kt", "SettingsValueRows.kt", "CacheLimitSettings.kt", "SettingsDisplay.kt"):
            source = read(SETTINGS / name)
            self.assertNotRegex(source, r"padding\(horizontal = 16\.dp", name)
            self.assertIn("SETTINGS_ROW_EDGE", source, name)

    def test_every_settings_slider_has_its_track_on_the_edges(self):
        self.assertIn("sliderTrackOnEdges()", read(UI / "CompactSlider.kt"))
        self.assertIn("sliderTrackOnEdges()", read(SETTINGS / "CacheLimitSettings.kt"))
        self.assertIn("val SLIDER_TRACK_FIELD = 2.dp", read(UI / "SliderTrackEdges.kt"))

    def test_the_rule_is_written_down(self):
        rules = read(ROOT / "AGENTS.md")
        self.assertIn("**Линия задаёт край.**", rules)
        self.assertIn("SETTINGS_ROW_EDGE", rules)


if __name__ == "__main__":
    unittest.main()
