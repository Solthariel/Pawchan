import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main"
AUTO = APP / "kotlin/com/solthariel/pawchan/autoattach"
DB = ROOT / "data/database/src/main/kotlin/com/solthariel/pawchan/data/database"
COMPOSER = ROOT / "feature/composer/src/main/kotlin/com/solthariel/pawchan/composer"
LOCALES = ["values"] + [f"values-{x}" for x in ("en", "de", "es", "fi", "fr", "it", "pt-rBR", "ja", "pl")]


def read(path):
    return Path(path).read_text(encoding="utf-8")


def strings(locale):
    name = "ui_labels.xml" if locale == "values" else "strings.xml"
    return read(APP / "res" / locale / name)


class ReviewFixesTests(unittest.TestCase):
    def test_the_index_prune_has_no_overflowing_start_value(self):
        index = read(DB / "SqliteThreadTextIndex.kt")
        self.assertNotIn("Long.MIN_VALUE", index)
        self.assertIn("private var prunedAt: Long? = null", index)
        self.assertIn("pruneDue(now, prunedAt)", index)
        self.assertIn("last == null || now - last >= PRUNE_INTERVAL_MILLIS", read(DB / "IndexPruneSchedule.kt"))

    def test_enabling_a_thread_without_packs_opens_the_pack_choice(self):
        ui = read(AUTO / "AutoAttachUi.kt")
        self.assertIn("if (state.enablingWithoutPacks(address)) choosing = true", ui)
        self.assertIn("packsFor(address).isEmpty()", read(AUTO / "AutoAttachState.kt"))

    def test_boards_without_files_get_no_auto_attach(self):
        effect = read(COMPOSER / "ComposerAutoAttach.kt")
        self.assertIn("val ready = autoAttachReady(draft, rules, enabled)", effect)
        self.assertIn("canAttachComposerMedia(draft, rules)", effect)

    def test_names_equal_by_number_still_have_an_order(self):
        self.assertIn("?: a.name.compareTo(b.name)", read(AUTO / "AutoAttachPick.kt"))

    def test_a_gray_dependent_switch_shows_its_real_value(self):
        notes = read(APP / "kotlin/com/solthariel/pawchan/settings/NotificationSettings.kt")
        self.assertIn("                enabled && value.notifications.replies,\n", notes)
        self.assertNotIn("value.replies && enabled && value.notifications.replies", notes)

    def test_dead_strings_are_gone_in_every_language(self):
        for locale in LOCALES:
            text = strings(locale)
            self.assertNotIn("ui_in_background_about_every_15", text, locale)
            self.assertNotIn("ui_uses_additional_traffic", text, locale)
            self.assertNotIn("ui_follow_rollovers_summary", text, locale)

    def test_the_empty_hint_points_inside_the_auto_folder(self):
        for locale in LOCALES:
            hint = re.search(r'<string name="ui_auto_attach_empty">(.*?)</string>', strings(locale)).group(1)
            self.assertIn("%1$s", hint, locale)
        self.assertIn("Создайте внутри неё подпапку", strings("values"))


if __name__ == "__main__":
    unittest.main()
