"""Every menu item carries an icon. Without one it is allowed only from the known list below.

The list holds «Назад» rows (they show the back arrow instead), the flag rows of the advanced search and the copy
file menu, which lists files by name. A new icon-less ThreadMenuItem or ActionMenuItem fails here.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
NAMES = ('ThreadMenuItem', 'ActionMenuItem')
ALLOWED = {
    'app/src/main/kotlin/com/solthariel/pawchan/copyfiles/CopyFileDialogs.kt': [
        'copyDocumentLabel(document', 'res.getString(L.ui_open)', 'res.getString(L.ui_share)',
        'res.getString(L.ui_show_copies)',
    ],
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaContextMenu.kt': ['res.getString(L.ui_back)'],
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostMenuDialog.kt': ['res.getString(L.ui_back)'],
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadOverflowMenu.kt': [
        'res.getString(L.ui_back)', 'res.getString(flag.title)', 'res.getString(L.ui_back)',
    ],
}


def calls(text, name):
    for match in re.finditer(r'(?<![\w.])' + name + r'\(', text):
        if text[max(0, match.start() - 4):match.start()].endswith('fun '):
            continue
        index, depth = match.end(), 1
        while depth and index < len(text):
            if text[index] in '([{':
                depth += 1
            elif text[index] in ')]}':
                depth -= 1
            index += 1
        yield text[match.end():index - 1]


def iconless():
    found = {}
    for path in sorted(ROOT.glob('**/src/main/**/*.kt')):
        if '/build/' in path.as_posix():
            continue
        text = path.read_text(encoding='utf-8')
        for name in NAMES:
            for args in calls(text, name):
                if re.search(r'\bicon\s*=', args):
                    continue
                first = args.strip().split(',')[0].strip()[:70]
                found.setdefault(path.relative_to(ROOT).as_posix(), []).append(first)
    return found


class MenuItemIconsTest(unittest.TestCase):
    def test_only_known_menu_items_go_without_an_icon(self):
        found = iconless()
        extra = {
            path: sorted(set(items) - set(ALLOWED.get(path, []))) or items
            for path, items in found.items()
            if sorted(items) != sorted(ALLOWED.get(path, []))
            and not set(items) <= set(ALLOWED.get(path, []))
        }
        self.assertEqual({}, extra)
        for path, items in found.items():
            self.assertLessEqual(len(items), len(ALLOWED[path]), path)

    def test_the_scan_sees_real_calls(self):
        self.assertIn('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadOverflowMenu.kt', iconless())


if __name__ == '__main__':
    unittest.main()
