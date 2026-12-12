"""Patch 72: a trailing lambda goes to the LAST parameter, so the string lookup must be last in crashReportLabel
(patch 71 left the zone last and Full-Check failed with NO_VALUE_FOR_PARAMETER)."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIALOG = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/diagnostics/CrashReportsDialog.kt"


class CrashReportLabelSignatureTest(unittest.TestCase):
    def test_the_string_lookup_is_the_last_parameter(self):
        text = DIALOG.read_text(encoding="utf-8")
        signature = re.search(r"fun crashReportLabel\((.*?)\): String", text, re.S).group(1)
        params = [p.strip() for p in signature.split(",") if p.strip()]
        self.assertTrue(params[-1].startswith("string:"), params)

    def test_calls_pass_the_lookup_as_a_trailing_lambda(self):
        text = DIALOG.read_text(encoding="utf-8")
        calls = re.findall(r"crashReportLabel\(report\)[^\n]*", text)
        self.assertEqual(2, len(calls), calls)
        for call in calls:
            self.assertIn("{ id -> res.getString(id) }", call)


if __name__ == "__main__":
    unittest.main()
