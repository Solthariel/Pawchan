"""Guards for three bugs seen on the device recordings.

1. A far search result was reached in two moves (a jump a screen short, then a slide) past posts that never loaded.
2. With the search keyboard open the last posts could not scroll above it.
3. A video opened from the catalog picker lost the flying thumbnail and showed only the dim until its first frame.
"""

import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
THREAD = ROOT / 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread'
VIDEO = ROOT / 'core/media/src/main/kotlin/com/solthariel/pawchan/media/video'


class SearchJumpKeyboardVideoPosterTest(unittest.TestCase):
    def test_a_far_post_is_one_jump_and_only_a_near_one_animates(self):
        scroll = (THREAD / 'ThreadSmoothScroll.kt').read_text(encoding='utf-8')
        self.assertIn('threadPostIsNear(', scroll)
        self.assertIn('scrollToItem(target)\n', scroll)
        self.assertNotIn('scrollToItem(target, ', scroll)
        self.assertNotIn('approach', scroll)

    def test_the_thread_list_reserves_room_for_the_keyboard(self):
        content = (THREAD / 'ThreadContent.kt').read_text(encoding='utf-8')
        self.assertIn('WindowInsets.ime', content)
        self.assertIn('threadBottomInset(LocalBottomOverlayInset.current, keyboard)', content)

    def test_the_video_keeps_the_opening_thumbnail_until_its_first_frame(self):
        preview = (VIDEO / 'VideoOwnPreview.kt').read_text(encoding='utf-8')
        self.assertIn('LocalOpeningOrigin.current', preview)
        self.assertLess(preview.index('gate.shows('), preview.index('LocalOpeningOrigin.current'))


if __name__ == '__main__':
    unittest.main()
