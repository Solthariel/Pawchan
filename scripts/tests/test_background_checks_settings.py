"""Каждая периодическая проверка управляется настройками и не работает вхолостую.

Фоновый воркер снимается главным выключателем или когда проверять нечего, цикл при открытом приложении берёт паузу
из настроек, а подписи новых настроек переведены во всех языках.
"""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
MAIN = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'
UI_RES = ROOT / 'core/ui/src/main/res'
NEW_LABELS = {
    'Проверять в фоне': 'model_check_in_background',
    'Даже когда приложение закрыто': 'model_check_in_background_hint',
    'Приложение открыто': 'model_check_while_open_group',
    'Проверять ответы и копии': 'model_check_while_open',
    'В фоне и при открытом приложении': 'model_copies_update_hint',
}


def read(relative):
    return (MAIN / relative).read_text(encoding='utf-8')


class BackgroundChecksSettingsTest(unittest.TestCase):
    def test_open_app_loop_takes_its_pause_from_settings(self):
        text = read('workspace/ReplyMonitorViewModel.kt')
        self.assertIn('liveCheckDelayMillis(', text)
        self.assertNotRegex(text, r'\bdelay\(\s*[0-9_]+L?\s*\)')
        self.assertNotIn('ARCHIVE_CHECK_INTERVAL_MILLIS', text)
        self.assertNotIn('REPLY_CHECK_INTERVAL_MILLIS', text)

    def test_open_app_loop_restarts_when_saved_copy_updates_are_switched(self):
        text = read('workspace/ReplyMonitorViewModel.kt')
        self.assertIn('ForegroundSettings(it.behavior.client.automation, it.behavior.updateSavedCopies)', text)
        self.assertIn('current.savedCopies?.let { archives?.updatesEnabled = it }', text)
        self.assertLess(text.index('archives?.updatesEnabled = it'), text.index('checkWhileOpen(current.automation)'))

    def test_scheduler_removes_the_work_when_nothing_is_wanted(self):
        text = read('watch/ThreadWatchScheduler.kt')
        self.assertIn('backgroundChecksWanted(settings)', text)
        self.assertIn('cancelUniqueWork(UNIQUE_WORK_NAME)', text)

    def test_scheduler_is_never_called_without_stored_settings(self):
        calls = 0
        for path in MAIN.rglob('*.kt'):
            text = path.read_text(encoding='utf-8')
            for match in re.finditer(r'ThreadWatchScheduler\s*\.schedule\(', text):
                calls += 1
                self.assertIn('ppSettings', text[match.end():match.end() + 110], path.name)
        self.assertGreaterEqual(calls, 2)

    def test_worker_checks_the_policy_and_does_not_retry_a_whole_pass(self):
        text = read('ThreadWatchWorker.kt')
        self.assertIn('backgroundChecksWanted(settings)', text)
        after_checks = text[text.index('runBackgroundChecks('):]
        self.assertNotIn('Result.retry()', after_checks)

    def test_background_thread_requests_are_revalidated_instead_of_downloaded_in_full(self):
        text = read('ThreadWatchWorker.kt')
        self.assertIn('withRevalidatingCache(threadCache)', text)
        self.assertIn('closeQuietly(threadCache)', text)
        self.assertIn('diskCache = threadCache', text)
        four_chan = ROOT / 'data/network/src/main/kotlin/com/solthariel/pawchan/data/network/FourChanReadApi.kt'
        self.assertIn('addInterceptor(RevalidationInterceptor)', four_chan.read_text(encoding='utf-8'))
        network = (ROOT / 'data/network/src/main/kotlin/com/solthariel/pawchan/data/network/RevalidatingCache.kt')
        interceptor = network.read_text(encoding='utf-8')
        self.assertIn('maxAge(0, TimeUnit.SECONDS)', interceptor)

    def test_open_app_tick_shares_one_thread_request_between_replies_and_copies(self):
        monitor = read('workspace/ReplyMonitorViewModel.kt')
        self.assertIn('ThreadCheckPassRepository', monitor)
        self.assertIn('archives?.synchronize(pass)', monitor)
        self.assertIn('fun synchronize(live: ThreadRepository? = null)', read('archive/ArchiveController.kt'))
        self.assertIn('fun synchronizerFor(live: ThreadRepository)', read('archive/ArchiveServices.kt'))

    def test_settings_offer_the_master_switch_and_the_open_app_interval(self):
        text = read('settings/AutomationSettings.kt')
        self.assertIn('"Проверять в фоне"', text)
        self.assertIn('AutomationPreferences.LIVE_INTERVALS', text)
        self.assertIn('"Проверять ответы и копии"', text)

    def test_new_settings_texts_are_translated_everywhere(self):
        labels = (ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui/ModelLabels8.kt').read_text(
            encoding='utf-8',
        )
        locales = sorted(path for path in UI_RES.glob('values*') if (path / 'model_phrases.xml').exists())
        self.assertEqual(10, len(locales))
        for text, name in NEW_LABELS.items():
            self.assertIn(f'"{text}" to R.string.{name}', labels)
            for locale in locales:
                xml = (locale / 'model_phrases.xml').read_text(encoding='utf-8')
                self.assertRegex(xml, rf'<string name="{name}">[^<]+</string>', f'{name} in {locale.name}')


if __name__ == '__main__':
    unittest.main()
