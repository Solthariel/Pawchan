"""Fixes found by the desk review of patches 1-23: each one is pinned here as far as Python can see it."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


def import_group(imp):
    if ' as ' in imp:
        return 4
    for index, prefix in enumerate(('java.', 'javax.', 'kotlin.'), start=1):
        if imp.startswith(prefix):
            return index
    return 0


class SelfReviewFixesTest(unittest.TestCase):
    def test_imports_follow_the_project_order_in_every_source_file(self):
        bad = []
        for path in ROOT.rglob('*.kt'):
            if '/build/' in str(path):
                continue
            imports = [line[7:] for line in path.read_text(encoding='utf-8').split('\n') if line.startswith('import ')]
            keys = [(import_group(i), i.split(' as ')[0]) for i in imports]
            if keys != sorted(keys):
                bad.append(str(path.relative_to(ROOT)))
        self.assertEqual([], bad)

    def test_a_report_with_only_deleted_posts_clears_the_selection(self):
        source = read('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadScreenDialogs.kt')
        branch = source[source.index('if (targets.isEmpty())'):]
        branch = branch[:branch.index('return')]
        self.assertLess(branch.index('tools.clearSelection()'), branch.index('close()'))
        self.assertIn('tools.reportTargets = null', branch)

    def test_the_removed_collapse_key_is_skipped_when_a_backup_is_validated(self):
        source = read('data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/RemovedRowLimitsMigration.kt')
        self.assertRegex(source, r'REMOVED_ROW_LIMIT_KEYS\s*=\s*setOf\([^)]*"app_collapse_lines"')

    def test_the_file_link_menu_falls_back_to_the_thread_without_a_preview_router(self):
        self.assertIn('outcome.openPost(router, navigate)', read('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/PostLinkMenu.kt'))

    def test_the_video_cache_never_exceeds_its_limit_except_by_a_clip_being_played(self):
        source = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoFileCache.kt')
        self.assertNotIn('recentMillis', source)
        self.assertNotIn('RECENT_MILLIS', source)
        self.assertRegex(source, r'filter \{ it != except && it\.name !in readers \}')

    def test_a_clip_being_played_is_borrowed_and_released_through_the_store(self):
        store = read('video-ffmpeg/src/main/kotlin/com/solthariel/pawchan/ffmpeg/DownloadedVideoStore.kt')
        self.assertIn('fun release(url: String)', store)
        source = read('video-ffmpeg/src/main/kotlin/com/solthariel/pawchan/ffmpeg/ProgressiveSource.kt')
        self.assertRegex(source, r'if \(borrowed\) \{\s+store\?\.release\(url\)\s+\} else')
        cache = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoFileCache.kt')
        self.assertIn('override fun find(url: String): File? = this@asStore.borrow(url)', cache)
        self.assertIn('override fun release(url: String) = this@asStore.release(url)', cache)

    def test_clear_marks_a_clip_in_use_instead_of_deleting_it(self):
        cache = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoFileCache.kt')
        clear = cache[cache.index('fun clear()'):cache.index('fun usedBytes')]
        self.assertIn('partition { it.name in readers }', clear)
        self.assertNotIn('deleteRecursively', clear)

    def test_the_orphan_cutoff_is_taken_before_the_worker_starts(self):
        source = read('app/src/main/kotlin/com/solthariel/pawchan/PawchanApplication.kt')
        create = source[source.index('override fun onCreate()'):]
        self.assertLess(create.index('val startedAt = System.currentTimeMillis()'), create.index('super.onCreate()'))
        self.assertLess(create.index('startedAt'), create.index('applicationScope.launch'))
        temps = read('video-ffmpeg/src/main/kotlin/com/solthariel/pawchan/ffmpeg/OrphanedVideoTemps.kt')
        self.assertRegex(temps, r'startedAt: Long,\n\)')

    def test_a_pending_seek_reaches_the_smooth_position(self):
        bar = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoSeekBar.kt')
        self.assertIn('rememberSmoothVideoPosition(progress, rememberVideoSpeed(player), pendingSeek)', bar)
        smooth = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoSmoothPosition.kt')
        self.assertIn('seeking = seekTarget != null', smooth)
        self.assertIn('running && !seeking && sample < shown', smooth)

    def test_point_statistics_credit_the_rule_that_really_cut_text(self):
        source = read('feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/ThreadFilterStatistics.kt')
        self.assertIn('match.hits.firstOrNull { document.withoutMatches(it.ranges).plainText != document.plainText }', source)
        self.assertIn('cutter?.rule ?: match.rule', source)


    def test_the_update_percent_follows_the_interface_language_not_the_jvm_default(self):
        source = read('update/src/main/kotlin/com/solthariel/pawchan/update/UpdateInlineControl.kt')
        self.assertIn('NumberFormat.getPercentInstance(locale)', source)
        self.assertIn('LocalConfiguration.current.locales[0]', source)
        self.assertIn('state.sideProgress(locale)', source)
        self.assertNotIn('context.resources.configuration', source)
        self.assertNotIn('getPercentInstance()', source)
        test = read('update/src/test/kotlin/com/solthariel/pawchan/update/UpdateInlineStateTest.kt')
        self.assertNotIn('replace(" ", "")', test)

    def test_eviction_counts_only_the_files_it_really_deleted(self):
        source = read('core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoFileCache.kt')
        self.assertIn('if (it.delete()) total -= size', source)
        self.assertNotIn('total -= it.length()', source)

    def test_point_cut_over_the_cap_cuts_the_first_matches_in_text_order(self):
        source = read('domain/src/main/kotlin/com/solthariel/pawchan/domain/filter/PointCut.kt')
        self.assertIn('.sortedBy { it.first }.take(MAX_POINT_MATCHES)', source)
        self.assertIn('for (match in firstMatches.asReversed())', source)
        self.assertNotIn('sortedByDescending { it.first }.take', source)

    def test_the_monkey_button_does_not_use_a_safe_call_on_a_value_the_compiler_knows_is_set(self):
        # The build treats every warning as an error: after the null check the receiver is smart cast to non-null.
        source = read('feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerActionPanel.kt')
        self.assertIn('if (monkeyInsertion != null) {', source)
        self.assertIn('monkeyInsertion.insert(MONKEY_MENTION)', source)
        self.assertNotIn('insertion?.insert', source)

if __name__ == '__main__':
    unittest.main()
