import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SET = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
LANGS = ["", "-en", "-de", "-es", "-fi", "-fr", "-it", "-pt-rBR", "-ja", "-pl"]


def read(path):
    return Path(path).read_text(encoding="utf-8")


class DependentToggleTests(unittest.TestCase):
    def test_a_toggle_can_be_disabled_and_a_disabled_one_ignores_taps_and_drags(self):
        self.assertIn("val enabled: Boolean = true,", read(SET / "SettingsModel.kt"))
        row = read(SET / "SettingsToggleRow.kt")
        self.assertIn("onClick = if (on)", row)
        self.assertIn("toggleState = item.checked.takeIf { on }", row)
        self.assertIn("onCheckedChange = item.onChange.takeIf { on }", row)
        # Серый тумблер остаётся тумблером для TalkBack и тестов: своё значение, роль Switch, недоступен.
        self.assertIn("toggleableState = ToggleableState(item.checked)", row)
        # Патч 111: ListItem склеивает текст в свой узел, и значение на обёртке с mergeDescendants оказывалось
        # в узле без текста. Серая строка стирает чужую семантику и сама несёт название и подпись.
        self.assertIn("clearAndSetSemantics {", row)
        self.assertIn("this[SemanticsProperties.Text] = listOfNotNull(item.title, item.summary)", row)
        self.assertNotIn("semantics(mergeDescendants = true)", row)
        self.assertIn("role = Role.Switch", row)
        self.assertIn("disabled()", row)
        self.assertIn("SettingsToggleRow(item)", read(SET / "SettingsComponents.kt"))

    def test_reply_notifications_need_the_reply_check(self):
        text = read(SET / "NotificationSettings.kt")
        self.assertIn("enabled = value.replies,", text)
        self.assertIn("                enabled && value.notifications.replies,\n", text)
        self.assertIn("L.ui_notify_needs_check", text)

    def test_keeping_the_old_thread_needs_following_rollovers(self):
        text = read(SET / "AutomationSettings.kt")
        self.assertIn("enabled = follows,", text)
        self.assertIn("app.behavior.client.reading.keepOldRolloverFavorite,\n                    enabled = follows,", text)

    def test_the_two_settings_have_clear_names_in_all_languages(self):
        text = read(SET / "AutomationSettings.kt")
        self.assertIn('"Искать ответы на мои посты"', text)
        self.assertNotIn('"Проверять ответы мне"', text)
        for lang in LANGS:
            xml = "\n".join(read(f) for f in (ROOT / "app/src/main/res" / ("values" + lang)).glob("*.xml"))
            for key in ("ui_notify_needs_check", "ui_keep_old_needs_follow"):
                self.assertIn('name="%s"' % key, xml, lang)


if __name__ == "__main__":
    unittest.main()
