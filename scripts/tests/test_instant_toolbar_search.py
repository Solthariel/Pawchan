"""Static guard: the toolbar search swaps with the header at once. The Android runtime test is the real check."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
HOST = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/UiToolbarSearchHost.kt"
TOOLBARS = (
    "app/src/main/kotlin/com/solthariel/pawchan/catalog/CatalogToolbarLayout.kt",
    "app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsToolbar.kt",
    "app/src/main/kotlin/com/solthariel/pawchan/arhivach/ArchiveToolbar.kt",
    "app/src/main/kotlin/com/solthariel/pawchan/arhivach/ArchiveThreadToolbar.kt",
    "feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadToolbar.kt",
)


class InstantToolbarSearchTests(unittest.TestCase):
    def test_search_host_has_no_animation(self):
        self.assertNotIn("androidx.compose.animation", HOST.read_text(encoding="utf-8"))

    def test_every_toolbar_with_search_uses_the_host_and_no_animation_of_its_own(self):
        for name in TOOLBARS:
            source = (ROOT / name).read_text(encoding="utf-8")
            self.assertIn("UiToolbarSearchHost(", source, name)
            self.assertNotIn("androidx.compose.animation", source, name)


if __name__ == "__main__":
    unittest.main()
