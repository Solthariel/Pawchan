import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SET = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
RES = ROOT / "app/src/main/res"


def strings(path):
    return dict(re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', path.read_text(encoding="utf-8"), re.S))


class MirrorRowTests(unittest.TestCase):
    def test_a_working_mirror_has_no_status_word(self):
        text = (SET / "MirrorAvailabilityPresentation.kt").read_text(encoding="utf-8")
        self.assertIn("availability != MirrorAvailability.AVAILABLE -> availability.mirrorCaption()", text)
        self.assertIn("else -> null", text)
        self.assertNotIn("Среднее: ", text)
        self.assertNotIn("Ответов: ", text)

    def test_the_row_is_built_from_real_resources(self):
        text = (SET / "MirrorAvailabilityResults.kt").read_text(encoding="utf-8")
        self.assertIn("res.getString(L.ui_mirror_response, it)", text)
        self.assertIn("res.getString(L.ui_mirror_samples, answered, it)", text)
        self.assertNotIn('removePrefix("HTTP-проверка: ")', text)

    def test_every_language_has_both_parts_and_names_the_word_in_the_hint(self):
        files = [RES / "values/ui_labels.xml"] + sorted(RES.glob("values-*/strings.xml"))
        self.assertEqual(10, len(files))
        for path in files:
            text = strings(path)
            self.assertIn("%1$d", text["ui_mirror_response"], path.parent.name)
            self.assertIn("%1$d", text["ui_mirror_samples"], path.parent.name)
            self.assertIn("%2$d", text["ui_mirror_samples"], path.parent.name)
            word = text["ui_mirror_response"].split(" %1$d")[0]
            self.assertTrue(text["ui_average_time_of_successful_http"].startswith(word), path.parent.name)


if __name__ == "__main__":
    unittest.main()
