import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/solthariel/pawchan"
LANGS = ["", "-en", "-de", "-es", "-fi", "-fr", "-it", "-pt-rBR", "-ja", "-pl"]


def read(path):
    return Path(path).read_text(encoding="utf-8")


def strings(base):
    for lang in LANGS:
        files = list((ROOT / base / ("values" + lang)).glob("*.xml"))
        yield lang, "\n".join(read(f) for f in files)


class PacksTests(unittest.TestCase):
    def test_the_state_keeps_a_set_of_packs_not_one_folder(self):
        state = read(APP / "autoattach/AutoAttachState.kt")
        self.assertIn("val packs: Set<String> = emptySet()", state)
        self.assertIn("val boards: Map<String, Set<String>>", state)
        self.assertIn("val hideFromGallery: Boolean = true", state)
        self.assertNotIn("val folder: String?", state)

    def test_an_old_file_with_one_folder_is_still_read(self):
        codec = read(APP / "autoattach/AutoAttachCodec.kt")
        self.assertIn('this["packs"] ?: this["folder"]', codec)
        self.assertIn("element.text()?.let { setOf(it) }", codec)

    def test_files_of_every_enabled_pack_are_listed_and_only_images(self):
        folders = read(APP / "autoattach/AutoAttachFolders.kt")
        self.assertIn("it.directory && it.name in packs", folders)
        self.assertIn('startsWith("image/")', folders)
        self.assertIn('NOMEDIA_NAME = ".nomedia"', folders)
        self.assertIn("DocumentsContract.deleteDocument", folders)

    def test_the_settings_have_the_downloads_row_pack_switches_and_the_gallery_switch(self):
        group = read(APP / "settings/AutoAttachSettings.kt")
        self.assertIn("DownloadDirectory(app, update)", group)
        # С патча 115 паки включаются в общем окне, а в настройках одна строка «Паки», которая его открывает.
        self.assertIn("AutoAttachPacksDialog(service, null)", group)
        self.assertIn("names.count { it in state.packs }, names.size", group)
        dialog = read(APP / "autoattach/AutoAttachPacksDialog.kt")
        self.assertIn("DialogSwitchRow(name, name in chosen, { _ ->", dialog)
        self.assertIn("service.setHideFromGallery(on)", group)
        self.assertNotIn("DefaultFolderRow", group)

    def test_the_board_menu_toggles_packs_and_stays_open(self):
        ui = read(APP / "autoattach/AutoAttachUi.kt")
        self.assertIn("AutoAttachPacksDialog(service, address)", ui)
        dialog = read(APP / "autoattach/AutoAttachPacksDialog.kt")
        self.assertIn("withBoardPacks", dialog)
        # Тумблер не закрывает окно: onClose отдан только кнопке «Готово» и закрытию окна, сам не вызывается.
        self.assertNotIn("onClose()", dialog)
        self.assertIn("TextButton(onClick = onClose)", dialog)
        self.assertEqual(2, dialog.count("onDismissRequest = onClose"))

    def test_new_texts_exist_in_all_ten_languages_and_old_ones_are_gone(self):
        for lang, text in strings("app/src/main/res"):
            for key in ("ui_auto_attach_hide_gallery", "ui_auto_attach_hide_gallery_hint"):
                self.assertIn('name="%s"' % key, text, lang)
            for key in ("ui_auto_attach_folder", "ui_auto_attach_needs_downloads"):
                self.assertNotIn('name="%s"' % key, text, lang)
            self.assertIn("%1$s", re.search(r'name="ui_auto_attach_hide_gallery_hint">([^<]*)<', text).group(1), lang)


if __name__ == "__main__":
    unittest.main()
