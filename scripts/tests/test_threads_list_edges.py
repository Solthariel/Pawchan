"""Patch 30: the Threads tabs list is aligned to the edges of the tabs pill, both left and right."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
ROWS = (ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/threads/ThreadsRows.kt').read_text(encoding='utf-8')


class ThreadsListEdgesTests(unittest.TestCase):
    def test_preview_starts_at_the_left_edge_of_the_tabs_pill(self):
        self.assertIn('internal val THREADS_ROW_START = THREADS_EDGE\n', ROWS)
        self.assertNotIn('THREADS_EDGE + 4.dp', ROWS)

    def test_counter_ends_at_the_right_edge_of_the_pill_whatever_its_width(self):
        self.assertIn('private val THREADS_ROW_END = THREADS_EDGE\n', ROWS)
        start = ROWS.index('private fun ThreadCounterColumn(')
        column = ROWS[start:ROWS.index('/**', start)]
        self.assertIn('contentAlignment = Alignment.CenterEnd', column)
        self.assertNotIn('Alignment.Center)', column)

    def test_divider_test_expects_the_title_start_after_the_new_row_start(self):
        divider = (ROOT / 'app/src/androidTest/kotlin/com/solthariel/pawchan/ThreadRowDividerRuntimeTest.kt').read_text(
            encoding='utf-8')
        self.assertIn('const val TITLE_START_DP = 56f', divider)

    def test_separators_and_history_use_the_same_edge(self):
        self.assertIn('HISTORY_TITLE_START = THREADS_EDGE + THREADS_LEADING_WIDTH', ROWS)
        section = (ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/threads/ThreadsSectionRows.kt').read_text(
            encoding='utf-8')
        self.assertIn('PostSeparator(index, rows.lastIndex, THREADS_EDGE, THREADS_TITLE_START)', section)


if __name__ == '__main__':
    unittest.main()
