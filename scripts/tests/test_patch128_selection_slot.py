import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'
SCREENS = [
    APP / 'downloads/DownloadsScreen.kt',
    APP / 'library/HistoryScreen.kt',
    APP / 'settings/ContentFilterRuleRow.kt',
]


class SelectionSlotTest(unittest.TestCase):
    def test_every_list_with_selection_uses_the_shared_slot(self):
        for path in SCREENS:
            text = path.read_text(encoding='utf-8')
            self.assertIn('SelectionSlot(selected)', text, path.name)
            self.assertIsNone(re.search(r'SelectionMark\(selected, Modifier\.padding', text), path.name)

    def test_the_slot_is_as_wide_as_the_threads_tab_check_column(self):
        ui = (APP / 'library/ListSelectionUi.kt').read_text(encoding='utf-8')
        self.assertIn('Modifier.size(APP_TOOLBAR_BUTTON_SIZE)', ui.replace('modifier.size', 'Modifier.size'))
        rows = (APP / 'threads/ThreadsRows.kt').read_text(encoding='utf-8')
        self.assertIn('THREADS_TRAILING_WIDTH = APP_TOOLBAR_BUTTON_SIZE', rows)

    def test_the_row_background_is_never_painted_for_a_row_outside_selection(self):
        for path in SCREENS[:2]:
            self.assertIn('selectionRowColor(selected == true)', path.read_text(encoding='utf-8'), path.name)

    def test_the_device_test_pins_the_geometry(self):
        test = ROOT / 'app/src/androidTest/kotlin/com/solthariel/pawchan/SelectionSlotUiTest.kt'
        text = test.read_text(encoding='utf-8')
        self.assertIn('theValueStaysPutWhenARowGetsSelected', text)
        self.assertIn('theSlotExistsOnlyWhileSelecting', text)


if __name__ == '__main__':
    unittest.main()
