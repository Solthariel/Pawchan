"""Длинные картинки (тредшоты) декодируются в собственном размере, чтобы текст при зуме 1:1 был чётким."""

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MEDIA = 'core/media/src/main/kotlin/com/solthariel/pawchan/media/'


def text(relative):
    return (ROOT / relative).read_text(encoding='utf-8')


class ViewerLongImageDecodeTest(unittest.TestCase):
    def test_the_decode_size_rule(self):
        rule = text(MEDIA + 'ViewerDecodeSize.kt')
        self.assertIn('private const val LONG_IMAGE_MIN_RATIO = 2.5f', rule)
        self.assertIn('private const val LONG_IMAGE_MAX_PIXELS = 16_000_000L', rule)
        self.assertIn('private const val HARDWARE_BITMAP_MAX_SIDE = 4096', rule)
        self.assertIn('if (width <= 0 || height <= 0) return null', rule)

    def test_the_request_lifts_coils_4096_cap_for_such_images(self):
        request = text(MEDIA + 'ViewerImageRequest.kt')
        self.assertIn('.maxBitmapSize(size)', request)
        self.assertIn('.allowHardware(decode.allowsHardware)', request)
        self.assertIn('if (decode == null) return builder.size(resolver).build()', request)

    def test_the_pages_use_it_for_the_current_image_and_its_neighbours(self):
        pages = text(MEDIA + 'ViewerImagePages.kt')
        self.assertIn('viewerDecodeSizes(image, navigation, originals)', pages)
        self.assertIn('base.forViewer(sizeResolver, decode)', pages)
        self.assertIn('key(page, loader, sizeResolver, decode) {', pages)
        self.assertNotIn('base.newBuilder().size(sizeResolver).build()', pages)

    def test_the_tests_exist(self):
        unit = text('core/media/src/test/kotlin/com/solthariel/pawchan/media/ViewerDecodeSizeTest.kt')
        for name in ('aLongThreadScreenshotIsDecodedAtItsOwnSize', 'ordinaryPhotosAndPhoneScreenshotsKeepTheScreenSizedDecode',
                     'anImageOverThePixelBudgetIsNotDecodedInFull', 'hardwareBitmapsAreAllowedOnlyUpToTheTextureLimit'):
            self.assertIn(f'fun {name}()', unit)
        runtime = text('core/media/src/androidTest/kotlin/com/solthariel/pawchan/media/'
                       'ViewerLongImageDecodeRuntimeTest.kt')
        self.assertIn('fun aLongImageKeepsItsOwnSize()', runtime)
        self.assertIn('fun withoutTheOwnSizeTheImageIsShrunkToTheScreen()', runtime)

    def test_the_contract_describes_it(self):
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('Длинная картинка (тредшот, лента комикса, панорама', contract)
        self.assertIn('Coil по умолчанию режет битмап до 4096 пикселей', contract)


if __name__ == '__main__':
    unittest.main()
