import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


class VideoPreloadChoiceTests(unittest.TestCase):
    def test_video_preload_is_the_same_three_way_choice_as_images(self):
        self.assertIn("val preloadVideo: ImagePreload = ImagePreload.NEVER", read(
            "domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/ClientPreferences.kt"))
        settings = read("app/src/main/kotlin/com/solthariel/pawchan/settings/MediaBehaviorSettings.kt")
        self.assertIn('listOf("Выключена", "Только Wi-Fi", "Любая сеть")', settings)
        self.assertIn("ImagePreload.entries[index]", settings)

    def test_the_viewer_asks_the_network_rule_before_preloading(self):
        viewer = read("core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoViewer.kt")
        self.assertIn("preloadAllowed(LocalMediaPreferences.current.preloadVideo)", viewer)
        connectivity = read("core/media/src/main/kotlin/com/solthariel/pawchan/media/MediaConnectivity.kt")
        self.assertIn("internal fun preloadAllowed(policy: ImagePreload): Boolean", connectivity)

    def test_an_old_switch_is_migrated_and_the_old_key_is_still_written(self):
        store = read("data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/ClientPreferencesStore.kt")
        self.assertIn('stringPreferencesKey("media_preload_video_mode")', store)
        self.assertIn("if (legacy == true) ImagePreload.ALWAYS else ImagePreload.NEVER", store)
        self.assertIn("this[PRELOAD_VIDEO] = value != ImagePreload.NEVER", store)


if __name__ == "__main__":
    unittest.main()
