"""The media viewer must not take the page scrim away: an undimmed page flashed between picker and viewer."""

import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
MEDIA = ROOT / 'core/media/src/main/kotlin/com/solthariel/pawchan/media'


def source(name):
    return (MEDIA / name).read_text(encoding='utf-8')


class ViewerScrimHandoffTest(unittest.TestCase):
    def test_the_viewer_window_keeps_the_page_scrim(self):
        host = source('MediaContentHost.kt')
        self.assertIn('scrim = ModalScrimStrength.MEDIA', host)

    def test_no_window_can_take_the_page_scrim_away_again(self):
        # The old "replaces page scrim" switch made the page undimmed for a frame; it is gone for good.
        for path in ROOT.glob('*/**/src/main/**/*.kt'):
            text = path.read_text(encoding='utf-8')
            self.assertNotIn('replacesPageScrim', text, path.relative_to(ROOT).as_posix())
            self.assertNotIn('pageScrimReplaced', text, path.relative_to(ROOT).as_posix())

    def test_every_viewer_backdrop_draws_only_the_dim_the_page_lacks(self):
        self.assertIn('modalBackdropAlpha(opacity)', source('MediaViewerChrome.kt'))
        self.assertIn('modalBackdropAlpha(ModalScrimStrength.MEDIA.alpha())', source('MediaImageOpening.kt'))

    def test_no_viewer_backdrop_uses_the_full_media_scrim_unconditionally(self):
        for path in MEDIA.rglob('*.kt'):
            text = path.read_text(encoding='utf-8')
            if 'MediaBackdrop(' in text and 'fun MediaBackdrop' not in text:
                self.assertNotIn('Color.Black.copy(alpha = ModalScrimStrength.MEDIA.alpha())', text, path.name)


if __name__ == '__main__':
    unittest.main()
