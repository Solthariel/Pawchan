"""Patch 121: the auto-attach cursor follows the file name, not the file address.

Closing the form saves the draft together with the picture, opening it restores it from the draft store's own copy.
That copy has another address, so an offer compared by address was dropped and the cursor stayed: the next form
offered the same picture again. The offer now carries the file name, and the steps go to the journal.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AUTO = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/autoattach"
COMPOSER = ROOT / "feature/composer/src/main/kotlin/com/solthariel/pawchan/composer"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class AutoAttachByNameTest(unittest.TestCase):
    def test_form_reports_names_not_addresses(self):
        effect = read(COMPOSER / "ComposerAutoAttach.kt")
        self.assertIn("fun attached(names: Set<String>)", effect)
        self.assertIn("draft.attachedFileNames", effect)
        self.assertIn("it.source.fileName", effect)
        self.assertNotIn("sourceUri", effect)

    def test_no_address_is_kept_in_the_attachment(self):
        for path in COMPOSER.glob("*.kt"):
            self.assertNotIn("sourceUri", read(path), path.name)

    def test_offer_holds_the_name_and_matches_a_restored_file(self):
        offers = read(AUTO / "AutoAttachOffers.kt")
        self.assertIn("val name: String", offers)
        self.assertNotIn("val source: String", offers)
        self.assertIn("fun matches(fileName: String)", offers)
        service = read(AUTO / "AutoAttachService.kt")
        self.assertIn("AutoOffer(folder, pick, pick.file.name)", offers)
        self.assertIn("offers.offer(key, folder, pick)", service)
        self.assertNotIn("uri.toString()", service)

    def test_restored_draft_regression_is_pinned_by_unit_tests(self):
        offers = read(ROOT / "app/src/test/kotlin/com/solthariel/pawchan/autoattach/AutoAttachOffersTest.kt")
        self.assertIn("aFileFromARestoredDraftStillMovesTheCursor", offers)
        names = read(ROOT / "feature/composer/src/test/kotlin/com/solthariel/pawchan/composer/ComposerAttachedNamesTest.kt")
        self.assertIn("aRestoredDraftReportsTheSameNames", names)
        self.assertIn("toStoredDraft().toComposerDraft()", names)

    def test_journal_has_a_tag_and_no_private_data(self):
        service = read(AUTO / "AutoAttachService.kt")
        self.assertIn('private const val JOURNAL_TAG = "AutoAttach"', service)
        self.assertIn("Log.i(JOURNAL_TAG, message)", service)
        lines = re.findall(r'journal\((".*?")\)', service)
        self.assertGreaterEqual(len(lines), 5)
        for line in lines:
            for forbidden in ("uri", "Uri", "address", "threadKey", "comment", "cookie", "url"):
                self.assertNotIn(forbidden, line, line)
        self.assertIn("sent without offer", service)

    def test_journal_is_not_written_from_the_pure_state_files(self):
        for name in ("AutoAttachOffers.kt", "AutoAttachState.kt", "AutoAttachPick.kt", "AutoAttachCodec.kt"):
            self.assertNotIn("Log.", read(AUTO / name), name)

    def test_contract_names_the_rule(self):
        doc = read(ROOT / "docs/contracts/AUTO_ATTACH.md")
        self.assertIn("Файл узнаётся по имени, а не по адресу", doc)
        self.assertIn("тегом `AutoAttach`", doc)


if __name__ == "__main__":
    unittest.main()
