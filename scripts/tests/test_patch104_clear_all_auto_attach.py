import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COMPOSER = ROOT / "feature/composer/src"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class ClearAllAutoAttachTests(unittest.TestCase):
    def test_clear_all_carries_the_offered_mark_into_the_new_draft(self):
        src = read(COMPOSER / "main/kotlin/com/solthariel/pawchan/composer/ReplyComposerController.kt")
        clear = src[src.index("fun clearAll()"):src.index("fun reloadCaptcha()")]
        self.assertIn("draft = current.draft.cleared()", clear)
        start = src.index("private fun ComposerDraftState.cleared()")
        helper = src[start:src.index("private fun ComposerDraftState.forReplyStorage")]
        self.assertIn("if (autoAttachOffered)", helper)
        self.assertIn("withAutoAttachOffered()", helper)
        self.assertIn("resetId = resetId + 1", helper)

    def test_close_and_send_still_start_from_an_unmarked_draft(self):
        src = read(COMPOSER / "main/kotlin/com/solthariel/pawchan/composer/ReplyComposerController.kt")
        self.assertEqual(src.count("ComposerDraftState(resetId = current.draft.resetId + 1)"), 2)

    def test_the_controller_tests_cover_both_directions(self):
        test = read(COMPOSER / "test/kotlin/com/solthariel/pawchan/ComposerControllerTest.kt")
        self.assertIn("clearAllKeepsTheAutoAttachMarkSoTheErasedFileDoesNotComeBack", test)
        self.assertIn("clearAllDoesNotInventTheAutoAttachMark", test)


if __name__ == "__main__":
    unittest.main()
