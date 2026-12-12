"""Thread-row previews are found once for the whole app, and the lines between rows start under the title.

The preview of a thread's opening post used to live in the screen that showed it, in a 200-entry first-in
first-out map: leaving the screen, opening the other one (Threads or History) or scrolling a long tab threw
the found previews away and every row asked the history or the network again. The cache now belongs to
`MediaLoaders`, holds a thousand entries, evicts by last use and is cleared with the rest of the app cache.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'


def source(relative):
    return (APP / relative).read_text(encoding='utf-8')


class ThreadPreviewCacheTest(unittest.TestCase):
    def test_host_builds_loaders_on_the_cache_of_the_app(self):
        host = source('navigation/ThreadPreviewHost.kt')
        self.assertRegex(host, r'ThreadPreviewLoader\([^)]*dependencies\.mediaLoaders\.caches\.previews\)')
        self.assertNotRegex(host, r'ThreadPreviewCache\(')

    def test_only_the_app_stack_creates_the_cache(self):
        owners = [
            path.relative_to(APP).as_posix()
            for path in APP.rglob('*.kt')
            if re.search(r'(?<!class )ThreadPreviewCache\(', path.read_text(encoding='utf-8'))
        ]
        self.assertEqual(['infrastructure/AppMediaCaches.kt', 'threads/ThreadPreviewLoader.kt'], sorted(owners))

    def test_loader_keeps_no_private_map(self):
        loader = source('threads/ThreadPreviewLoader.kt')
        self.assertNotIn('LinkedHashMap', loader)
        self.assertNotIn('PREVIEW_CACHE_SIZE', loader)

    def test_cache_is_a_thousand_entries_ordered_by_use(self):
        cache = source('threads/ThreadPreviewCache.kt')
        self.assertIn('THREAD_PREVIEW_CACHE_LIMIT = 1_000', cache)
        self.assertRegex(cache, r'LinkedHashMap<ThreadAddress, PostMediaDisplay>\(0, LRU_LOAD_FACTOR, true\)')

    def test_clearing_the_app_cache_clears_the_previews(self):
        self.assertIn('loaders?.caches?.clear()', source('settings/SettingsCacheState.kt'))

    def test_lines_between_thread_rows_start_under_the_title(self):
        self.assertIn(
            'PostSeparator(index, rows.lastIndex, THREADS_EDGE, THREADS_TITLE_START)',
            source('threads/ThreadsSectionRows.kt'),
        )
        self.assertIn(
            'PostSeparator(index, entries.lastIndex, THREADS_EDGE, HISTORY_TITLE_START)',
            source('library/HistoryScreen.kt'),
        )

    def test_icon_and_preview_share_one_leading_width(self):
        self.assertIn('Modifier.width(THREADS_LEADING_WIDTH)', source('threads/ThreadPreviewContext.kt'))
        self.assertIn('THREADS_LEADING_WIDTH - THREADS_ICON_SIZE', source('threads/ThreadSourceUi.kt'))
        rows = source('threads/ThreadsRows.kt')
        self.assertIn('THREADS_TITLE_START = THREADS_ROW_START + THREADS_LEADING_WIDTH', rows)
        self.assertIn('HISTORY_TITLE_START = THREADS_EDGE + THREADS_LEADING_WIDTH', rows)


class VideoCacheWiringTest(unittest.TestCase):
    def test_finished_downloads_go_to_the_store_and_stored_ones_skip_the_network(self):
        text = (ROOT / 'video-ffmpeg/src/main/kotlin/com/solthariel/pawchan/ffmpeg/ProgressiveSource.kt').read_text(
            encoding='utf-8'
        )
        self.assertIn('store?.find(url)', text)
        self.assertIn('isComplete && store?.retain(url, target) == true', text)
        self.assertIn('VIDEO_TEMP_PREFIX', text)

    def test_viewer_engines_get_the_video_cache(self):
        viewer = (ROOT / 'core/media/src/main/kotlin/com/solthariel/pawchan/media/video/VideoViewer.kt').read_text(
            encoding='utf-8'
        )
        self.assertEqual(2, viewer.count('loaders.videoCache'))

    def test_cache_is_cleared_with_the_app_cache_and_on_exit(self):
        self.assertIn('VIDEO_CACHE_DIRECTORY', source('infrastructure/ManagedCacheFiles.kt'))
        self.assertIn('loaders?.caches?.clear()', source('settings/SettingsCacheState.kt'))

    def test_orphaned_download_files_are_removed_at_startup(self):
        self.assertIn('deleteOrphanedVideoTemps(cacheDir, startedAt)', source('PawchanApplication.kt'))


if __name__ == '__main__':
    unittest.main()
