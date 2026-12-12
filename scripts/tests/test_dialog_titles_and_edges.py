"""Patch 50: right buttons end on the right edge, palette has no lines (titles: see test_dialog_titles_centered)."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
COMPOSER = 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/'
CORE = 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class DialogTitlesAndEdgesTests(unittest.TestCase):
    def test_the_extra_fields_dialog_uses_the_common_content_padding(self):
        source = text(COMPOSER + 'ComposerFieldsDialog.kt')
        self.assertIn('Modifier.padding(AppDialogStyle.contentPadding)', source)
        self.assertNotIn('Modifier.padding(16.dp)', source)
        device = text('feature/composer/src/androidTest/kotlin/com/solthariel/pawchan/ComposerExtraFieldsRuntimeTest.kt')
        self.assertIn('fun headingIsCenteredAndCountersAreAlignedToTheEnd()', device)

    def test_the_palette_dialog_has_no_divider_lines(self):
        source = text(APP + 'settings/PaletteChoiceList.kt')
        self.assertNotIn('HorizontalDivider', source)
        self.assertNotIn('PALETTE_DIVIDER_TAG', source)
        device = text('app/src/androidTest/kotlin/com/solthariel/pawchan/settings/PaletteChoiceListRuntimeTest.kt')
        self.assertIn('fun thePalettesAreNotSeparatedByDividers()', device)
        self.assertNotIn('PALETTE_DIVIDER_TAG', device)

    def test_the_group_of_right_buttons_steps_out_of_the_buttons_own_padding(self):
        source = text(CORE + 'DialogActions.kt')
        self.assertIn('Modifier.weight(1f).offset(x = TEXT_BUTTON_INSET)', source)
        self.assertIn('private val TEXT_BUTTON_INSET = 12.dp', source)
        neutral = text(CORE + 'DialogNeutralButton.kt')
        self.assertIn('PaddingValues(start = 0.dp, end = 12.dp', neutral)

    def test_the_device_test_and_the_contract_are_in_place(self):
        device = text('core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/DialogActionsEdgesRuntimeTest.kt')
        self.assertIn('fun theTextOfTheOuterButtonsSitsOnTheEdgesOfTheContent()', device)
        self.assertIn('fun aLoneCancelButtonAlsoEndsOnTheRightEdge()', device)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('В диалоге «Цветовая палитра» строки идут без разделительных линий', contract)


if __name__ == '__main__':
    unittest.main()
