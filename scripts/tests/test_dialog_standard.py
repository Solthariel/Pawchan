"""Patch 60: one standard for every popup window (title, visible content edges, buttons). A rule of the owner."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
CORE = 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/'
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
WINDOW = re.compile(r'(?<![\w.])(?:AppDialog|ModalWindow|FullScreenModalWindow|Dialog)\s*\(')
DECLARED = re.compile(r'fun\s+(?:AppDialog|ModalWindow|FullScreenModalWindow)\s*\(')
# Every file that builds a window frame itself. A new one must be checked against the standard and added here;
# ordinary windows use AppAlertDialog / AppAlertDialogWithNeutral / AppMenuDialog and are not listed.
WINDOW_FRAMES = {
    'app/src/main/kotlin/com/solthariel/pawchan/archive/ArhivachSubmitDialog.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogAttachmentPicker.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/navigation/ThreadsDrawer.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/AboutDetails.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ChangelogDialog.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ContentFilterEditorWindow.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/LicenseSettings.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ProxyCatalogEditor.kt',
    'app/src/main/kotlin/com/solthariel/pawchan/settings/ProxyCheckDialog.kt',
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaContentHost.kt',
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaContextMenu.kt',
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaGallery.kt',
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/metadata/MediaMetadataDialog.kt',
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/AppAlertDialog.kt',
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/AppMenuDialog.kt',
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/ModalWindow.kt',
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostStateMarkersDialog.kt',
    'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/StableKeyboardDialog.kt',
    'feature/applock/src/main/kotlin/com/solthariel/pawchan/security/AppLockHost.kt',
    'feature/applock/src/main/kotlin/com/solthariel/pawchan/security/AppLockSettings.kt',
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/AttachmentFixedDialog.kt',
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/AttachmentReencodingDialog.kt',
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerAttachmentViewer.kt',
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerFullScreenHost.kt',
    'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerModal.kt',
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostLinkMenu.kt',
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostMenuDialog.kt',
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAppearanceDialog.kt',
    'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadReportDialog.kt',
}


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


def main_sources():
    for path in sorted(ROOT.glob('*/**/src/main/kotlin/**/*.kt')):
        if {'build', '.git'} & set(path.parts):
            continue
        yield path, path.read_text(encoding='utf-8')


class DialogStandardTests(unittest.TestCase):
    def test_the_standard_is_written_into_the_rules(self):
        agents = ' '.join(text('AGENTS.md').split())
        for phrase in (
            'Все всплывающие окна собираются по одному стандарту',
            'край содержимого стоит ровно на 24 dp от края окна слева и справа',
            'DialogChoiceRow, DialogSwitchRow, DialogTrailingIcons',
            'scripts/tests/test_dialog_standard.py',
        ):
            self.assertIn(phrase, agents)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('Содержимое любого всплывающего окна стоит на одних краях', contract)

    def test_no_new_window_frame_appears_unchecked(self):
        found = set()
        for path, source in main_sources():
            if WINDOW.search(DECLARED.sub('', source)):
                found.add(path.relative_to(ROOT).as_posix())
        self.assertEqual(set(), found - WINDOW_FRAMES, 'build the window on AppAlertDialog/AppMenuDialog or check it')
        self.assertEqual(set(), WINDOW_FRAMES - found, 'a listed frame is gone: drop it from the list')

    def test_the_rows_keep_their_visible_edges(self):
        rows = text(CORE + 'DialogRows.kt')
        self.assertIn('Modifier.size(CONTROL_CELL).offset(x = -CONTROL_FIELD)', rows)
        self.assertIn('val DIALOG_CONTROL_TEXT_START = DIALOG_CONTROL_SIZE + DIALOG_CONTROL_GAP', rows)
        self.assertIn('modifier.offset(x = outside)', rows)
        self.assertIn('ICON_BUTTON_FIELD + (lastIcon?.glyphInset()?.end ?: 0f).dp', rows)
        self.assertIn('CompactSwitch(checked, Modifier.offset(x = SWITCH_TRACK_FIELD))', rows)

    def test_radio_rings_live_only_in_the_common_row(self):
        allowed = {CORE + 'DialogRows.kt', APP + 'catalog/CatalogOverflowMenu.kt'}  # the latter is a dropdown menu
        found = {p.relative_to(ROOT).as_posix() for p, s in main_sources() if re.search(r'\bRadioButton\s*\(', s)}
        self.assertEqual(set(), found - allowed)

    def test_windows_use_the_common_rows(self):
        self.assertIn('DialogChoiceRow(option, index == item.selected', text(APP + 'settings/SettingsComponents.kt'))
        self.assertIn('DialogChoiceRow(modelLabel(palette.paletteLabel())', text(APP + 'settings/PaletteChoiceList.kt'))
        keyboard = text(APP + 'settings/KeyboardSettings.kt')
        self.assertIn('DialogSwitchRow(label, checked, change)', keyboard)
        self.assertNotIn('toggleState = checked', keyboard)
        self.assertIn('DialogTrailingIcons(lastIcon = UiIconKind.DOWN) {', text(APP + 'settings/ReorderRows.kt'))
        for name in ('copyfiles/CopyFileDialogs.kt', 'copyfiles/ZipDocumentRow.kt'):
            self.assertIn('DialogTrailingIcons(lastIcon = UiIconKind.MORE) {', text(APP + name), name)

    def test_own_frames_use_the_common_tokens(self):
        for path in ('feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerModal.kt',
                     APP + 'settings/ProxyCheckDialog.kt'):
            source = text(path)
            self.assertIn('.padding(AppDialogStyle.screenPadding)', source, path)
            self.assertIn('.widthIn(max = AppDialogStyle.maxWidth)', source, path)
        self.assertIn('padding(AppDialogStyle.contentPadding)', text(APP + 'settings/ProxyCheckDialog.kt'))
        for path in sorted(WINDOW_FRAMES):
            self.assertNotIn('widthIn(max = 480.dp)', text(path), path)

    def test_menu_windows_share_the_edges_and_center_the_title(self):
        menu = text(CORE + 'AppMenuDialog.kt')
        self.assertIn('.padding(horizontal = APP_MENU_TITLE_START, vertical = 8.dp)', menu)
        self.assertIn('textAlign = TextAlign.Center', menu)
        link = text('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostLinkMenu.kt')
        self.assertIn('Column(Modifier.verticalScroll(rememberScrollState()).padding(8.dp))', link)

    def test_the_device_tests_pin_the_edges(self):
        device = text('core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/DialogRowsRuntimeTest.kt')
        for name in ('theChoiceRowStartsOnTheContentEdgeAndItsLabelFollowsTheVisibleRing',
                     'theVisibleEdgeOfTheLastIconSitsOnTheRightEdgeOfTheContent', 'theSwitchRowTogglesByTheWholeRow'):
            self.assertIn(f'fun {name}()', device)
        menu = text('core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/AppMenuTitleRuntimeTest.kt')
        self.assertIn('fun titleIsCenteredBetweenEqualFields()', menu)
        self.assertNotIn('titleStartsAtTheLeft', menu)


if __name__ == '__main__':
    unittest.main()
