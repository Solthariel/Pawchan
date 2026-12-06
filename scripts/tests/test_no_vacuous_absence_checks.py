"""An absence check on a test tag that the app never sets passes forever and guards nothing.

`onNodeWithTag("x").assertDoesNotExist()` is only meaningful while something in src/main can produce "x".
Removed UI keeps such checks green and silently stale, so every checked tag must still exist in the app
(or be set up by the test itself).
"""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
ABSENCE = re.compile(
    r'(?:onNodeWithTag|onAllNodesWithTag)\(\s*"([^"$]+)"[^\n]*\)\s*(?:\n\s*)?\.(?:assertDoesNotExist\(\)|assertCountEquals\(0\))',
)


def sources(kind):
    for path in ROOT.glob(f'**/src/{kind}/**/*.kt'):
        if '/build/' not in path.as_posix():
            yield path, path.read_text(encoding='utf-8')


def app_tags():
    literals, prefixes = set(), set()
    for _, text in sources('main'):
        literals.update(re.findall(r'"([^"\n$]+)"', text))
        prefixes.update(p for p in re.findall(r'"([^"\n$]+)\$', text) if p)
    return literals, prefixes


def vacuous_checks():
    literals, prefixes = app_tags()
    found = []
    for kind in ('androidTest', 'test'):
        for path, text in sources(kind):
            for match in ABSENCE.finditer(text):
                tag = match.group(1)
                if tag in literals or any(tag.startswith(prefix) for prefix in prefixes):
                    continue
                if f'testTag("{tag}")' in text:
                    continue
                line = text.count('\n', 0, match.start()) + 1
                found.append(f'{path.relative_to(ROOT).as_posix()}:{line}: {tag}')
    return found


class NoVacuousAbsenceChecksTest(unittest.TestCase):
    def test_every_absence_check_names_a_tag_the_app_can_still_show(self):
        self.assertEqual([], vacuous_checks())

    def test_the_scanner_sees_a_vacuous_check(self):
        text = 'compose.onNodeWithTag("gone-button").assertDoesNotExist()'
        self.assertEqual(['gone-button'], [m.group(1) for m in ABSENCE.finditer(text)])
        chained = 'compose\n    .onNodeWithTag("x", useUnmergedTree = true)\n    .assertDoesNotExist()'
        self.assertEqual(['x'], [m.group(1) for m in ABSENCE.finditer(chained)])


if __name__ == '__main__':
    unittest.main()
