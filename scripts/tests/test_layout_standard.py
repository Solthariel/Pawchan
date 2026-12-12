"""Patch 68: look rules from AGENTS.md "Внешний вид" that a script can hold.

The shared sizes named in the rules exist with the written values, and no new horizontal divider appears outside
the standard: none (full width), 16 dp on both sides (list with screen edges), or 56 dp start after a row icon.
Old exceptions are listed here; fixing one means removing it from the list.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ('app/src/main', 'core/ui/src/main', 'feature')
STANDARD = {
    'HorizontalDivider()',
    'HorizontalDivider(Modifier.padding(horizontal = 16.dp))',
    'HorizontalDivider(Modifier.padding(horizontal = SETTINGS_ROW_EDGE))',
    'HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp))',
}
KNOWN = {
    'app/src/main/kotlin/com/solthariel/pawchan/settings/UsageStatisticsControls.kt': [
        'HorizontalDivider(Modifier.padding(vertical = 4.dp))',
    ],
    'app/src/main/kotlin/com/solthariel/pawchan/arhivach/ArchivePageMenu.kt': [
        'HorizontalDivider(Modifier.padding(vertical = 4.dp))',
    ],
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ChangelogList.kt': ['CUSTOM'],
}


def calls(text):
    for match in re.finditer(r'\bHorizontalDivider\(', text):
        depth, end = 0, match.end() - 1
        for end in range(match.end() - 1, len(text)):
            depth += {'(': 1, ')': -1}.get(text[end], 0)
            if depth == 0:
                break
        yield ' '.join(text[match.start():end + 1].split()).replace('( ', '(').replace(', )', ')')


def dividers():
    found = {}
    for source in SOURCES:
        for path in sorted((ROOT / source).rglob('*.kt')):
            if '/build/' in path.as_posix():
                continue
            for call in calls(path.read_text(encoding='utf-8')):
                if call not in STANDARD:
                    relative = path.relative_to(ROOT).as_posix()
                    found.setdefault(relative, []).append(call)
    return found


class LayoutStandardTest(unittest.TestCase):
    def test_no_divider_outside_the_standard_except_the_known_old_ones(self):
        found = dividers()
        normalized = {path: ['CUSTOM'] if path.endswith('ChangelogList.kt') else values for path, values in found.items()}
        self.assertEqual(KNOWN, normalized)

    def test_shared_sizes_named_in_the_rules_have_the_written_values(self):
        core = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui'
        spacing = (core / 'UiSpacing.kt').read_text(encoding='utf-8')
        for name, value in (('extraSmall', 4), ('small', 8), ('medium', 12), ('large', 16)):
            self.assertIn(f'val {name} = {value}.dp', spacing)
        dimensions = (core / 'AppDimensions.kt').read_text(encoding='utf-8')
        self.assertIn('val APP_TOOLBAR_ICON_SIZE = 24.dp', dimensions)
        self.assertIn('val APP_TOOLBAR_HORIZONTAL_INSET = 4.dp', dimensions)
        rows = (ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/threads/ThreadsRows.kt').read_text(encoding='utf-8')
        self.assertIn('internal val THREADS_EDGE = 16.dp', rows)
        preview = (ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/threads/ThreadPreviewContext.kt').read_text(
            encoding='utf-8')
        self.assertIn('internal val THREAD_PREVIEW_SIZE = 32.dp', preview)
        bar = (core / 'PawchanFastScrollbar.kt').read_text(encoding='utf-8')
        self.assertIn('val FAST_SCROLL_BAR_WIDTH = 8.dp', bar)

    def test_the_rules_are_written_down(self):
        agents = ' '.join((ROOT / 'AGENTS.md').read_text(encoding='utf-8').split())
        for phrase in ('## Внешний вид: отступы, размеры, выравнивание', 'Содержимое экрана начинается в 16 dp от края',
                       'Левый и правый отступы одного элемента равны', 'Значки одного ряда или панели одного размера',
                       'поле нажатия всё равно не меньше 48 dp', 'Ничего не налезает', 'поиск начинается с 1/N',
                       'Варианты выбора идут по возрастанию', 'по умолчанию выключено',
                       'ищем все такие же на других экранах и правим их вместе',
                       'Исправление бага не меняет то, что работало', 'Известные несоответствия'):
            self.assertIn(phrase, agents)


    def test_the_middle_dot_is_the_owners_list_separator_not_a_banned_one(self):
        contract = ' '.join((ROOT / 'docs/contracts/UI_BEHAVIOR.md').read_text(encoding='utf-8').split())
        self.assertNotIn('не используется разделитель U+00B7', contract)
        self.assertIn('перечисления разделяются « · » (U+00B7 с пробелами по бокам)', contract)
        agents = ' '.join((ROOT / 'AGENTS.md').read_text(encoding='utf-8').split())
        self.assertIn('Перечисления в собственных подписях разделяются « · »', agents)
        self.assertNotIn('«·» (U+00B7) запрещён', agents)


if __name__ == '__main__':
    unittest.main()
