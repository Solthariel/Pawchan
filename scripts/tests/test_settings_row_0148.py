"""Static restoration guards, not a substitute for the Android runtime tests."""
from pathlib import Path
import hashlib
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SettingsRowRestorationTests(unittest.TestCase):
    def test_row_is_the_0148_implementation_with_a_one_line_summary(self):
        source = (ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsComponents.kt').read_text()
        start = source.index('@Composable\ninternal fun SettingsRow(')
        end = source.index('@Composable\nprivate fun ChoiceRow(', start)
        row = source[start:end]
        self.assertIn('Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)', row)
        actual = hashlib.sha256(row.encode()).hexdigest()
        self.assertEqual('b4da74f3ac2ec129f914c77c5dc42d2551d1827bbcaae0ec92bb60815fce8aec', actual)

    def test_original_0148_layout_assertions_are_preserved(self):
        path = ROOT / 'app/src/androidTest/kotlin/com/solthariel/pawchan/SettingsLayoutRuntimeTest.kt'
        normalized = path.read_text(encoding='utf-8-sig').replace('\r\n', '\n').encode()
        # The geometry test reads individual text nodes instead of ListItem's merged semantics.
        self.assertEqual('fbebe97e8d217312e75aae02785f7364d7a8cc3c53ffb2840ad41c88c4bfea1a', hashlib.sha256(normalized).hexdigest())


if __name__ == '__main__':
    unittest.main()
