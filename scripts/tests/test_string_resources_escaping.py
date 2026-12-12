"""Patch 73: aapt rejects a bare apostrophe or quote inside a string resource (Full-Check failed on "Don't close").
Every <string> in every res/values* file must escape ' and " (or be fully wrapped in double quotes), use only valid
backslash escapes, and keep no leftover {placeholder} from a translation script."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STRING = re.compile(r'<string name="(\w+)"[^>]*>(.*?)</string>', re.S)
VALID_ESCAPE = re.compile(r"\\(?:[ntr\"'\\@?]|u[0-9a-fA-F]{4})")


class StringResourceEscapingTest(unittest.TestCase):
    def strings(self):
        for path in sorted(ROOT.glob("**/src/main/res/values*/*.xml")):
            if "/build/" in path.as_posix():
                continue
            text = path.read_text(encoding="utf-8")
            for name, value in STRING.findall(text):
                yield path.relative_to(ROOT).as_posix(), name, value

    def test_there_are_strings_to_check(self):
        self.assertGreater(len(list(self.strings())), 1000)

    def test_no_bare_apostrophe_or_quote(self):
        bad = []
        for path, name, value in self.strings():
            if value.startswith('"') and value.endswith('"') and len(value) > 1:
                continue
            if re.search(r"(?<!\\)['\"]", value):
                bad.append(f"{path}: {name}")
        self.assertEqual([], bad)

    def test_only_valid_backslash_escapes(self):
        bad = []
        for path, name, value in self.strings():
            if VALID_ESCAPE.sub("", value).count("\\"):
                bad.append(f"{path}: {name}")
        self.assertEqual([], bad)

    def test_no_leftover_placeholder_braces(self):
        bad = [f"{p}: {n}" for p, n, v in self.strings() if re.search(r"\{[A-Za-z_]+\}", v)]
        self.assertEqual([], bad)


if __name__ == "__main__":
    unittest.main()
