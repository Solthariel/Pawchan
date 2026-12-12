"""Patch 79: automation settings are grouped by situation, switch first, then what to check."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = (ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings/AutomationSettings.kt").read_text(encoding="utf-8")


def order(text, markers):
    positions = [text.index(marker) for marker in markers]
    return positions == sorted(positions)


class AutomationLayoutTest(unittest.TestCase):
    def test_groups_follow_the_situation(self):
        listing = SOURCE[SOURCE.index("return listOf("):SOURCE.index("private fun deadTabsGroup")]
        self.assertTrue(order(listing, ["liveCheckGroup(", "backgroundGroup(", '"Автоперекат"', "deadTabsGroup(app"]))
        self.assertNotIn("foregroundRefreshGroup", SOURCE)

    def test_the_open_app_group_holds_the_open_thread_and_the_live_check(self):
        group = SOURCE[SOURCE.index("private fun liveCheckGroup"):SOURCE.index("/** Автоперекат избранного")]
        self.assertTrue(order(group, ['"Приложение открыто"', '"Обновлять открытый тред"', '"Интервал обновления"',
                                      '"Проверять ответы и копии"']))

    def test_the_background_group_starts_with_the_switch_and_its_interval(self):
        group = SOURCE[SOURCE.index("private fun backgroundGroup"):SOURCE.index("/** Пока приложение открыто")]
        self.assertTrue(order(group, ['"Проверять в фоне"', '"Интервал проверки"', '"Только по Wi-Fi"',
                                      '"Обновлять избранное"', '"Искать ответы на мои посты"', "Показывать уведомление об ответе"]))

    def test_reply_check_title_is_renamed_in_all_languages(self):
        files = [ROOT / "core/ui/src/main/res/values/model_messages.xml"] + sorted(
            (ROOT / "core/ui/src/main/res").glob("values-*/model_messages.xml"))
        self.assertEqual(10, len(files))
        self.assertIn('name="msg_6da80e068b">Ответы на мои посты<', files[0].read_text(encoding="utf-8"))
        for file in files:
            self.assertNotRegex(file.read_text(encoding="utf-8"), r'msg_6da80e068b">Проверять ответы мне<')


if __name__ == "__main__":
    unittest.main()
