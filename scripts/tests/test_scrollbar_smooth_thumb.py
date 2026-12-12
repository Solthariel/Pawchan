"""Patch 67: the thread thumb moves inside a post and the tail measure never fights a scroll."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui'


def read(path):
    return Path(path).read_text(encoding='utf-8')


class SmoothThumbTest(unittest.TestCase):
    def test_thumb_adds_the_read_part_of_the_first_visible_post(self):
        anchors = read(UI / 'ItemScrollAnchors.kt')
        self.assertIn('size: Int = 0', anchors)
        self.assertIn('index != end.index -> itemFraction(offset, size)', anchors)
        mode = read(UI / 'FastScrollMode.kt')
        self.assertIn('fun itemFraction(', mode)
        self.assertIn('fun LazyListState.firstVisibleItemSize(): Int', mode)
        self.assertIn('(firstIndex + fraction)', mode)
        bar = read(UI / 'PawchanFastScrollbar.kt')
        self.assertIn('val size = state.firstVisibleItemSize()', bar)
        self.assertIn('items.anchors?.progress(index, offset, size)', bar)
        self.assertIn('itemFraction(offset, size)', bar)

    def test_tail_measure_waits_for_the_list_to_stop_and_repeats_only_on_new_posts(self):
        measure = read(UI / 'ItemScrollMeasurement.kt')
        self.assertNotIn('Triple(', measure)
        self.assertIn('snapshotFlow { state.layoutInfo.totalItemsCount to state.layoutInfo.viewportSize }', measure)
        self.assertIn('.collectLatest', measure)
        self.assertIn('snapshotFlow { state.isScrollInProgress || gesture.dragging }.first { busy -> !busy }', measure)
        self.assertLess(measure.index('.first { busy -> !busy }'), measure.index('session.begin()'))

    def test_drag_mapping_is_unchanged(self):
        anchors = read(UI / 'ItemScrollAnchors.kt')
        self.assertIn('return if (step >= lastStep) end else FastScrollTarget(step, 0)', anchors)

    def test_tests_and_contract_pin_the_behaviour(self):
        unit = read(ROOT / 'core/ui/src/test/kotlin/com/solthariel/pawchan/core/ui/ItemScrollAnchorsTest.kt')
        for name in ('thumbMovesInsideATallPostAndMeetsTheNextPostStart',
                     'thumbIsContinuousWhereTheLastPostStartsTheTail',
                     'postStartsKeepTheExactInverseWithTheFraction'):
            self.assertIn(name, unit)
        device = read(ROOT / 'core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/'
                      'ItemScrollMeasurementRuntimeTest.kt')
        self.assertIn('newPostsDuringAScrollAreMeasuredOnlyAfterItStopsAndTheListIsNotPulledBack', device)
        self.assertIn('stoppingWithoutNewPostsDoesNotMeasureAgain', device)
        contract = read(ROOT / 'docs/contracts/UI_BEHAVIOR.md')
        self.assertIn('внутри поста движется плавно', contract)
        self.assertIn('ждёт, пока список остановится', contract)


if __name__ == '__main__':
    unittest.main()
