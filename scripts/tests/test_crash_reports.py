import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'
DIAG = APP / 'diagnostics'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']
NAMES = ['ui_crash_reports', 'ui_crash_reports_none', 'ui_crash_reports_count', 'ui_crash_reports_delete_all',
         'ui_crash_report_share_failed', 'ui_crash_kind_java', 'ui_crash_kind_native', 'ui_crash_kind_anr',
         'ui_crash_notice', 'ui_crash_notice_action', 'ui_share_journal', 'ui_share_journal_summary',
         'ui_journal_unavailable', 'ui_diagnostics_group']


def read(path):
    return (ROOT / path if isinstance(path, str) else path).read_text(encoding='utf-8')


class CrashReportsTest(unittest.TestCase):
    def test_the_handler_is_installed_first_and_exits_are_collected_after_launch(self):
        source = read(APP / 'PawchanApplication.kt')
        create = source[source.index('override fun onCreate()'):]
        self.assertLess(create.index('super.onCreate()'), create.index('crashReports.install()'))
        self.assertLess(create.index('crashReports.install()'), create.index('backupRecovery.start()'))
        self.assertIn('applicationScope.launch { crashReports.collectExits() }', create)

    def test_the_handler_always_passes_the_crash_on_and_swallows_its_own_failures(self):
        capture = read(DIAG / 'CrashCapture.kt')
        self.assertIn('previous?.uncaughtException(thread, error)', capture)
        self.assertIn('catch (_: Throwable)', capture)
        self.assertIn('AtomicBoolean', capture)

    def test_nothing_in_the_diagnostics_package_touches_the_network(self):
        for path in DIAG.glob('*.kt'):
            text = read(path)
            for forbidden in ('okhttp3', 'HttpURLConnection', 'java.net.URL(', 'INTERNET', 'WorkManager'):
                self.assertNotIn(forbidden, text, path.name)

    def test_sharing_goes_through_the_provider_with_read_only_access(self):
        share = read(DIAG / 'CrashShare.kt')
        self.assertIn('FLAG_GRANT_READ_URI_PERMISSION', share)
        self.assertIn('"$packageName.media"', share)
        self.assertNotIn('FLAG_GRANT_WRITE', share)
        paths = read('app/src/main/res/xml/media_paths.xml')
        self.assertIn('<files-path', paths)
        self.assertIn('path="crash-reports/"', paths)

    def test_no_log_line_writes_an_address(self):
        thumbs = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/thumbnail/ThumbnailPipeline.kt')
        self.assertNotIn('Failed to load $url', thumbs)
        self.assertIn('thumbnailHost(url)', thumbs)
        vocaroo = read(APP / 'infrastructure/vocaroo/VocarooEventLog.kt')
        self.assertNotIn('${call.request().url}', vocaroo)
        self.assertIn('call.request().url.host', vocaroo)
        self.assertIn('DiagnosticMask.message(ioe.message)', vocaroo)

    def test_the_mask_covers_what_the_report_may_leak(self):
        mask = read(DIAG / 'DiagnosticMask.kt')
        for part in ('cookie', 'authorization', 'usercode_auth', 'passcode', 'cf_clearance', 'THREAD_PATH', 'IPV4',
                     'JSON input:', 'EMAIL', 'STORAGE', 'APP_DATA'):
            self.assertIn(part, mask)
        tomb = read(DIAG / 'TombstoneText.kt')
        self.assertIn('DiagnosticMask', tomb)
        for dumped in ('memory', 'registers', 'open_files', 'log_buffers'):
            self.assertNotIn(dumped, tomb)

    def test_storage_limits_and_atomic_write(self):
        store = read(DIAG / 'CrashReportStore.kt')
        self.assertIn('MAX_REPORTS = 10', store)
        self.assertIn('MAX_REPORT_BYTES = 64 * 1024', store)
        self.assertIn('renameTo(target)', store)
        self.assertIn('prune()', store)

    def test_release_keeps_line_numbers_and_the_mapping(self):
        self.assertIn('-keepattributes SourceFile,LineNumberTable', read('app/proguard-rules.pro'))
        self.assertIn('dist/mapping/', read('scripts/package-release.sh'))
        self.assertIn('mapping.txt', read('scripts/package-release.ps1'))
        workflow = read('.github/workflows/publish-release.yml')
        self.assertIn('path: dist/mapping/', workflow)
        self.assertLess(workflow.index('path: dist/mapping/'), workflow.index('Publish APK and update feed on master'))

    def test_settings_have_the_diagnostics_group_with_both_rows(self):
        about = read(APP / 'settings/SettingsEnvironment.kt')
        self.assertLess(about.index('diagnosticsGroup(),'), about.index('"Техническая информация"'))
        settings = read(APP / 'settings/DiagnosticsSettings.kt')
        self.assertIn('"Отчёты о сбоях"', settings)
        self.assertIn('"Поделиться журналом"', settings)
        table = read(APP / 'settings/SettingsLabelResources.kt')
        for label in ('"Диагностика"', '"Отчёты о сбоях"', '"Поделиться журналом"'):
            self.assertIn(label, table)

    def test_the_notice_is_inside_the_notice_host_and_shows_each_report_once(self):
        app = read(APP / 'navigation/PawchanApp.kt')
        self.assertLess(app.index('AppNoticeHost {'), app.index('CrashReportsNotice()'))
        notice = read(DIAG / 'CrashReportsNotice.kt')
        self.assertIn('rememberShown(it.timeMillis)', notice)
        self.assertIn('reports.collected', notice)

    def test_every_string_is_in_every_language_with_the_same_format(self):
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            text = read('app/src/main/res/%s/%s' % (locale, name))
            for key in NAMES:
                self.assertRegex(text, r'<string name="%s">' % key, (locale, key))
            self.assertIn('%1$d', re.search(r'<string name="ui_crash_reports_count">(.*?)</string>', text).group(1))

    def test_the_contract_describes_collection_storage_mask_and_release(self):
        doc = read('docs/contracts/DIAGNOSTICS.md')
        for part in ('CrashCapture', 'ApplicationExitInfo', 'crash-reports', 'DiagnosticMask', 'mapping.txt'):
            self.assertIn(part, doc)


if __name__ == '__main__':
    unittest.main()
