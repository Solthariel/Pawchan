"""Patch 52: board information dialog hierarchy and a steady size slot in the attachment summary."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CATALOG = 'app/src/main/kotlin/com/solthariel/pawchan/catalog/'
COMPOSER = 'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class BoardInformationDialogTests(unittest.TestCase):
    def test_the_dialog_has_a_close_button_and_a_hierarchy(self):
        source = text(CATALOG + 'CatalogMenuDialogs.kt')
        self.assertNotIn('confirmButton = {}', source)
        self.assertIn('TextButton(onClick = menu.onDismiss) { Text(stringResource(R.string.ui_close)) }', source)
        self.assertIn('FontWeight.SemiBold', source)
        self.assertIn('BoardInformationLine(it)', source)
        self.assertIn('removePrefix("• ")', source)
        self.assertIn('MaterialTheme.typography.labelLarge', source)

    def test_labels_are_split_at_the_first_colon_including_the_full_width_one(self):
        source = text(CATALOG + 'BoardInformationLine.kt')
        self.assertIn("charArrayOf(':', '：')", source)
        self.assertIn('indexOfAny(LABEL_SEPARATORS)', source)
        tests = text('app/src/test/kotlin/com/solthariel/pawchan/catalog/BoardInformationLineTest.kt')
        for name in ('theLabelEndsAtTheFirstColon', 'theFullWidthColonOfTheJapaneseStringsSplitsToo',
                     'aLineWithoutALabelOrWithoutAValueStaysWhole'):
            self.assertIn(f'fun {name}()', tests)


class SizeSlotTests(unittest.TestCase):
    def test_the_summary_keeps_the_last_size_while_measuring(self):
        source = text(COMPOSER + 'AttachmentReencodingSummary.kt')
        self.assertIn('shownReencodingSize(result.calculating, result.bytes, lastKnown)', source)
        self.assertNotIn('if (result.calculating) "…"', source)
        self.assertIn('mutableStateOf(file.displaySize)', source)
        self.assertIn('?: file.dimensions', source)
        self.assertIn('STAND_IN_ALPHA', source)

    def test_the_decision_is_a_pure_function_with_tests(self):
        source = text(COMPOSER + 'ShownSize.kt')
        self.assertIn('if (calculating) return ShownSize(lastKnown ?: "…", false)', source)
        tests = text('feature/composer/src/test/kotlin/com/solthariel/pawchan/ShownReencodingSizeTest.kt')
        for name in ('whileMeasuringTheLastKnownSizeStaysInPlaceAsAStandIn',
                     'withoutAnyKnownSizeTheStandInIsTheEllipsis',
                     'theSettledResultReplacesTheStandInAndMayChangeTheWidth',
                     'anUnknownResultIsAQuestionMarkNotTheStandIn'):
            self.assertIn(f'fun {name}()', tests)

    def test_the_contract_describes_both(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('Окно «Информация» о доске: название доски жирной строкой', contract)
        self.assertIn('не прыгает, пока считается вес результата', contract)


if __name__ == '__main__':
    unittest.main()
