"""Every switch, checkbox, radio, chip and selectable row in the app must be registered with its behaviour test.

A new control that nobody registered fails here, so it cannot reach a build without a test being named for it.
A registered test file must exist and must actually press or read the control (click or on/off/selected state).
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SKIPPED_PARTS = {'build', '.gradle', '.kotlin', 'test', 'androidTest'}
CONTROL = re.compile(
    r'(?<![\w])(?:Checkbox|TriStateCheckbox|RadioButton|FilterChip|IconToggleButton|Switch|SegmentedButton|'
    r'CompactSwitch)\s*\(|(?<![\w])(?:toggleable|triStateToggleable|selectable)\s*\('
)
DECLARATION = re.compile(r'\bfun\s+\w*(?:Checkbox|RadioButton|FilterChip|Switch|toggleable|selectable)')
BEHAVIOUR_MARKERS = (
    'performClick', 'assertIsOn', 'assertIsOff', 'assertIsSelected', 'isToggleable', 'isSelectable',
    'performTouchInput', 'onChange',
)

# main source file -> (number of controls in it, test file that exercises them; None means a known gap)
REGISTRY = {
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/DialogRows.kt': (4, 'DialogRowsRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/boards/BoardsCategoryChips.kt': (1, 'BoardsCategoryChipsRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogOverflowMenu.kt': (1, 'BoardMenuRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogScreen.kt': (1, None),
    'app/src/main/kotlin/com/solthariel/pawchan/navigation/chrome/AppBottomItemState.kt': (
        1, 'AppBottomNavigationRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/BackupPasswordDialog.kt': (
        1, 'BackupPasswordDialogRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/BackupSelectionDialog.kt': (2, 'SettingsLayoutRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ContentFilterEditorFields.kt': (
        2, 'ContentFilterPointHidingRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ContentFilterRuleRow.kt': (
        2, 'ContentFilterRuleRowRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/CookieEntry.kt': (1, 'CookiesRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ProxyCatalogSettings.kt': (1, 'ProxySettingsRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ProxyEditorFields.kt': (2, 'PolishedSettingsRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsComponents.kt': (
        1, 'SettingsControlsMatrixRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsToggleRow.kt': (
        1, 'SettingsControlsMatrixRuntimeTest.kt',
    ),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ThreadsTabsSettings.kt': (1, 'ThreadsTabsRuntimeTest.kt'),
    'app/src/main/kotlin/com/solthariel/pawchan/settings/UsageStatisticsControls.kt': (
        1, 'UsageStatisticsMenuRuntimeTest.kt',
    ),
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaContextMenu.kt': (1, 'MediaDecoderToggleRuntimeTest.kt'),
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/UiOutlinedChoice.kt': (
        1, 'UiOutlinedChoiceContrastRuntimeTest.kt',
    ),
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/AttachmentOptionTile.kt': (
        1, 'AttachmentApplyReopenUiTest.kt',
    ),
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/AttachmentRenameActions.kt': (
        1, 'AttachmentRenameActionsRuntimeTest.kt',
    ),
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerPostingOptions.kt': (
        1, 'ComposerPostingOptionsUiTest.kt',
    ),
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostMenuContent.kt': (1, 'PostMenuUiTest.kt'),
}
MAX_KNOWN_GAPS = 1


def controls_in(path):
    text = path.read_text(encoding='utf-8')
    lines = text.split('\n')
    count = 0
    for match in CONTROL.finditer(text):
        line = lines[text[:match.start()].count('\n')].strip()
        if DECLARATION.search(line) or line.startswith(('import', '//', '*')):
            continue
        count += 1
    return count


def main_sources():
    for path in ROOT.rglob('*.kt'):
        if SKIPPED_PARTS.isdisjoint(path.relative_to(ROOT).parts):
            yield path


def test_files():
    return {path.name: path for path in ROOT.rglob('*.kt') if {'test', 'androidTest'} & set(path.parts)}


class ToggleControlsRegistryTests(unittest.TestCase):
    def test_every_control_in_the_app_is_registered(self):
        found = {}
        for path in main_sources():
            count = controls_in(path)
            if count:
                found[path.relative_to(ROOT).as_posix()] = count
        unregistered = sorted(set(found) - set(REGISTRY))
        self.assertEqual([], unregistered, 'register new controls with a behaviour test')
        wrong_counts = {k: (v[0], found.get(k, 0)) for k, v in REGISTRY.items() if found.get(k, 0) != v[0]}
        self.assertEqual({}, wrong_counts, 'a control was added or removed: update the registry and its test')

    def test_registered_tests_exist_and_really_press_or_read_a_control(self):
        tests = test_files()
        problems = []
        for source, (_, test) in REGISTRY.items():
            if test is None:
                continue
            if test not in tests:
                problems.append(f'{source}: test {test} does not exist')
                continue
            body = tests[test].read_text(encoding='utf-8')
            if not any(marker in body for marker in BEHAVIOUR_MARKERS):
                problems.append(f'{source}: {test} never presses or reads a control')
        self.assertEqual([], problems)

    def test_known_gaps_never_grow(self):
        gaps = [source for source, (_, test) in REGISTRY.items() if test is None]
        self.assertLessEqual(len(gaps), MAX_KNOWN_GAPS, gaps)


if __name__ == '__main__':
    unittest.main()
