"""The app never vibrates, and its notification channels are explicit about it.

A channel created without `enableVibration(false)` at default importance vibrates on part of the phones: the
system decides, and the user's only recourse is the system channel settings. The watcher channels now say it
outright, the new-posts channel is quiet (LOW) and `setOnlyAlertOnce` keeps a repeated update of the same
notification silent. The only haptic left in production code is the composer attachment drag.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SKIPPED_PARTS = ('/build/', '/.gradle/', '/.kotlin/', '/.git/', '/src/test/', '/src/androidTest/')
WATCH_CHANNELS = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/watch/ThreadWatchChannels.kt'
WATCH_NOTIFIER = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/watch/ThreadWatchNotifier.kt'
ALLOWED_HAPTICS = {'feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/ComposerAttachmentDrag.kt'}
FORBIDDEN = re.compile(
    r'enableVibration\(\s*true\s*\)|setVibrationPattern|VibrationEffect|\bVibrator\b|VibratorManager|setDefaults'
)
HAPTIC = re.compile(r'HapticFeedback|performHapticFeedback')


def production_sources():
    for path in ROOT.rglob('*.kt'):
        text = path.as_posix()
        if not any(part in text for part in SKIPPED_PARTS):
            yield path, path.read_text(encoding='utf-8')


class QuietNotificationsTest(unittest.TestCase):
    def test_no_production_code_asks_for_vibration(self):
        offenders = [path.relative_to(ROOT).as_posix() for path, text in production_sources() if FORBIDDEN.search(text)]
        self.assertEqual([], offenders)

    def test_haptic_feedback_is_limited_to_the_attachment_drag(self):
        found = {path.relative_to(ROOT).as_posix() for path, text in production_sources() if HAPTIC.search(text)}
        self.assertEqual(ALLOWED_HAPTICS, found)

    def test_watch_channels_turn_vibration_off_explicitly(self):
        self.assertIn('enableVibration(false)', WATCH_CHANNELS.read_text(encoding='utf-8'))

    def test_new_posts_channel_is_quiet_and_replies_are_audible(self):
        text = WATCH_CHANNELS.read_text(encoding='utf-8')
        self.assertRegex(text, r'POSTS to NotificationManager\.IMPORTANCE_LOW')
        self.assertRegex(text, r'REPLIES to NotificationManager\.IMPORTANCE_DEFAULT')

    def test_watch_channels_get_new_ids_and_the_old_ones_are_dropped(self):
        text = WATCH_CHANNELS.read_text(encoding='utf-8')
        self.assertIn('POSTS = "thread-watch-v2"', text)
        self.assertIn('REPLIES = "thread-replies-v2"', text)
        self.assertRegex(text, r'LEGACY\s*=\s*listOf\("thread-watch", "thread-replies"\)')
        self.assertIn('deleteNotificationChannel', text)

    def test_the_notifier_does_not_create_its_own_channels(self):
        text = WATCH_NOTIFIER.read_text(encoding='utf-8')
        self.assertNotIn('NotificationChannel(', text)
        self.assertIn('ThreadWatchChannels.create(context)', text)

    def test_a_repeated_update_of_one_notification_stays_silent(self):
        self.assertIn('.setOnlyAlertOnce(true)', WATCH_NOTIFIER.read_text(encoding='utf-8'))

    def test_every_channel_is_either_explicitly_silent_or_low_importance(self):
        offenders = []
        for path, text in production_sources():
            if 'NotificationChannel(' not in text:
                continue
            if 'enableVibration(false)' not in text and 'IMPORTANCE_LOW' not in text:
                offenders.append(path.relative_to(ROOT).as_posix())
        self.assertEqual([], offenders)

    def test_scanner_sees_the_channel_files(self):
        files = [path for path, text in production_sources() if 'NotificationChannel(' in text]
        self.assertGreaterEqual(len(files), 2)


if __name__ == '__main__':
    unittest.main()
