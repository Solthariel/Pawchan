"""Patch 30: flat hidden post, aligned dialog rows, shorter wording and the point-hiding probe."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


def string(module, locale, name):
    folder = 'values' if locale == '' else f'values{locale}'
    for xml in (ROOT / module / 'src/main/res' / folder).glob('*.xml'):
        for element in ET.parse(xml).getroot():
            if element.tag == 'string' and element.get('name') == name:
                return element.text
    return None


class Patch30Tests(unittest.TestCase):
    def test_hidden_post_is_a_flat_row_like_the_hidden_thread(self):
        card = text('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/HiddenPostCard.kt')
        self.assertIn('MaterialTheme.colorScheme.surface,', card)
        self.assertNotIn('surfaceVariant', card)
        self.assertIn('L.ui_post_hidden', card)
        self.assertNotIn('tap_to_show', card)
        self.assertEqual('Скрытый пост #%1$d', string('feature/thread', '', 'ui_post_hidden'))

    def test_reorder_row_has_no_extra_start_padding_without_a_leading_element(self):
        rows = text('app/src/main/kotlin/com/solthariel/pawchan/settings/ReorderRows.kt')
        self.assertIn('leading: (@Composable () -> Unit)? = null', rows)
        self.assertIn('Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)', rows)
        self.assertNotIn('padding(start = 12.dp)', rows)

    def test_default_button_is_flush_with_the_left_edge_of_the_dialog_content(self):
        dialog = text('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAppearanceDialog.kt')
        self.assertIn('contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp)', dialog)

    def test_settings_row_summaries_stay_one_line_and_the_wording_is_shorter(self):
        row = text('app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsComponents.kt')
        self.assertIn('Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)', row)
        self.assertEqual('Даже когда приложение закрыто', string('core/ui', '', 'model_check_in_background_hint'))
        self.assertEqual('Только по Wi-Fi', string('app', '', 'ui_check_over_wi_fi'))
        self.assertEqual('ОП, сажа, закреп, закрыт', string('app', '', 'ui_op_sage_sticky_closed'))
        self.assertEqual('Миниатюры вместо значков в списках', string('app', '', 'ui_thread_previews_description'))
        for locale in ('', '-en', '-de', '-it', '-fr', '-pt-rBR', '-es', '-fi', '-ja', '-pl'):
            with self.subTest(locale):
                self.assertNotIn('…', string('app', locale, 'ui_op_sage_sticky_closed'))

    def test_point_probe_reports_the_cut_and_what_is_left_and_localises_it(self):
        probe = text('app/src/main/kotlin/com/solthariel/pawchan/settings/ContentFilterProbe.kt')
        self.assertIn('engine.pointRanges(board, text, openingPost = !rule.comments, threadId)', probe)
        self.assertIn('pointCutPlan(text, ranges, links, kept)', probe)
        self.assertIn('modelLabel(state.caption(input))', probe)
        formats = text('core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/ModelLabel.kt')
        self.assertIn('ModelFormat("Будет вырезано: ", "", R.string.model_probe_will_cut)', formats)
        for locale in ('', '-en', '-de', '-it', '-fr', '-pt-rBR', '-es', '-fi', '-ja', '-pl'):
            for name in ('model_probe_will_cut', 'model_probe_left', 'model_probe_nothing_cut',
                         'model_probe_nothing_left'):
                with self.subTest(locale=locale, name=name):
                    self.assertTrue(string('core/ui', locale, name))

    def test_stale_android_tests_follow_the_new_hidden_row_and_dialogs_have_alignment_tests(self):
        hidden = text('feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/HiddenPostCardUiTest.kt')
        self.assertIn('"Скрытый пост #7"', hidden)
        self.assertNotIn('Пост #7 скрыт', hidden)
        self.assertIn('assertEquals(title.left, button.left, 0.5f)', text(
            'feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/ThreadAppearanceDialogAlignmentTest.kt'))
        self.assertIn('assertEquals(actions.left, row.left, 1f)', text(
            'app/src/androidTest/kotlin/com/solthariel/pawchan/ForumsDialogRuntimeTest.kt'))

    def test_old_probe_caption_is_translated_too(self):
        self.assertIn('ModelFormat("Пост будет скрыт. Найдено: ", "", R.string.model_probe_hidden_found)',
                      text('core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/ModelLabel.kt'))
        for locale in ('', '-en', '-de', '-it', '-fr', '-pt-rBR', '-es', '-fi', '-ja', '-pl'):
            with self.subTest(locale):
                self.assertIn('%1$s', string('core/ui', locale, 'model_probe_hidden_found'))

    def test_point_hint_mentions_whole_links_in_every_locale(self):
        for locale in ('', '-en', '-de', '-it', '-fr', '-pt-rBR', '-es', '-fi', '-ja', '-pl'):
            with self.subTest(locale):
                self.assertIsNotNone(re.search(r'>>N', string('app', locale, 'ui_point_hiding_hint')))


if __name__ == '__main__':
    unittest.main()
