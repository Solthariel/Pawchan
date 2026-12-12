"""The line threshold of a collapsed opening post is one constant, not a setting.

The slider "Строк до сворачивания" (settings) and "Сворачивать после" (thread appearance dialog) are gone. The
opening post folds after `POST_COLLAPSE_LINES` lines everywhere (thread and archive), replies never fold. A setting
that is read from the store, kept in thread memory or passed through `PostDisplayPreferences` brings the second
source of truth back, so none of those names may return to production code.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SKIPPED_PARTS = ('/build/', '/.gradle/', '/.kotlin/', '/.git/', '/src/test/', '/src/androidTest/')
REMOVED = re.compile(
    r'collapseLines|NO_COLLAPSE|NO_POST_COLLAPSE|MIN_COLLAPSE_LINES|DEFAULT_COLLAPSE_LINES|'
    r'DEFAULT_POST_COLLAPSE_LINES|DEFAULT_THREAD_MAX_LINES|ui_collapse_after_lines|ui_do_not_collapse|'
    r'ui_lines_before_collapsing'
)
CORE = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostDisplayPreferences.kt'
STORE = ROOT / 'data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/AppSettingsStore.kt'


def production_files(suffixes=('.kt', '.xml')):
    for path in ROOT.rglob('*'):
        text = path.as_posix()
        if path.suffix in suffixes and not any(part in text for part in SKIPPED_PARTS) and path.is_file():
            yield path


class PostCollapseIsFixedTest(unittest.TestCase):
    def test_removed_setting_names_do_not_return(self):
        offenders = [
            path.relative_to(ROOT).as_posix()
            for path in production_files()
            if REMOVED.search(path.read_text(encoding='utf-8'))
        ]
        self.assertEqual([], offenders)

    def test_threshold_is_one_constant_of_twenty_lines(self):
        text = CORE.read_text(encoding='utf-8')
        self.assertRegex(text, r'const val POST_COLLAPSE_LINES = 20\b')
        definitions = [
            path.relative_to(ROOT).as_posix()
            for path in production_files(('.kt',))
            if re.search(r'const val POST_COLLAPSE_LINES\b', path.read_text(encoding='utf-8'))
        ]
        self.assertEqual([CORE.relative_to(ROOT).as_posix()], definitions)

    def test_thread_and_archive_use_the_same_rule(self):
        for relative in (
            'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadPostCard.kt',
            'app/src/main/kotlin/com/solthariel/pawchan/arhivach/ArchiveBrowseContent.kt',
        ):
            with self.subTest(relative):
                self.assertIn('postCollapseMaxLines(', (ROOT / relative).read_text(encoding='utf-8'))

    def test_store_erases_the_old_key_instead_of_keeping_it_forever(self):
        text = STORE.read_text(encoding='utf-8')
        self.assertIn('LEGACY_COLLAPSE_LINES = intPreferencesKey("app_collapse_lines")', text)
        self.assertIn('remove(LEGACY_COLLAPSE_LINES)', text)

    def test_scanner_sees_the_files(self):
        self.assertGreater(sum(1 for _ in production_files()), 500)


if __name__ == '__main__':
    unittest.main()
