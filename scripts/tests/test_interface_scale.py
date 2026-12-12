"""The interface scale is one density override of the activity, not a per-window hack.

`MainActivity` gets a context with a larger `densityDpi` before the first frame, exactly as the system "Display
size" does, so the root, every Dialog, AlertDialog and DropdownMenu window inherit it without being touched
(Compose resets `LocalDensity` in each new window, so scaling it from the root would miss all of them). Only the
density and the font are overridden: `screenWidthDp` and the rest stay the system's, because the activity handles
rotation without being recreated and an override of them would go stale. The media viewer opts out explicitly.
"""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
SKIPPED_PARTS = ('/build/', '/.gradle/', '/.kotlin/', '/.git/', '/src/test/', '/src/androidTest/')
LOCALES = ('values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es',
           'values-fi', 'values-ja', 'values-pl')
MAIN = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/MainActivity.kt'
PREFERENCE = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/ui/InterfaceScalePreference.kt'
CORE = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/InterfaceScale.kt'
PREVIEW = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/InterfaceScalePreview.kt'
VIEWER = ROOT / 'core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaContentHost.kt'
THREAD_DIALOG = ROOT / 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAppearanceDialog.kt'
SETTINGS = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsDisplay.kt'
APP_SETTINGS = ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/AppSettings.kt'


def text(path):
    return path.read_text(encoding='utf-8')


def production_sources():
    for path in ROOT.rglob('*.kt'):
        posix = path.as_posix()
        if not any(part in posix for part in SKIPPED_PARTS):
            yield path, text(path)


def string_names(module, qualifier):
    names = set()
    for file in (ROOT / module / 'src/main/res' / qualifier).glob('*.xml'):
        names.update(el.get('name') for el in ET.parse(file).getroot() if el.tag == 'string')
    return names


class InterfaceScaleTest(unittest.TestCase):
    def test_activity_applies_the_scale_to_its_base_context_after_the_locale(self):
        self.assertRegex(
            text(MAIN),
            r'InterfaceScalePreference\.attach\(\s*PawchanLocales\.attach\(base\)\s*\)',
        )

    def test_activity_recreates_when_the_system_density_changes_under_a_scale(self):
        self.assertIn('staleAfterDensityChange(', text(MAIN))
        self.assertIn('recreate()', text(MAIN))

    def test_only_density_and_font_are_overridden(self):
        source = text(PREFERENCE)
        for name in ('screenWidthDp', 'screenHeightDp', 'smallestScreenWidthDp', 'orientation', 'setLocale'):
            self.assertNotIn(name, source)
        self.assertIn('densityDpi = scaled.densityDpi', source)
        self.assertIn('fontScale = scaled.fontScale', source)

    def test_no_window_scales_density_by_hand(self):
        offenders = [
            path.relative_to(ROOT).as_posix()
            for path, source in production_sources()
            if re.search(r'LocalDensity\s+provides', source) and path not in (CORE, PREVIEW)
        ]
        self.assertEqual([], offenders)

    def test_the_settings_example_is_the_only_other_place_and_it_is_not_a_window(self):
        # It shows the chosen step inside a clipped frame of the settings screen (patch 49); no window is scaled.
        source = PREVIEW.read_text(encoding='utf-8')
        self.assertEqual(1, len(re.findall(r'LocalDensity\s+provides', source)))
        self.assertIn('.clipToBounds()', source)
        self.assertNotIn('Dialog(', source)
        self.assertNotIn('Popup(', source)

    def test_only_the_viewer_opts_out_of_the_scale(self):
        users = [
            path.relative_to(ROOT).as_posix()
            for path, source in production_sources()
            if re.search(r'\bUnscaledInterface\(', source) and path != CORE
        ]
        self.assertEqual([VIEWER.relative_to(ROOT).as_posix()], users)

    def test_scale_lives_next_to_the_language_and_not_in_backed_up_settings(self):
        self.assertNotRegex(text(APP_SETTINGS), r'(?i)interfaceScale|interface_scale')
        self.assertIn('pawchan_interface_scale', text(PREFERENCE))

    def test_thread_dialog_and_settings_show_the_same_control(self):
        self.assertIn('InterfaceScaleControl()', text(THREAD_DIALOG))
        self.assertIn('InterfaceScaleControl(', text(SETTINGS))
        self.assertIn('"Масштаб интерфейса"', text(SETTINGS))

    def test_strings_exist_in_every_locale(self):
        for qualifier in LOCALES:
            with self.subTest(qualifier):
                core = string_names('core/ui', qualifier)
                self.assertIn('core_ui_interface_scale', core)
                self.assertNotIn('core_ui_interface_scale_smaller', core)
                self.assertNotIn('core_ui_interface_scale_larger', core)
                self.assertIn('ui_interface_scale', string_names('app', qualifier))

    def test_steps_are_seventy_to_one_thirty_by_five(self):
        source = text(CORE)
        self.assertIn('MIN_INTERFACE_SCALE = 70', source)
        self.assertIn('MAX_INTERFACE_SCALE = 130', source)
        self.assertIn('INTERFACE_SCALE_STEP = 5', source)

    def test_the_control_looks_like_the_text_size_slider(self):
        control = (ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/InterfaceScaleControl.kt').read_text(
            encoding='utf-8')
        self.assertIn('Text(label, modifier = Modifier.fillMaxWidth())', control)
        self.assertNotIn('IconButton', control)
        self.assertNotIn('ScaleStepButton', control)


if __name__ == '__main__':
    unittest.main()
