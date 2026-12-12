"""Patch 45: device tests that went stale or were written blind and failed on the first real device run."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCALE = 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/InterfaceScale.kt'
SCALE_TEST = 'app/src/androidTest/kotlin/com/solthariel/pawchan/InterfaceScaleRuntimeTest.kt'
APPEARANCE_TEST = 'feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/Fix12VisualUiTest.kt'
UPDATE_TEST = 'update/src/androidTest/kotlin/com/solthariel/pawchan/update/UpdateInlineControlRuntimeTest.kt'
LINK_TEST = 'feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/PostLinkMenuRuntimeTest.kt'
HISTORY_TEST = 'app/src/androidTest/kotlin/com/solthariel/pawchan/HistoryRowMenuRuntimeTest.kt'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


def constant(name):
    return int(re.search(rf'const val {name} = (\d+)', text(SCALE)).group(1))


class InterfaceScaleDeviceTests(unittest.TestCase):
    """The scale runs from 70 to 130 in steps of 5 (patch 30); the device tests must not still assume 150."""

    def test_stored_values_in_the_runtime_test_are_steps_or_the_named_rounding_cases(self):
        low, high, step = constant('MIN_INTERFACE_SCALE'), constant('MAX_INTERFACE_SCALE'), constant('INTERFACE_SCALE_STEP')
        steps = set(range(low, high + 1, step))
        rounding = {127, 128, 150}
        chosen = {int(n) for n in re.findall(r'choose\((\d+)\)', text(SCALE_TEST))}
        self.assertEqual(set(), chosen - steps - rounding, 'a stored percent that is neither a step nor a rounding case')
        self.assertTrue(chosen & steps, 'at least one real step is chosen')

    def test_the_font_clamp_test_uses_the_largest_step_from_the_code(self):
        source = text(SCALE_TEST)
        self.assertIn('choose(MAX_INTERFACE_SCALE)', source)
        self.assertIn('2f / (MAX_INTERFACE_SCALE / 100f)', source)
        self.assertNotIn('1.5f', source)

    def test_rounding_follows_the_nearest_step_and_a_value_above_the_range_is_the_largest_step(self):
        source = text(SCALE_TEST)
        self.assertIn('choose(127)\n        assertEquals(125, InterfaceScalePreference.selected(context))', source)
        self.assertIn('choose(128)\n        assertEquals(130, InterfaceScalePreference.selected(context))', source)
        self.assertIn('fun aStoredValueAboveTheRangeFallsBackToTheLargestStep()', source)

    def test_the_appearance_dialog_test_moves_the_slider_by_step_number_taken_from_the_step_list(self):
        source = text(APPEARANCE_TEST)
        self.assertIn('INTERFACE_SCALE_STEPS.indexOf(120)', source)
        self.assertNotIn('it(3f)', source)


class BlindWrittenDeviceTests(unittest.TestCase):
    def test_the_update_slot_is_checked_by_geometry_in_the_unmerged_tree(self):
        source = text(UPDATE_TEST)
        self.assertNotIn('onNodeWithTag(UPDATE_SIDE_TAG).assertIsDisplayed()', source)
        self.assertIn('onNodeWithTag(UPDATE_SIDE_TAG, useUnmergedTree = true).getBoundsInRoot()', source)
        self.assertIn('assertSideSlotStandsBesideTheLabel("Проверить обновления")', source)
        control = text('update/src/main/kotlin/com/solthariel/pawchan/update/UpdateInlineControl.kt')
        self.assertIn('internal val UPDATE_SIDE_SLOT = 56.dp', control)

    def test_the_missing_file_hint_is_awaited_and_measured_instead_of_read_right_after_the_tap(self):
        source = text(LINK_TEST)
        self.assertIn('compose.waitUntil(timeoutMillis = 5_000) { noticeCount() > 0 }', source)
        self.assertIn('no notice pill appeared; texts in the tree: ${allTexts()}', source)
        self.assertIn('the hint must lie on the screen', source)
        self.assertNotIn('onNodeWithText("Пост с этим файлом не найден").assertIsDisplayed()', source)

    def test_a_long_press_on_a_history_row_without_actions_only_promises_no_menu(self):
        source = text(HISTORY_TEST)
        self.assertIn('fun withoutRowActionsLongPressShowsNoMenu()', source)
        self.assertNotIn('LongPressDoesNothing', source)
        body = source[source.index('fun withoutRowActionsLongPressShowsNoMenu()'):]
        self.assertNotIn('opened', body, 'a released long press is an ordinary tap in Compose and opens the thread')


if __name__ == '__main__':
    unittest.main()
