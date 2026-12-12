import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AUTO = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/autoattach"
COMPOSER = ROOT / "feature/composer/src/main/kotlin/com/solthariel/pawchan/composer"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class AutoAttachFixesTest(unittest.TestCase):
    def test_one_service_for_the_whole_app(self):
        app = read(ROOT / "app/src/main/kotlin/com/solthariel/pawchan/PawchanApplication.kt")
        self.assertIn(".AutoAttachService(this)", app)
        service = read(AUTO / "AutoAttachService.kt")
        self.assertIn(").autoAttach", service)
        self.assertNotIn("remember(context) { AutoAttachService", service)

    def test_offer_mark_lives_in_the_draft(self):
        state = read(COMPOSER / "ReplyComposerState.kt")
        self.assertIn("val autoAttachOffered: Boolean = false", state)
        effect = read(COMPOSER / "ComposerAutoAttach.kt")
        self.assertNotIn("ComposerAutoAttachDecisions", effect)
        self.assertIn("!draft.autoAttachOffered", effect)
        importer = read(COMPOSER / "ComposerMediaImportState.kt")
        self.assertIn("withAutoAttachOffered()", importer)
        self.assertIn("importer.receiveAuto", read(COMPOSER / "ComposerAttachmentPickerState.kt"))

    def test_cursor_moves_only_for_a_kept_file(self):
        effect = read(COMPOSER / "ComposerAutoAttach.kt")
        self.assertIn("auto.attached(names)", effect)
        service = read(AUTO / "AutoAttachService.kt")
        self.assertIn("offers.take(threadKey(address))", service)

    def test_kotlin_test_only_where_declared(self):
        for test in ROOT.glob("**/src/test/**/*.kt"):
            if "/build/" in str(test):
                continue
            if re.search(r"^import kotlin\.test\.", read(test), re.M):
                module = Path(str(test).split("/src/test/")[0])
                gradle = read(module / "build.gradle.kts")
                self.assertRegex(gradle, r"kotlin[.(\"-]+test", f"{test} needs kotlin-test in {module.name}")


if __name__ == "__main__":
    unittest.main()
