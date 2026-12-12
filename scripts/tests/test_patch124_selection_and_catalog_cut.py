"""Patch 124: selection mode taps only select; point rules cut the catalog card text."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


def read(relative):
    return (ROOT / relative).read_text(encoding='utf-8')


class Patch124Test(unittest.TestCase):
    def test_selection_has_one_highlight_and_badges_do_not_steal_the_tap(self):
        card = read('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadPostCard.kt')
        self.assertIn('val indication = if (options.selecting) null else LocalIndication.current', card)
        self.assertIn('indication = indication,', card)
        self.assertIn('ThreadPostHeader(post, thumbnailLoading, options.selecting)', card)
        header = read('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadPostHeader.kt')
        self.assertIn('enabled = !selecting', header)
        markers = read('core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostStateMarker.kt')
        self.assertIn('if (enabled) Modifier.clickable(role = Role.Button)', markers)

    def test_thumbnails_neither_ripple_nor_capture_while_selecting(self):
        media = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/PostAttachments.kt')
        self.assertIn('indication = if (actions.selecting) null else LocalIndication.current', media)
        self.assertIn('if (!actions.selecting) origin.capture()', media)

    def test_catalog_card_text_is_cut_by_point_rules_but_not_hidden(self):
        model = read('app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogViewModel.kt')
        self.assertIn('row.withPointCut(engine)', model)
        cut = read('app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogPointCut.kt')
        self.assertIn('withoutMatches(ranges)', cut)
        self.assertIn('В каталоге оно так же режет', read('docs/contracts/UI_BEHAVIOR.md'))


if __name__ == '__main__':
    unittest.main()
