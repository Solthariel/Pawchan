import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LABELS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsLabelResources.kt"


class SettingsLabelsUsedTests(unittest.TestCase):
    def test_every_settings_label_is_still_shown_somewhere(self):
        keys = re.findall(r'^\s*"([^"]+)" to R\.string', LABELS.read_text(encoding="utf-8"), re.M)
        self.assertGreater(len(keys), 100)
        sources = "".join(
            path.read_text(encoding="utf-8")
            for path in ROOT.rglob("*.kt")
            if "build" not in path.relative_to(ROOT).parts and path != LABELS
        )
        dead = [key for key in keys if f'"{key}"' not in sources]
        self.assertEqual([], dead)


if __name__ == "__main__":
    unittest.main()
