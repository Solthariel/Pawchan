import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class PluralsCandidateTests(unittest.TestCase):
    def test_no_english_string_ends_with_a_number_and_a_word(self):
        """Lint PluralsCandidate (ошибка в app): «%2$d selected» в конце строки просит plurals (Full-Check 06-49)."""
        offenders = []
        for path in sorted(ROOT.glob("*/src/main/res/values-en/*.xml")) + sorted(ROOT.glob("*/*/src/main/res/values-en/*.xml")):
            text = path.read_text(encoding="utf-8")
            for name, value in re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', text, re.S):
                if re.search(r"%(?:\\d\\$)?d [A-Za-z]{3,}[.!?]?$", value.strip()):
                    offenders.append(f"{path.relative_to(ROOT)}: {name}: {value}")
        self.assertEqual([], offenders)

    def test_the_pack_count_puts_the_word_first(self):
        text = (ROOT / "app/src/main/res/values-en/strings.xml").read_text(encoding="utf-8")
        self.assertIn('<string name="ui_auto_attach_packs_count">Selected: %1$d of %2$d</string>', text)


if __name__ == "__main__":
    unittest.main()
