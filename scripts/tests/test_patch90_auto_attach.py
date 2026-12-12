import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LOCALES = ["", "-en", "-de", "-it", "-fr", "-pt-rBR", "-es", "-fi", "-ja", "-pl"]
APP_KEYS = ["group", "order", "by_date", "by_name", "shuffle", "end", "restart", "stop",
            "board_folder_title", "use_default", "empty", "hide_gallery", "hide_gallery_hint"]
THREAD_KEYS = ["ui_enable_auto_attach", "ui_disable_auto_attach", "ui_auto_attach_board_folder",
               "ui_auto_attach_needs_downloads"]


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


class AutoAttachTest(unittest.TestCase):
    def test_no_media_permissions(self):
        self.assertNotIn("READ_MEDIA", read("app/src/main/AndroidManifest.xml"))

    def test_wiring(self):
        self.assertIn("ProvideThreadAutoAttach(address, dependencies.appSettings)", read("app/src/main/kotlin/com/solthariel/pawchan/navigation/AppNavigation.kt"))
        self.assertIn("autoAttach?.sent(address)", read("app/src/main/kotlin/com/solthariel/pawchan/navigation/ThreadRoute.kt"))
        self.assertIn("LocalAutoAttach provides", read("app/src/main/kotlin/com/solthariel/pawchan/navigation/PawchanApp.kt"))
        self.assertIn("autoAttachGroup(state.app, update)", read("app/src/main/kotlin/com/solthariel/pawchan/settings/SettingsEnvironment.kt"))
        self.assertIn("ComposerAutoAttachEffect", read("feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerAttachmentPickerState.kt"))
        self.assertIn("ThreadExtraMenuItems", read("feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadOverflowMenu.kt"))

    def test_strings_in_all_languages(self):
        for loc in LOCALES:
            name = "ui_labels.xml" if loc == "" else "strings.xml"
            app = read(f"app/src/main/res/values{loc}/{name}")
            for key in APP_KEYS:
                self.assertIn(f'name="ui_auto_attach_{key}"', app, loc)
            thread_dir = ROOT / f"feature/thread/src/main/res/values{loc}"
            text = "".join(p.read_text(encoding="utf-8") for p in thread_dir.glob("*.xml"))
            for key in THREAD_KEYS:
                self.assertIn(f'name="{key}"', text, loc)
            self.assertIn("%1$s", re.search(r'name="ui_auto_attach_empty">(.*)</string>', app).group(1), loc)

    def test_cursor_moves_only_after_sending(self):
        service = read("app/src/main/kotlin/com/solthariel/pawchan/autoattach/AutoAttachService.kt")
        nxt = service[service.index("suspend fun next"):service.index("fun sent")]
        self.assertNotIn("withSent", nxt)

    def test_contract_listed(self):
        self.assertIn("AUTO_ATTACH.md", read("AGENTS.md"))
        self.assertTrue((ROOT / "docs/contracts/AUTO_ATTACH.md").exists())


if __name__ == "__main__":
    unittest.main()
