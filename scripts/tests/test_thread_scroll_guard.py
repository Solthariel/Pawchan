"""Post jumps in a thread go through one tested scroller, never a raw animateScrollToItem."""
from pathlib import Path
import unittest

THREAD = Path(__file__).resolve().parents[2] / "feature/thread/src/main/kotlin/com/solthariel/pawchan/thread"
ALLOWED = {"ThreadSmoothScroll.kt"}


class ThreadScrollGuardTests(unittest.TestCase):
    def test_no_file_scrolls_to_a_post_with_a_raw_animation(self):
        offenders = [
            path.name
            for path in THREAD.rglob("*.kt")
            if path.name not in ALLOWED and "animateScrollToItem" in path.read_text(encoding="utf-8")
        ]
        self.assertEqual([], offenders)

    def test_search_and_go_to_post_use_the_shared_scroller(self):
        memory = (THREAD / "ThreadScreenMemory.kt").read_text(encoding="utf-8")
        self.assertEqual(2, memory.count("scrollToThreadPost("))


if __name__ == "__main__":
    unittest.main()
