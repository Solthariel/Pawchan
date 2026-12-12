"""Patch 49: the interface scale slider has a live example under it (settings only); the scale itself still applies on release."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CORE = 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class InterfaceScalePreviewTests(unittest.TestCase):
    def test_the_control_shows_the_example_only_on_request_and_the_scale_still_applies_on_release(self):
        control = text(CORE + 'InterfaceScaleControl.kt')
        self.assertIn('preview: Boolean = false', control)
        self.assertIn('if (preview) InterfaceScalePreview(INTERFACE_SCALE_STEPS[index], '
                      'nearestInterfaceScale(choice.percent))', control)
        self.assertIn('onValueChangeFinished = {', control)
        self.assertIn('if (percent != choice.percent) choice.onChange(percent)', control)
        self.assertNotIn('onValueChange = { choice.onChange', control)

    def test_the_settings_screen_asks_for_the_example_and_the_thread_dialog_does_not(self):
        self.assertIn('preview = true)', text('app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsDisplay.kt'))
        self.assertIn('InterfaceScaleControl()',
                      text('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAppearanceDialog.kt'))

    def test_the_example_changes_only_the_density_inside_a_frame_that_does_not_move_the_slider(self):
        preview = text(CORE + 'InterfaceScalePreview.kt')
        self.assertIn('CompositionLocalProvider(LocalDensity provides scaled)', preview)
        self.assertIn('.height(interfaceScalePreviewHeight(current))', preview)
        self.assertIn('.clipToBounds()', preview)
        self.assertIn('.clearAndSetSemantics { testTag = INTERFACE_SCALE_PREVIEW_TAG }', preview)
        # the frame height must not be a function of the chosen step
        self.assertIn('internal fun interfaceScalePreviewHeight(current: Int): Dp', preview)
        self.assertIn('interfaceScalePreviewFactor(MAX_INTERFACE_SCALE, current)', preview)
        self.assertNotIn('Switch(', preview)
        self.assertNotIn('Slider(', preview)

    def test_the_tests_and_the_contract_are_in_place(self):
        unit = text('core/ui/src/test/kotlin/com/solthariel/pawchan/core/ui/InterfaceScalePreviewTest.kt')
        for name in ('theExampleIsScaledByTheChosenStepOverTheScaleOnScreen', 'aZeroScaleDoesNotDivideByZero',
                     'theFrameHoldsTheLargestStepAndDependsOnlyOnTheScaleOnScreen'):
            self.assertIn(f'fun {name}()', unit)
        device = text('core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/InterfaceScaleControlRuntimeTest.kt')
        for name in ('thePreviewIsOnlyThereOnRequest', 'thePreviewKeepsItsHeightWhateverStepTheSliderStopsOn'):
            self.assertIn(f'fun {name}()', device)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('под ползунком масштаба стоит живой пример', contract)
        self.assertIn('ползунок не сдвигается под пальцем', contract)


if __name__ == '__main__':
    unittest.main()
