import builtins
import re
import sys
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui"
sys.path.insert(0, str(ROOT / "scripts"))


def read(path):
    return Path(path).read_text(encoding="utf-8")


def table():
    text = read(CORE / "GlyphInset.kt")
    return {k: (float(a), float(b)) for k, a, b in re.findall(r'^ {8}"([A-Z_]+) ([\d.]+) ([\d.]+)",$', text, re.M)}


def drawing_tools():
    """icon_insets, если пересчёт возможен.

    На Windows cairosvg ставится без cairo-2.dll и падает с OSError, а не с ImportError.
    """
    try:
        import cairosvg  # noqa: F401
        import icon_insets
    except (ImportError, OSError):
        return None
    return icon_insets


class IconEdgeTests(unittest.TestCase):
    def test_every_icon_has_a_row_in_the_table(self):
        mapped = set(re.findall(r"UiIconKind\.(\w+) to R\.drawable", read(CORE / "RoundedIconResources.kt")))
        self.assertEqual(set(), mapped - set(table()), "a new icon needs a row: run scripts/icon_insets.py")
        self.assertEqual(set(), set(table()) - mapped, "the table has an icon that does not exist")

    def test_the_table_matches_the_drawings(self):
        icon_insets = drawing_tools()
        if icon_insets is None:
            self.skipTest("cairosvg with the cairo library is only needed to recompute the table")
        for kind, (start, end) in icon_insets.insets().items():
            self.assertAlmostEqual(table()[kind][0], start, delta=0.05, msg=kind)
            self.assertAlmostEqual(table()[kind][1], end, delta=0.05, msg=kind)

    def test_a_cairosvg_without_the_cairo_library_skips_instead_of_failing(self):
        real_import = builtins.__import__

        def no_cairo(name, *args, **kwargs):
            if name == "cairosvg":
                raise OSError('no library called "cairo-2" was found')
            return real_import(name, *args, **kwargs)

        with mock.patch("builtins.__import__", no_cairo):
            self.assertIsNone(drawing_tools())

    def test_dialog_icons_stand_on_the_edge_by_their_drawing(self):
        rows = read(CORE / "DialogRows.kt")
        self.assertIn("lastIcon: UiIconKind? = null,", rows)
        self.assertIn("(lastIcon?.glyphInset()?.end ?: 0f).dp", rows)
        self.assertIn("Modifier.offset(x = -icon.glyphInset().start.dp)", read(CORE / "ActionMenuItem.kt"))

    def test_the_dialogs_with_trailing_icons_name_the_last_one(self):
        for path, kind in (
            ("app/src/main/kotlin/com/solthariel/pawchan/settings/ReorderRows.kt", "DOWN"),
            ("app/src/main/kotlin/com/solthariel/pawchan/copyfiles/CopyFileDialogs.kt", "MORE"),
            ("app/src/main/kotlin/com/solthariel/pawchan/copyfiles/ZipDocumentRow.kt", "MORE"),
        ):
            self.assertIn("DialogTrailingIcons(lastIcon = UiIconKind.%s) {" % kind, read(ROOT / path))


if __name__ == "__main__":
    unittest.main()
