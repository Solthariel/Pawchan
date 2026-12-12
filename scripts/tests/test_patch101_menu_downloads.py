import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


class MenuDownloadsTests(unittest.TestCase):
    def test_without_a_downloads_folder_the_menu_item_opens_the_picker(self):
        menu = read("feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAutoAttach.kt")
        self.assertIn("action.chooseDownloads()", menu)
        self.assertNotIn("enabled = false", menu[menu.index("action.available"):])
        action = read("feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadAutoAttachAction.kt")
        self.assertIn("val chooseDownloads: () -> Unit,", action)

    def test_the_provider_uses_the_shared_downloads_picker_and_the_settings_repository(self):
        ui = read("app/src/main/kotlin/com/solthariel/pawchan/autoattach/AutoAttachUi.kt")
        self.assertIn("rememberDownloadFolderPicker(", ui)
        self.assertIn("settings?.updateAppSettings(change)", ui)
        nav = read("app/src/main/kotlin/com/solthariel/pawchan/navigation/AppNavigation.kt")
        self.assertIn("ProvideThreadAutoAttach(address, dependencies.appSettings)", nav)


if __name__ == "__main__":
    unittest.main()
