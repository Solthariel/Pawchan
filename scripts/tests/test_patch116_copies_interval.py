import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/solthariel/pawchan"
RES = ROOT / "app/src/main/res"
KEYS = ("ui_copies_interval", "ui_copies_every_check", "ui_copies_hourly", "ui_copies_six_hours", "ui_copies_daily")


def read(path):
    return path.read_text(encoding="utf-8")


class CopiesIntervalTests(unittest.TestCase):
    def test_the_setting_is_stored_with_a_safe_default(self):
        domain = read(ROOT / "domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/AutomationPreferences.kt")
        self.assertIn("val copiesMinutes: Int = AutomationPreferences.COPIES_EVERY_CHECK,", domain)
        self.assertIn("val COPIES_INTERVALS = listOf(COPIES_EVERY_CHECK, MINUTES_60, MINUTES_360, MINUTES_1440)", domain)
        store = read(ROOT / "data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/AutomationPreferencesStore.kt")
        self.assertIn('intPreferencesKey("auto_copies_minutes")', store)
        self.assertIn("takeIf { it in COPIES_INTERVALS } ?: COPIES_EVERY_CHECK", store)

    def test_background_and_open_app_share_one_due_check(self):
        background = read(APP / "archive/ArchiveBackgroundCheck.kt")
        self.assertIn("copiesDue(now, ArchiveUpdatePreference.lastChecked(context), everyMinutes)", background)
        self.assertIn("if (done) ArchiveUpdatePreference.markChecked(context, now)", background)
        self.assertIn("automation.background.copiesMinutes)", read(APP / "watch/BackgroundChecks.kt"))
        monitor = read(APP / "workspace/ReplyMonitorViewModel.kt")
        self.assertIn("synchronizeCopiesWhenDue(pass, automation?.background?.copiesMinutes ?: 0)", monitor)
        self.assertIn("archives?.synchronize(pass) == true", monitor)
        # Ответы проверяются до копий и без их срока.
        self.assertLess(monitor.index("checkReplies(pass,"), monitor.index("synchronizeCopiesWhenDue(pass,"))

    def test_only_a_successful_refresh_moves_the_clock(self):
        controller = read(APP / "archive/ArchiveController.kt")
        self.assertIn("suspend fun synchronize(live: ThreadRepository? = null): Boolean =", controller)
        self.assertIn("mutableNotice.value = failure.message\n                false", controller)

    def test_the_choice_is_in_settings_in_all_ten_languages(self):
        self.assertIn('"Как часто обновлять копии"', read(APP / "settings/SettingsEnvironment.kt"))
        labels = read(APP / "settings/SettingsLabelResources.kt")
        for key in KEYS:
            self.assertIn("R.string.%s," % key, labels)
        files = [RES / "values/ui_labels.xml"] + sorted(RES.glob("values-*/strings.xml"))
        self.assertEqual(10, len(files))
        for path in files:
            names = set(re.findall(r'<string name="([^"]+)"', read(path)))
            for key in KEYS:
                self.assertIn(key, names, path.parent.name)


if __name__ == "__main__":
    unittest.main()
