import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class SwitchRowLambdaTests(unittest.TestCase):
    def test_no_trailing_lambda_goes_into_the_modifier_of_dialog_switch_row(self):
        """Последний параметр DialogSwitchRow — modifier: лямбда после скобок туда и попадает (Full-Check 06-25)."""
        offenders = []
        for path in ROOT.rglob("*.kt"):
            if "build" in path.parts:
                continue
            text = path.read_text(encoding="utf-8")
            for match in re.finditer(r"DialogSwitchRow\(([^()]|\([^()]*\))*\)\s*\{", text):
                offenders.append(f"{path.relative_to(ROOT)}:{text[:match.start()].count(chr(10)) + 1}")
        self.assertEqual([], offenders)


if __name__ == "__main__":
    unittest.main()
