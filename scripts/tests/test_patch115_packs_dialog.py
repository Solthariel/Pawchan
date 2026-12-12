import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AUTO = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/autoattach"
SET = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
RES = ROOT / "app/src/main/res"
KEYS = (
    "ui_auto_attach_packs",
    "ui_auto_attach_packs_count",
    "ui_auto_attach_select_all",
    "ui_auto_attach_clear_all",
    "ui_auto_attach_find",
)


def read(path):
    return path.read_text(encoding="utf-8")


class PacksDialogTests(unittest.TestCase):
    def test_settings_and_board_open_one_window(self):
        self.assertIn("AutoAttachPacksDialog(service, null)", read(SET / "AutoAttachSettings.kt"))
        self.assertIn("AutoAttachPacksDialog(service, address)", read(AUTO / "AutoAttachUi.kt"))
        self.assertNotIn("SettingsItem.Toggle(name", read(SET / "AutoAttachSettings.kt"))
        self.assertNotIn("fun AutoAttachBoardPacksDialog", read(AUTO / "AutoAttachUi.kt"))

    def test_the_window_uses_switches_and_the_dialog_standard(self):
        dialog = read(AUTO / "AutoAttachPacksDialog.kt")
        self.assertIn("DialogSwitchRow(name, name in chosen, { _ ->", dialog)
        # Патч 122: вместо тумблера «Как в настройках» кнопка «По умолчанию» и строка режима под заголовком.
        self.assertNotIn("DialogSwitchRow(res.getString(L.ui_auto_attach_use_default)", dialog)
        self.assertIn("it.withBoardPacks(address, null)", dialog)
        self.assertIn("enabled = own != null", dialog)
        self.assertIn("PacksTitle(title, mode)", dialog)
        self.assertIn("CenteredDialogTitle(title)", dialog)
        self.assertIn("AppAlertDialogWithNeutral(", dialog)
        self.assertIn("DialogNeutralButton(", dialog)
        self.assertNotIn("ActionMenuItem", dialog)
        self.assertNotIn("UiIconKind.CHECK", dialog)

    def test_many_packs_get_search_and_select_all(self):
        dialog = read(AUTO / "AutoAttachPacksDialog.kt")
        self.assertIn("val many = all.size >= MANY_PACKS", dialog)
        self.assertIn("PackTools(query,", dialog)
        self.assertIn("it.withAll(visible, !clear)", dialog)
        self.assertIn("internal const val MANY_PACKS = 20", read(AUTO / "AutoAttachPackList.kt"))

    def test_new_texts_exist_in_all_ten_languages(self):
        files = [RES / "values/ui_labels.xml"] + sorted(RES.glob("values-*/strings.xml"))
        self.assertEqual(10, len(files))
        for path in files:
            text = dict(re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', read(path), re.S))
            for key in KEYS:
                self.assertIn(key, text, path.parent.name)
            count = text["ui_auto_attach_packs_count"]
            self.assertIn("%1$d", count, path.parent.name)
            self.assertIn("%2$d", count, path.parent.name)


if __name__ == "__main__":
    unittest.main()
