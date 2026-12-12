import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"


def strings(path):
    return dict(re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', path.read_text(encoding="utf-8"), re.S))


class ThreadsPanelLabelTests(unittest.TestCase):
    def test_the_label_says_what_the_switch_does(self):
        ru = strings(RES / "values/ui_labels.xml")
        self.assertEqual("Список тредов поверх экрана", ru["ui_threads_panel"])
        self.assertEqual("Кнопка «Треды» открывает список слева", ru["ui_threads_panel_description"])

    def test_every_language_names_its_own_threads_button_and_fits_one_line(self):
        files = [RES / "values/ui_labels.xml"] + sorted(RES.glob("values-*/strings.xml"))
        self.assertEqual(10, len(files))
        for path in files:
            text = strings(path)
            button = text["ui_threads"]
            summary = text["ui_threads_panel_description"]
            self.assertIn(button, summary, path.parent.name)
            self.assertNotIn("over the current screen", summary, path.parent.name)
            # Подпись настройки обрезается в одну строку: держим её короткой.
            self.assertLessEqual(len(summary), 50, path.parent.name)


if __name__ == "__main__":
    unittest.main()
