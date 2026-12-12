"""Patch 76: the loading skeleton of a thread looks like a real post: same divider, same preview grid."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKELETON = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostListSkeleton.kt"
ATTACHMENTS = ROOT / "core/media/src/main/kotlin/com/solthariel/pawchan/media/PostAttachments.kt"
LAYOUT = ROOT / "core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaLayout.kt"


def read(path):
    return path.read_text(encoding="utf-8")


class SkeletonLooksLikeAPostTest(unittest.TestCase):
    def test_divider_is_the_post_separator_not_a_full_width_line(self):
        source = read(SKELETON)
        self.assertIn("PostSeparator(index, shown.lastIndex)", source)
        self.assertNotIn("HorizontalDivider", source)

    def test_preview_grid_matches_the_real_attachments(self):
        source, real, layout = read(SKELETON), read(ATTACHMENTS), read(LAYOUT)
        columns = re.search(r"MEDIA_ATTACHMENT_COLUMNS = (\d+)", layout).group(1)
        self.assertIn(f"SKELETON_MEDIA_COLUMNS = {columns}", source)
        gap = re.search(r"MEDIA_GAP = (\d+)\.dp", real).group(1)
        self.assertIn(f"MEDIA_GAP = {gap}.dp", source)
        radius = re.search(r"RoundedCornerShape\((\d+)\.dp\)", real).group(1)
        self.assertIn(f"IMAGE_RADIUS = {radius}.dp", source)
        self.assertIn("aspectRatio(1f)", source)
        self.assertNotIn("IMAGE_SIZE", source)

    def test_post_padding_is_the_cards(self):
        card = read(ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/PostCardSurface.kt")
        self.assertIn("padding(8.dp)", card)
        self.assertIn("POST_PADDING = 8.dp", read(SKELETON))
        self.assertIn("spacedBy(6.dp)", card)
        self.assertIn("POST_GAP = 6.dp", read(SKELETON))


if __name__ == "__main__":
    unittest.main()
