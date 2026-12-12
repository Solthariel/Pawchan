import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LIMIT = 120
RAW = re.compile(r'"""[\s\S]*?"""')


def checked_sources():
    for path in ROOT.rglob("*.kt"):
        parts = path.relative_to(ROOT).parts
        if "build" in parts or ".gradle" in parts:
            continue
        rel = "/".join(parts)
        if "/src/main/" in rel or "/src/test/" in rel or "/src/benchmark/" in rel:
            yield path


def long_lines(text):
    # Detekt MaxLineLength skips raw strings, imports and package lines, but not comments.
    blanked = RAW.sub(lambda m: "\n" * m.group(0).count("\n"), text)
    for number, line in enumerate(blanked.split("\n"), 1):
        if line.startswith(("import ", "package ")):
            continue
        if len(line) > LIMIT:
            yield number, len(line)


class KotlinLineLengthTests(unittest.TestCase):
    def test_no_detekt_checked_line_is_longer_than_120_characters(self):
        offenders = []
        for path in checked_sources():
            for number, length in long_lines(path.read_text(encoding="utf-8")):
                offenders.append(f"{path.relative_to(ROOT)}:{number} ({length})")
        self.assertEqual([], offenders)

    def test_the_check_counts_characters_not_bytes(self):
        self.assertEqual([(1, 121)], list(long_lines("ж" * 121)))
        self.assertEqual([], list(long_lines("ж" * 120)))


if __name__ == "__main__":
    unittest.main()
