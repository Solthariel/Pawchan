"""Patch 59: the title of every popup window is centered. A standing rule of the project owner."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
COMPOSER = 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/'
THREAD = 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/'
CORE = 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/'
OWN_TITLES = (
    APP + 'settings/ProxyCheckDialog.kt',
    APP + 'archive/ArhivachSubmitDialog.kt',
    COMPOSER + 'AttachmentReencodingDialog.kt',
    COMPOSER + 'ComposerFieldsDialog.kt',
    COMPOSER + 'AttachmentRenameDialog.kt',
    THREAD + 'ThreadAppearanceDialog.kt',
    THREAD + 'ThreadReportDialog.kt',
    'core/media/src/main/kotlin/com/solthariel/pawchan/media/metadata/MediaMetadataDialog.kt',
)


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class DialogTitlesCenteredTests(unittest.TestCase):
    def test_the_rule_is_written_down(self):
        agents = ' '.join(text('AGENTS.md').split())
        self.assertIn('Заголовок любого всплывающего окна и диалога всегда стоит по центру, без исключений', agents)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('Заголовок любого всплывающего окна и диалога стоит по центру, без исключений', contract)
        self.assertNotIn('Заголовки диалогов стоят слева', contract)

    def test_the_common_alert_dialog_centers_its_title(self):
        source = text(CORE + 'AppAlertDialog.kt')
        self.assertIn('title?.let { CenteredAlertTitle(it) }', source)
        self.assertIn('copy(textAlign = TextAlign.Center)', source)

    def test_dialogs_with_their_own_title_center_it(self):
        for path in OWN_TITLES:
            source = text(path)
            self.assertIn('textAlign = TextAlign.Center', source, path)
            self.assertNotIn('TextAlign.Start', source, path)

    def test_the_inset_titles_are_gone(self):
        settings = text(APP + 'settings/SettingsComponents.kt')
        self.assertIn('internal fun CenteredDialogTitle(text: String)', settings)
        for path in ROOT.rglob('*.kt'):
            if {'build', '.git'} & set(path.parts):
                continue
            source = path.read_text(encoding='utf-8')
            for old in ('InsetDialogTitle', 'RadioDialogTitle', 'INSET_DIALOG_TITLE_TAG'):
                self.assertNotIn(old, source, f'{path.name}: {old}')

    def test_the_device_tests_pin_the_center(self):
        choice = text('app/src/androidTest/kotlin/com/solthariel/pawchan/SettingsChoiceDialogRuntimeTest.kt')
        self.assertIn('fun theTitleOfAChoiceDialogIsCentered()', choice)
        self.assertIn('fun aTitleOverListRowsIsCentered()', choice)


if __name__ == '__main__':
    unittest.main()
