"""Patch 80: the open thread keeps its unread number; the strip has no bottom padding; the plate is round."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
NAV = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/navigation"


def read(path):
    return path.read_text(encoding="utf-8")


class StripCountersTest(unittest.TestCase):
    def test_the_open_thread_is_not_filtered_out_of_the_counters(self):
        host = read(NAV / "QuickThreadsHost.kt")
        block = host[host.index("private fun rememberQuickCounters"):]
        self.assertNotIn("filter { it != current }", block)
        self.assertIn("state.marks.seen", block)
        self.assertIn("addresses, seen, current", block)

    def test_the_strip_does_not_zero_the_count_of_the_current_icon(self):
        strip = read(NAV / "chrome/QuickThreadsStrip.kt")
        self.assertNotIn("if (current) 0", strip)

    def test_no_padding_below_the_strip_and_a_round_plate(self):
        listing = read(NAV / "chrome/QuickThreadsList.kt")
        self.assertIn("QUICK_THREADS_STRIP_HEIGHT = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE + QUICK_COUNT_OVERHANG", listing)
        self.assertIn(".background(plate, CircleShape)", read(NAV / "chrome/QuickThreadsStrip.kt"))

    def test_the_icon_picture_has_the_bar_transparency(self):
        strip = read(NAV / "chrome/QuickThreadsStrip.kt")
        tile = strip[strip.index("private fun QuickThreadTile"):strip.index("private fun QuickThreadMark")]
        self.assertIn(".alpha(alpha)", tile)


if __name__ == "__main__":
    unittest.main()
