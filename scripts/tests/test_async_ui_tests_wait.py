"""A device test that feeds a screen prepared on Dispatchers.Default must wait for it before asserting.

`rememberLookupContent` prepares the board panel off the main thread; the Compose test clock does not wait for that,
so `assertIsDisplayed` right after a data change passes or fails by timing. Every change needs its own `waitUntil`.
"""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
TEST = ROOT / 'app/src/androidTest/kotlin/com/solthariel/pawchan/BoardLookupRuntimeTest.kt'
CHANGE = re.compile(r'runOnIdle \{ data\.value = ')


def test_bodies(text):
    parts = re.split(r'\n    @Test\n', text)
    return parts[1:]


def unguarded_tests(text):
    found = []
    for body in test_bodies(text):
        uses_default_dispatcher = re.search(r'rememberLookupContent\((?:(?!dispatcher =)[^\n])*\)', body)
        if not uses_default_dispatcher or 'dispatcher = ' in body:
            continue
        changes = len(CHANGE.findall(body))
        if body.count('waitUntil(') < changes:
            found.append(re.search(r'fun (\w+)', body).group(1))
    return found


class AsyncUiTestsWaitTest(unittest.TestCase):
    def test_every_data_change_that_the_panel_prepares_asynchronously_is_awaited(self):
        self.assertEqual([], unguarded_tests(TEST.read_text(encoding='utf-8')))

    def test_the_scanner_sees_a_missing_wait(self):
        racy = (
            '\n    @Test\n    fun racy() {\n'
            '        val p = rememberLookupContent(source, board("f0"), "").value\n'
            '        compose.runOnIdle { data.value = source() }\n'
            '        compose.onNodeWithTag("x").assertIsDisplayed()\n    }\n'
        )
        self.assertEqual(['racy'], unguarded_tests(racy))
        waited = racy.replace('        compose.onNodeWithTag', '        compose.waitUntil(5_000) { true }\n        compose.onNodeWithTag')
        self.assertEqual([], unguarded_tests(waited))


if __name__ == '__main__':
    unittest.main()
