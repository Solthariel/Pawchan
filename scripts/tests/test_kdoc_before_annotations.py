import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ANNOTATION = re.compile(r"^\s*@[A-Za-z][\w.]*(\(.*\))?\s*$")


def kdoc_after_annotation(text):
    """ktlint: KDoc стоит над аннотациями, а не между аннотацией и функцией (annotation-spacing, kdoc)."""
    lines = text.split("\n")
    return [index + 1 for index in range(1, len(lines))
            if lines[index].lstrip().startswith("/**") and ANNOTATION.match(lines[index - 1])]


class KdocBeforeAnnotationsTests(unittest.TestCase):
    def test_the_check_sees_a_kdoc_under_an_annotation(self):
        self.assertEqual([2], kdoc_after_annotation("    @Test\n    /** a */\n    fun a() {}\n"))
        self.assertEqual([], kdoc_after_annotation("    /** a */\n    @Test\n    fun a() {}\n"))

    def test_no_kotlin_file_puts_a_kdoc_under_an_annotation(self):
        found = []
        for path in ROOT.rglob("*.kt"):
            if "build" in path.parts or ".git" in path.parts:
                continue
            for line in kdoc_after_annotation(path.read_text(encoding="utf-8")):
                found.append(f"{path.relative_to(ROOT)}:{line}")
        self.assertEqual([], found)


if __name__ == "__main__":
    unittest.main()
