"""Opening the thread that is already on screen for a requested post must land on that post.

`navigateThread` ignores a repeat of the current thread, so a jump requested from the Threads panel (a reply to an
own post, say) went nowhere. Both entry points, an incoming link and the panel, now pass `reopen` when a post was
requested, and `navigateThread` replaces the top entry instead of stacking a second copy of the same thread.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
NAV = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/navigation'


def text(name):
    return (NAV / name).read_text(encoding='utf-8')


class SameThreadReopenTest(unittest.TestCase):
    def test_navigate_thread_can_reopen_the_current_thread(self):
        source = text('AppNavigationActions.kt')
        self.assertRegex(source, r'fun NavController\.navigateThread\(\s*address: ThreadAddress,\s*reopen: Boolean = false')
        self.assertRegex(source, r'if \(sameThread\) \{\s*if \(!reopen\) return\s*popBackStack\(\)')

    def test_incoming_link_reopens_only_when_a_post_is_requested(self):
        self.assertIn('navigateThread(link.thread, reopen = post != null)', text('IncomingLinkNavigation.kt'))
        self.assertNotIn('popBackStack()', text('IncomingLinkNavigation.kt'))

    def test_threads_panel_reopens_when_the_request_names_the_same_thread(self):
        source = text('ThreadsDrawer.kt')
        self.assertRegex(source, r'requestedPost\?\.address == address')
        self.assertIn('navigateThread(address, reopen = requested)', source)


if __name__ == '__main__':
    unittest.main()
