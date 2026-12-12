import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SETTINGS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"


def read(name):
    return (SETTINGS / name).read_text(encoding="utf-8")


class AutoAttachFolderPickerTests(unittest.TestCase):
    def test_the_downloads_row_of_the_group_is_the_one_from_the_downloads_settings(self):
        source = read("AutoAttachSettings.kt")
        self.assertIn("DownloadDirectory(app, update)", source)
        downloads = read("DownloadSettings.kt")
        self.assertIn("internal fun DownloadDirectory(", downloads)
        self.assertIn("TransientNotice(error", downloads)

    def test_the_downloads_row_and_the_auto_attach_row_share_one_picker(self):
        downloads = read("DownloadSettings.kt")
        self.assertEqual(downloads.count("OpenDocumentTree()"), 1)
        self.assertIn("internal fun rememberDownloadFolderPicker(", downloads)
        self.assertIn("rememberDownloadFolderPicker(update)", downloads)
        self.assertEqual(downloads.count("takePersistableUriPermission("), 1)

    def test_the_group_receives_the_settings_update(self):
        self.assertIn("autoAttachGroup(state.app, update)", read("SettingsEnvironment.kt"))
        self.assertIn("fun autoAttachGroup(", read("AutoAttachSettings.kt"))


if __name__ == "__main__":
    unittest.main()
