import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")


class DeviceTestsMatchTheCurrentUiTest(unittest.TestCase):
    """Патч 94: первый прогон тестов на устройстве (Full-Check 14-42) нашёл устаревшие проверки и ошибку запроса."""

    def test_the_prefix_star_stays_inside_the_quotes_for_fts4(self):
        source = read("domain/src/main/kotlin/com/solthariel/pawchan/domain/search/ThreadTextQuery.kt")
        self.assertIn('"\\"$it*\\""', source)
        self.assertNotIn('"\\"$it\\"*"', source)
        test = read("domain/src/test/kotlin/com/solthariel/pawchan/domain/search/ThreadTextQueryTest.kt")
        self.assertIsNone(re.search(r'\\"\*', test), "в ожиданиях звёздочка внутри кавычек")

    def test_dialog_titles_are_centered_in_the_device_tests(self):
        for rel in (
            "core/media/src/androidTest/kotlin/com/solthariel/pawchan/MediaContextMenuTitleRuntimeTest.kt",
            "app/src/androidTest/kotlin/com/solthariel/pawchan/ThreadsRowMenuTitleRuntimeTest.kt",
        ):
            source = read(rel)
            self.assertIn("layout.getLineRight(0)", source)
            self.assertNotIn("assertEquals(0f, layout.getLineLeft(0), 2f)", source)
        for rel in (
            "app/src/androidTest/kotlin/com/solthariel/pawchan/DialogButtonsAlignmentRuntimeTest.kt",
            "app/src/androidTest/kotlin/com/solthariel/pawchan/ForumsDialogRuntimeTest.kt",
        ):
            source = read(rel)
            self.assertIn('onNodeWithTag("dialog-actions")', source)
            self.assertNotIn("assertEquals(heading.left, reset.left", source)
            self.assertNotIn("assertEquals(title.left, row.left", source)

    def test_the_visible_icon_is_measured_not_the_touch_cell(self):
        source = read("core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/DialogRowsRuntimeTest.kt")
        self.assertIn("Box(Modifier.size(24.dp).testTag(ICON))", source)
        self.assertNotIn("button.right - field", source)

    def test_the_skeleton_test_does_not_run_out_of_screen(self):
        source = read("core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/PostListSkeletonRuntimeTest.kt")
        self.assertIn("Column(Modifier.verticalScroll(rememberScrollState()))", source)

    def test_the_link_menu_rows_have_the_menu_padding(self):
        source = read("feature/thread/src/androidTest/kotlin/com/solthariel/pawchan/PostLinkMenuRuntimeTest.kt")
        self.assertIn("menu.width - padding, row.width", source)

    def test_the_strip_test_picks_the_count_of_its_own_tile(self):
        source = read("app/src/androidTest/kotlin/com/solthariel/pawchan/navigation/QuickThreadsStripRuntimeTest.kt")
        self.assertIn(".first { abs(it.center.x - tile.center.x) < TOLERANCE }", source)

    def test_member_methods_of_the_rule_and_the_node_are_not_imported(self):
        """onNode, assertExists and assertDoesNotExist are members: an import does not resolve (Full-Check 15-05)."""
        members = ("onNode", "assertExists", "assertDoesNotExist")
        for path in ROOT.rglob("*.kt"):
            if "/build/" in path.as_posix() or "androidTest" not in path.as_posix():
                continue
            text = path.read_text(encoding="utf-8")
            for name in members:
                self.assertNotIn(f"import androidx.compose.ui.test.{name}\n", text, f"{path.name}: {name}")

    def test_the_inner_icon_is_found_in_the_unmerged_tree(self):
        """The 24 dp box sits inside a clickable IconButton: its tag exists only in the unmerged tree (Full-Check 15-46)."""
        path = ROOT / "core/ui/src/androidTest/kotlin/com/solthariel/pawchan/core/ui/DialogRowsRuntimeTest.kt"
        source = path.read_text(encoding="utf-8")
        self.assertIn("onNodeWithTag(ICON, useUnmergedTree = true)", source)
        self.assertIn("Box(Modifier.size(24.dp).testTag(ICON))", source)


if __name__ == "__main__":
    unittest.main()
