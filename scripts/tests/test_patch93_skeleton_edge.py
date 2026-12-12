import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
THREAD = ROOT / "feature/thread/src/main/kotlin/com/solthariel/pawchan/thread"


def read(name):
    return (THREAD / name).read_text(encoding="utf-8")


class ThreadSkeletonEdgeTest(unittest.TestCase):
    def test_the_skeleton_has_the_real_list_side_inset(self):
        row = read("ThreadShotRow.kt")
        self.assertIn("padding(horizontal = FAST_SCROLL_CONTENT_INSET)", row)
        skeleton = read("ThreadLoadingSkeleton.kt")
        self.assertIn("padding(horizontal = FAST_SCROLL_CONTENT_INSET)", skeleton)

    def test_the_skeleton_starts_under_the_top_bar_like_the_list(self):
        self.assertIn("top = LocalTopOverlayInset.current", read("ThreadContent.kt"))
        self.assertIn("padding(top = LocalTopOverlayInset.current)", read("ThreadLoadingSkeleton.kt"))

    def test_the_separator_is_the_same_component_in_both(self):
        self.assertIn("PostSeparator(index, content.posts.lastIndex)", read("ThreadContent.kt"))
        core = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostListSkeleton.kt"
        self.assertIn("PostSeparator(index, shown.lastIndex)", core.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
