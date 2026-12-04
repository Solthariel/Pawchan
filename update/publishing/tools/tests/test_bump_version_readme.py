"""bump_version keeps the README version title and versionCode in step with the prepared release."""
from datetime import date
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bump_version import prepare_release

README = '# Pawchan 0.1.0\n\nAndroid-клиент.\nКод версии Android (`versionCode`): **1**.\n\n## Сборка\n'
NOTES = 'Исправления\n\n- Проверка\n'


class BumpVersionReadmeTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.write('update/publishing/versions.json', {'versions': [{'code': 1, 'name': '0.1.0', 'date': '01.01.2026'}]})
        self.write('update/feed/history-v1.json', {'schema': 1, 'releases': [
            {'code': 1, 'name': '0.1.0', 'date': '01.01.2026', 'notes': 'old'}]})
        self.write('update/publishing/manifest/data-v1.json', {'applications': [{'name': 'client', 'packages': [
            {'version_code': 1, 'version_name': '0.1.0', 'length': 1, 'source': 'old', 'min_sdk': 30}]}]})
        (self.root / 'update/publishing/changelogs/ru').mkdir(parents=True)
        (self.root / 'app/src/main/assets').mkdir(parents=True)
        (self.root / 'README.md').write_text(README, encoding='utf-8')

    def write(self, name, value):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(value) + '\n', encoding='utf-8')

    def test_readme_title_and_code_follow_the_prepared_release(self):
        self.assertEqual(('0.1.1', 2), prepare_release(self.root, 'patch', NOTES, date(2026, 1, 2)))
        text = (self.root / 'README.md').read_text(encoding='utf-8')
        self.assertIn('# Pawchan 0.1.1\n', text)
        self.assertIn('Код версии Android (`versionCode`): **2**.\n', text)
        self.assertEqual(README, text.replace('0.1.1', '0.1.0').replace('**2**', '**1**'))

    def test_unexpected_readme_layout_stops_before_any_write(self):
        (self.root / 'README.md').write_text('# Pawchan\n', encoding='utf-8')
        versions = (self.root / 'update/publishing/versions.json').read_text(encoding='utf-8')
        with self.assertRaises(ValueError):
            prepare_release(self.root, 'patch', NOTES, date(2026, 1, 2))
        self.assertEqual(versions, (self.root / 'update/publishing/versions.json').read_text(encoding='utf-8'))
        self.assertFalse((self.root / 'update/publishing/changelogs/ru/2.txt').exists())
        self.assertEqual('# Pawchan\n', (self.root / 'README.md').read_text(encoding='utf-8'))

    def test_readme_that_already_names_the_new_release_stops_before_any_write(self):
        ahead = README.replace('0.1.0', '0.1.1').replace('**1**', '**2**')
        (self.root / 'README.md').write_text(ahead, encoding='utf-8')
        versions = (self.root / 'update/publishing/versions.json').read_text(encoding='utf-8')
        with self.assertRaisesRegex(ValueError, 'already names 0.1.1'):
            prepare_release(self.root, 'patch', NOTES, date(2026, 1, 2))
        self.assertEqual(versions, (self.root / 'update/publishing/versions.json').read_text(encoding='utf-8'))
        self.assertFalse((self.root / 'update/publishing/changelogs/ru/2.txt').exists())
        self.assertEqual(ahead, (self.root / 'README.md').read_text(encoding='utf-8'))

    def test_half_edited_readme_is_completed(self):
        (self.root / 'README.md').write_text(README.replace('0.1.0', '0.1.1'), encoding='utf-8')
        prepare_release(self.root, 'patch', NOTES, date(2026, 1, 2))
        text = (self.root / 'README.md').read_text(encoding='utf-8')
        self.assertEqual(README.replace('0.1.0', '0.1.1').replace('**1**', '**2**'), text)

    def test_outer_blank_lines_become_one_final_newline(self):
        (self.root / 'README.md').write_bytes(('\n' + README.rstrip('\n')).encode('utf-8'))
        prepare_release(self.root, 'patch', NOTES, date(2026, 1, 2))
        text = (self.root / 'README.md').read_bytes().decode('utf-8')
        self.assertEqual(README.replace('0.1.0', '0.1.1').replace('**1**', '**2**'), text)


if __name__ == '__main__':
    unittest.main()
