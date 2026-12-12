"""Patch 78: a switch row's description fits one line; a choice's value stands under its title."""
import glob
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
MAX_SWITCH_DESCRIPTION = 40


def russian():
    strings = {}
    for path in glob.glob(str(ROOT / "app/src/main/res/values/*.xml")):
        text = Path(path).read_text(encoding="utf-8")
        for key, value in re.findall(r'<string name="(\w+)"[^>]*>(.*?)</string>', text, re.S):
            strings[key] = value.replace("\\'", "'")
    return strings


def arguments(text):
    parts, depth, current, quoted = [], 0, "", False
    for index, char in enumerate(text):
        if char == '"' and (index == 0 or text[index - 1] != "\\"):
            quoted = not quoted
        if not quoted:
            if char in "([{":
                depth += 1
            if char in ")]}":
                depth -= 1
                if depth < 0:
                    break
            if char == "," and depth == 0:
                parts.append(current)
                current = ""
                continue
        current += char
    parts.append(current)
    return parts


def resolve(token, strings):
    token = token.strip()
    literal = re.fullmatch(r'"((?:[^"\\]|\\.)*)"', token)
    if literal:
        return literal.group(1)
    reference = re.fullmatch(r"res\.getString\(L\.(\w+)\)", token)
    return strings.get(reference.group(1)) if reference else None


class LabelsTest(unittest.TestCase):
    def test_switch_descriptions_fit_one_line(self):
        strings, bad = russian(), []
        for path in sorted(SETTINGS.glob("*.kt")):
            source = path.read_text(encoding="utf-8")
            for match in re.finditer(r"SettingsItem\.Toggle\(", source):
                args = arguments(source[match.end():])
                description = resolve(args[1], strings) if len(args) > 1 else None
                if description and len(description) > MAX_SWITCH_DESCRIPTION:
                    bad.append(f"{path.name}: {description}")
        self.assertEqual([], bad)

    def test_a_choice_value_is_always_the_supporting_text(self):
        source = (SETTINGS / "SettingsComponents.kt").read_text(encoding="utf-8")
        self.assertIn("SettingsRow(title, value, onClick = onClick)", source)
        self.assertNotIn("SHORT_VALUE_LENGTH", source)

    def test_quick_strip_choices_are_named_pages_and_favorites(self):
        text = (ROOT / "app/src/main/res/values/ui_labels.xml").read_text(encoding="utf-8")
        self.assertIn('name="ui_quick_threads_pages">Страницы<', text)
        self.assertIn('name="ui_quick_threads_favorites_only">Только избранное<', text)


if __name__ == "__main__":
    unittest.main()
