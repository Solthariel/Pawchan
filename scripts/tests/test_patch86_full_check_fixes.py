"""Guards for the failures of the Full-Check of patch 85 (ktlint, lint, androidTest compile, domain tests)."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")


def kotlin_sources():
    for path in ROOT.rglob("*.kt"):
        parts = path.relative_to(ROOT).parts
        if parts[0] in {"check-reports", ".git"} or "build" in parts:
            continue
        yield path


class FullCheckFixTests(unittest.TestCase):
    def test_semantics_assertions_are_members_not_imports(self):
        # assertExists and assertDoesNotExist are members of SemanticsNodeInteraction; importing them breaks the build.
        for path in kotlin_sources():
            text = path.read_text(encoding="utf-8")
            for name in ("assertExists", "assertDoesNotExist"):
                self.assertNotIn("import androidx.compose.ui.test.%s\n" % name, text, str(path))

    def test_the_strip_does_not_read_a_state_flow_value_in_composition(self):
        host = read("app/src/main/kotlin/com/solthariel/pawchan/navigation/QuickThreadsHost.kt")
        self.assertNotIn("states.value", host)
        self.assertIn("val state by binding.controller.state.collectAsStateWithLifecycle()", host)
        self.assertIn("remember(state.tabs) { quickPages(state) }", host)

    def test_no_kdoc_hides_after_code_on_the_same_line(self):
        pattern = re.compile(r"[,)\w]\s+/\*\*")
        for path in kotlin_sources():
            for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                if line.lstrip().startswith(("*", "/*", "//")):
                    continue
                self.assertIsNone(pattern.search(line), "%s:%d" % (path, number))

    def test_a_file_with_one_class_is_named_after_it(self):
        base = "data/drafts/src/main/kotlin/com/solthariel/pawchan/data/drafts/"
        self.assertTrue((ROOT / (base + "Splice.kt")).exists())
        self.assertFalse((ROOT / (base + "WorkspaceJournalSplices.kt")).exists())

    def test_the_search_query_test_describes_the_real_behaviour(self):
        test = read("domain/src/test/kotlin/com/solthariel/pawchan/domain/search/ThreadTextQueryTest.kt")
        self.assertIn('"\\"Привет*\\" \\"мир*\\""', test)
        self.assertIn('"\\"NEAR*\\" \\"3*\\" \\"x*\\""', test)

    def test_when_entries_are_braced_together_in_the_diagnostics(self):
        for rel in (
            "app/src/main/kotlin/com/solthariel/pawchan/diagnostics/ProtoMessage.kt",
            "app/src/main/kotlin/com/solthariel/pawchan/diagnostics/ExitReports.kt",
        ):
            self.assertNotRegex(read(rel), r"->\s*(varint|fixed|null)\b")


if __name__ == "__main__":
    unittest.main()
