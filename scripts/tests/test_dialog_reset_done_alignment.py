"""«Сбросить» и «Готово» в диалогах стоят одинаково: сброс слева вровень с содержимым, «Готово» справа."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = 'app/src/main/kotlin/com/solthariel/pawchan/settings/'
RESET_DIALOGS = ('BottomBarOrderSettings.kt', 'ThreadsTabsSettings.kt', 'ForumsSettings.kt',
                 'ContentFilterStatisticsDialog.kt')


def text(relative):
    return (ROOT / relative).read_text(encoding='utf-8')


class DialogResetDoneAlignmentTest(unittest.TestCase):
    def test_the_neutral_button_text_starts_at_the_content_edge(self):
        button = text('core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/DialogNeutralButton.kt')
        self.assertIn('PaddingValues(start = 0.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)', button)
        self.assertIn('contentPadding = NEUTRAL_BUTTON_PADDING', button)

    def test_the_dialog_with_a_neutral_action_puts_it_in_the_dialog_actions_row(self):
        dialog = text('core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/AppAlertDialog.kt')
        self.assertIn('fun AppAlertDialogWithNeutral(', dialog)
        self.assertIn('DialogActions(buttons.confirm, buttons.dismiss, buttons.neutral)', dialog)
        plain = dialog[dialog.index('fun AppAlertDialog('):dialog.index('fun AppAlertDialogWithNeutral(')]
        self.assertNotIn('neutralButton', plain)

    def test_every_reset_that_changes_the_dialog_content_is_a_neutral_button(self):
        for name in RESET_DIALOGS:
            source = text(SETTINGS + name)
            self.assertIn('AppAlertDialogWithNeutral(', source, name)
            self.assertIn('neutralButton = {', source, name)
            self.assertIn('DialogNeutralButton(', source, name)
            self.assertNotIn('dismissButton', source.split('neutralButton')[0].split('AppAlertDialogWithNeutral(')[-1],
                             name)
            self.assertNotRegex(source, r'TextButton\([^)]*\)\s*\{\s*Text\(res\.getString\(L\.ui_reset\)\)',
                                name)

    def test_the_reencode_dialog_uses_the_same_neutral_button(self):
        source = text('feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/'
                      'AttachmentReencodingActions.kt')
        self.assertIn('DialogNeutralButton(', source)
        self.assertNotRegex(source, r'TextButton\(\s*enabled = enabled,\s*onClick = onReset')

    def test_a_reset_that_confirms_stays_next_to_cancel(self):
        usage = text(SETTINGS + 'UsageStatisticsControls.kt')
        self.assertIn('confirmButton = { TextButton(onClick = confirm) { Text(res.getString(L.ui_reset)) } }', usage)
        proxy = text(SETTINGS + 'ProxyCatalogSettings.kt')
        self.assertIn('}) { Text(res.getString(L.ui_reset)) }', proxy)

    def test_done_in_the_fields_dialog_sits_at_the_right_like_everywhere(self):
        source = text('feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerFieldsDialog.kt')
        self.assertIn('DialogActions(confirm = { TextButton(onClick = onDismiss) { Text(res.getString(L.ui_done)) } })',
                      source)
        self.assertNotRegex(source, r'TextButton\(onClick = onDismiss, modifier = Modifier\.fillMaxWidth\(\)\)')

    def test_the_runtime_test_checks_the_three_reorder_dialogs(self):
        source = text('app/src/androidTest/kotlin/com/solthariel/pawchan/DialogButtonsAlignmentRuntimeTest.kt')
        for name in ('buttonOrderDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight',
                     'threadsTabsDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight',
                     'forumsDialogKeepsResetOnTheContentEdgeAndDoneAtTheRight'):
            self.assertIn(f'fun {name}()', source)
        self.assertIn('assertEquals(actions.left, reset.left, 1f)', source)

    def test_the_contract_states_the_rule(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('«Сбросить» (и «По умолчанию»), которое меняет содержимое диалога, стоит слева', contract)
        self.assertIn('«Готово» стоит справа', contract)


if __name__ == '__main__':
    unittest.main()
