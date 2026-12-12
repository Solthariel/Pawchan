"""Patch 81: the crash report window lets the person select, copy, save and share the report."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DIALOG = (ROOT / "app/src/main/kotlin/com/solthariel/pawchan/diagnostics/CrashReportsDialog.kt").read_text(encoding="utf-8")


class CrashReportActionsTest(unittest.TestCase):
    def test_the_text_can_be_selected(self):
        self.assertIn("SelectionContainer {", DIALOG)
        self.assertLess(DIALOG.index("SelectionContainer {"), DIALOG.index("CRASH_REPORT_TEXT_TAG)"))

    def test_copy_takes_the_whole_report_not_the_preview(self):
        self.assertIn("text?.let { copyTextToClipboard(context, title, it) }", DIALOG)

    def test_save_goes_through_the_system_file_picker(self):
        self.assertIn('ActivityResultContracts.CreateDocument("text/plain")', DIALOG)
        self.assertIn("file.inputStream().use { it.copyTo(out) }", DIALOG)

    def test_all_three_actions_sit_in_the_window(self):
        for label in ("ui_crash_report_copy", "L.ui_save", "L.ui_share"):
            self.assertIn(label, DIALOG)

    def test_new_strings_exist_in_ten_languages(self):
        files = [ROOT / "app/src/main/res/values/ui_labels.xml"] + sorted((ROOT / "app/src/main/res").glob("values-*/strings.xml"))
        self.assertEqual(10, len(files))
        for key in ("ui_crash_report_copy", "ui_crash_report_save_failed"):
            for file in files:
                self.assertIn(f'name="{key}"', file.read_text(encoding="utf-8"), f"{key} in {file}")


if __name__ == "__main__":
    unittest.main()
