import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class StatisticsFirstFrameTest(unittest.TestCase):
    def test_the_interface_offers_the_latest_numbers_with_a_safe_default(self):
        text = read('domain/src/main/kotlin/com/solthariel/pawchan/domain/filter/ContentFilterStatistics.kt')
        self.assertIn('val latest: ContentFilterStatistics? get() = null', text)

    def test_the_repository_caches_every_read_and_warms_up_at_start(self):
        text = read('data/database/src/main/kotlin/com/solthariel/pawchan/data/database/SqliteFilterStatisticsRepository.kt')
        self.assertIn('version.map { read().also { cached = it } }', text)
        self.assertIn('closingScope.launch { if (cached == null) cached = read() }', text)

    def test_the_autohide_screen_starts_from_the_cached_numbers(self):
        text = read('app/src/main/kotlin/com/solthariel/pawchan/settings/ContentFilterSettings.kt')
        self.assertIn('collectAsStateWithLifecycle(actions.filterStatistics?.latest ?:', text)

    def test_the_device_test_pins_the_cache(self):
        text = read('data/database/src/androidTest/kotlin/com/solthariel/pawchan/data/database/FilterStatisticsRepositoryTest.kt')
        self.assertIn('theLatestNumbersAreKnownWithoutWaitingForTheFlow', text)


if __name__ == '__main__':
    unittest.main()
