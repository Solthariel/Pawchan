"""Патч 64: вкладки мёртвых тредов закрываются только по подтверждённому концу, при запуске, с защитой."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'
DOMAIN = ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']
NAMES = ['ui_dead_tabs_group', 'ui_dead_tabs_title', 'ui_dead_tabs_off', 'ui_dead_tabs_deleted',
         'ui_dead_tabs_archived', 'ui_dead_tabs_closed']


def read(path):
    return path.read_text(encoding='utf-8')


def code(path):
    text = re.sub(r'/\*.*?\*/', '', read(path), flags=re.S)
    return '\n'.join(re.sub(r'//.*', '', line) for line in text.split('\n'))


class DeadTabAutoCloseTest(unittest.TestCase):
    def test_setting_is_off_by_default_has_nested_levels_and_lives_in_the_resume_group(self):
        text = read(DOMAIN / 'settings/ClientPreferences.kt')
        self.assertIn('enum class AutoCloseTabs { OFF, DELETED, ARCHIVED, CLOSED }', text)
        self.assertIn('val autoCloseTabs: AutoCloseTabs = AutoCloseTabs.OFF', text)
        resume = re.search(r'data class ReadingResumePreferences\((.*?)\n\)', text, re.S).group(1)
        self.assertIn('autoCloseTabs', resume)
        reading = re.search(r'data class ReadingPreferences\((.*?)\n\)', text, re.S).group(1)
        self.assertLessEqual(reading.count(' val '), 7, 'constructors take at most 7 parameters')

    def test_the_rule_closes_only_confirmed_old_unprotected_tabs(self):
        text = code(DOMAIN / 'workspace/DeadTabs.kt')
        for needle in ('end.confirmed', 'address !in shielded', 'maxOf(end.since, visitedAt)',
                       'end.kind.ordinal < level.ordinal', 'DELETED_TAB_GRACE_MILLIS = 3L', 'FLAGGED_TAB_GRACE_MILLIS = 7L',
                       'DEAD_TAB_CONFIRM_MILLIS = 20L', 'it.unread', 'it.own'):
            self.assertIn(needle, text)
        self.assertIn('if (level == AutoCloseTabs.OFF) return this', text)

    def test_tabs_are_closed_once_per_launch_before_the_interface_and_only_from_there(self):
        callers = sorted(p.name for p in APP.rglob('*.kt') if 'closeDeadTabs(' in code(p))
        self.assertEqual(['DeadTabSweep.kt', 'WorkspaceController.kt'], callers)
        self.assertIn('storage.workspace.shown', read(APP / 'navigation/PawchanApp.kt'))
        self.assertIn('mutableSettled.value = true', read(APP / 'workspace/WorkspaceController.kt'))
        self.assertIn('favorites: Set<ThreadAddress>?', read(APP / 'workspace/WorkspaceController.kt'))

    def test_the_background_scan_never_closes_tabs_and_is_off_with_the_setting(self):
        for name in ('workspace/DeadTabScan.kt', 'watch/DeadTabsBackground.kt', 'workspace/DeadTabAdapters.kt'):
            text = code(APP / name)
            self.assertNotIn('withoutDeadTabs', text, name)
            self.assertNotIn('closeTab', text, name)
        self.assertIn('if (checks.autoCloseTabs == AutoCloseTabs.OFF) return null', read(APP / 'ThreadWatchWorker.kt'))
        self.assertIn('PROBE_BUDGET = 20', read(APP / 'workspace/DeadTabScan.kt'))
        self.assertIn('DEAD_TAB_SCAN_INTERVAL_MILLIS = 20L', read(APP / 'watch/DeadTabsBackground.kt'))

    def test_scan_skips_protected_tabs_and_unreadable_boards_and_heals_false_markers(self):
        text = code(APP / 'workspace/DeadTabScan.kt')
        self.assertIn('state.protectedThreads(keep)', text)
        self.assertIn('boards.listed(board) ?: continue', text)
        self.assertIn('markers.clear(address)', text)
        self.assertIn('keep == null -> false', read(APP / 'watch/DeadTabsBackground.kt'))

    def test_recheck_bypasses_the_marker_and_heals_it_only_on_success(self):
        text = read(DOMAIN / 'thread/MissingAwareThreadRepository.kt')
        self.assertIn('ThreadRecheck', text)
        body = text[text.index('override suspend fun recheckThread'):text.index('override suspend fun loadThread')]
        self.assertNotIn('isThreadDeleted', body)
        self.assertIn('deleted.clear(address)', body)
        self.assertIn('deleted.markDeleted(address)', body)

    def test_visit_stamp_is_rate_limited_so_scrolling_does_not_write(self):
        self.assertIn('TAB_VISIT_STEP_MILLIS = 60L * 60 * 1000', read(DOMAIN / 'workspace/DeadTabs.kt'))
        controller = read(APP / 'workspace/WorkspaceController.kt')
        self.assertEqual(2, controller.count('.withTabVisited('))

    def test_choice_is_in_every_language_and_in_the_label_table(self):
        table = read(APP / 'settings/SettingsLabelResources.kt')
        for name in NAMES:
            self.assertIn('R.string.' + name, table)
            for locale in LOCALES:
                path = ROOT / 'app/src/main/res' / locale / ('ui_labels.xml' if locale == 'values' else 'strings.xml')
                self.assertRegex(read(path), r'<string name="%s">[^<]+</string>' % name, '%s %s' % (locale, name))

    def test_marker_cleanup_keeps_referenced_and_foreign_files(self):
        text = code(ROOT / 'data/drafts/src/main/kotlin/com/solthariel/pawchan/data/drafts/FileThreadDeletionStore.kt')
        self.assertIn('marker.name !in kept', text)
        self.assertIn('marker.lastModified() < olderThanMillis', text)
        self.assertIn('MARKER_SUFFIX', text)

    def test_contract_describes_both_patches(self):
        text = read(ROOT / 'docs/contracts/WORKSPACE_STORAGE.md')
        for needle in ('workspace.log', 'workspace.log.stale', '`ending`', 'visitedAt', 'shown', '3 дня', '20 часов'):
            self.assertIn(needle, text)


if __name__ == '__main__':
    unittest.main()
