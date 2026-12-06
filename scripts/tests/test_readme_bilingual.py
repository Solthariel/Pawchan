"""Keep language links and hidden release metadata compatible with publishing."""
from pathlib import Path
import json
import sys
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'update/publishing/tools'))
from bump_version import next_version, readme_for


class BilingualReadmeTest(unittest.TestCase):
    def test_language_switches_and_images_point_to_existing_files(self):
        russian = (ROOT / 'README.md').read_text(encoding='utf-8')
        english = (ROOT / 'README.en.md').read_text(encoding='utf-8')
        self.assertIn('[English](README.en.md)', russian)
        self.assertIn('[Русский](README.md)', english)
        for text in (russian, english):
            for image in ('icon-dark.png', 'icon-light.png'):
                self.assertIn(f'docs/screenshots/{image}#gh-', text)
                self.assertTrue((ROOT / 'docs/screenshots' / image).is_file())
            self.assertEqual(2, text.count('width="60" height="60"'))
            self.assertNotIn('<sub>', text)

    def test_release_updates_hidden_version_and_title(self):
        russian = (ROOT / 'README.md').read_text(encoding='utf-8')
        metadata = json.loads((ROOT / 'update/publishing/versions.json').read_text(encoding='utf-8'))
        current = metadata['versions'][-1]
        code = current['code']
        next_name = next_version(current['name'], 'patch')
        self.assertIn(f'<!--\nКод версии Android (`versionCode`): **{code}**.\n-->', russian)
        updated = readme_for(russian, next_name, code + 1)
        self.assertIn(f'# Pawchan {next_name}\n', updated)
        self.assertIn(f'<!--\nКод версии Android (`versionCode`): **{code + 1}**.\n-->', updated)
        self.assertNotIn(f'<!--\nКод версии Android (`versionCode`): **{code}**.\n-->', updated)



if __name__ == '__main__':
    unittest.main()
