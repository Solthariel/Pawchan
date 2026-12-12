"""Функции медиамодуля, которые зовут composable resolvedMediaUrl, сами помечены @Composable: иначе модуль не соберётся."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MEDIA = ROOT / 'core/media/src/main/kotlin'
PAGES = MEDIA / 'com/solthariel/pawchan/media/ViewerImagePages.kt'
FUN = re.compile(r'^[ \t]*(?:(?:private|internal|public|inline|override)\s+)*fun\s+(?:[\w.<>?]+\.)?(\w+)\s*\(', re.M)


class MediaComposableCallersTest(unittest.TestCase):
    def test_every_caller_of_resolved_media_url_is_composable(self):
        bad = []
        for path in sorted(MEDIA.rglob('*.kt')):
            source = path.read_text(encoding='utf-8')
            starts = list(FUN.finditer(source))
            for index, match in enumerate(starts):
                end = starts[index + 1].start() if index + 1 < len(starts) else len(source)
                if match.group(1) == 'resolvedMediaUrl' or 'resolvedMediaUrl(' not in source[match.end():end]:
                    continue
                head = [line.strip() for line in source[:match.start()].split('\n')[-4:]]
                if not any(line.startswith('@Composable') for line in head):
                    bad.append(f'{path.relative_to(ROOT)}: {match.group(1)}')
        self.assertEqual([], bad, 'a plain function cannot call the composable resolvedMediaUrl')

    def test_the_decode_sizes_helper_is_composable(self):
        self.assertIn('@Composable\nprivate fun viewerDecodeSizes(', PAGES.read_text(encoding='utf-8'))


if __name__ == '__main__':
    unittest.main()
