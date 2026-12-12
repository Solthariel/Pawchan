import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
AUTO = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/autoattach'


class RemovedFileNotOfferedTest(unittest.TestCase):
    def test_service_asks_the_offers_before_offering(self):
        service = (AUTO / 'AutoAttachService.kt').read_text(encoding='utf-8')
        self.assertIn('offers.offer(key, folder, pick)', service)

    def test_the_spent_mark_is_set_on_removal_and_cleared_on_send(self):
        offers = (AUTO / 'AutoAttachOffers.kt').read_text(encoding='utf-8')
        self.assertIn('spent += thread', offers)
        self.assertIn('spent -= thread', offers)

    def test_the_mark_is_not_stored_in_the_draft_payload(self):
        payload = (ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain/drafts/ComposerDraftRepository.kt')
        self.assertNotIn('autoAttach', payload.read_text(encoding='utf-8'))

    def test_the_tests_cover_close_restore_and_clear(self):
        tests = (ROOT / 'app/src/test/kotlin/com/solthariel/pawchan/autoattach/AutoAttachOffersTest.kt')
        text = tests.read_text(encoding='utf-8')
        for name in ('aRemovedFileIsNotOfferedAgainUntilThePostIsSent', 'theMarkSurvivesTheFormBeingClosedAndRestored'):
            self.assertIn(name, text)


if __name__ == '__main__':
    unittest.main()
