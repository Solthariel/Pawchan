"""Patch 75: no 18 dp or 20 dp paddings; a CompactSwitch outside the dialog rows sits on the content edge."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ("app/src/main", "core/ui/src/main", "feature")
ODD = re.compile(r"(?:horizontal|start|end|vertical|top|bottom)\s*=\s*(?:18|20)\.dp|\.padding\(\s*(?:18|20)\.dp")


def kotlin_files():
    for source in SOURCES:
        yield from (ROOT / source).rglob("*.kt")


class SpacingTest(unittest.TestCase):
    def test_no_eighteen_or_twenty_dp_paddings(self):
        bad = []
        for path in kotlin_files():
            for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                if ODD.search(line):
                    bad.append(f"{path.relative_to(ROOT)}:{number}")
        self.assertEqual([], bad)

    def test_every_switch_outside_dialog_rows_uses_the_track_field(self):
        bad = []
        for path in kotlin_files():
            if path.name in ("CompactSwitch.kt", "DialogRows.kt"):
                continue
            text = path.read_text(encoding="utf-8")
            for match in re.finditer(r"\bCompactSwitch\(", text):
                call = text[match.start() : match.start() + 260]
                if "SWITCH_TRACK_FIELD" not in call:
                    bad.append(str(path.relative_to(ROOT)))
        self.assertEqual([], bad)

    def test_the_track_field_is_shared(self):
        dialog = (ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/DialogRows.kt").read_text(encoding="utf-8")
        self.assertIn("val SWITCH_TRACK_FIELD = 4.dp", dialog)


if __name__ == "__main__":
    unittest.main()
